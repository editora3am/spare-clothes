package editora3am.spareclothes.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** carrega as listas de skins e capas em segundo plano e guarda o estado compartilhado. */
final class Store {
	static final Library SKINS = new Library(false);
	static final Library CAPES = new Library(true);

	/**
	 * a capa que o jogo mostraria sem o mod: a do optifine (se o custom skin loader estiver instalado),
	 * senao a ativa na conta mojang, senao "none".
	 */
	static String baselineCape = Library.NONE;

	/** a skin que a conta tem agora (a selecionada no launcher), quando o mod nao forca nenhuma; null se nao achou na lista. */
	static String baselineSkin;

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{1,16}");
	private static final long REFRESH_GAP = 60_000L;
	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "spareclothes-http");
		t.setDaemon(true);
		return t;
	});

	private static boolean loading;
	private static boolean polling;
	private static boolean seenInit;
	private static String seenSkinUrl;
	private static String seenCape = Library.NONE;
	private static int pollCounter;
	private static long lastRefresh;
	private static volatile int version;
	private static String ownLower;

	private Store() {}

	static boolean loading() {
		return loading;
	}

	/** muda a cada alteracao; a tela confere para se redesenhar. */
	static int version() {
		return version;
	}

	static void touch() {
		version++;
	}

	static void init() {
		Cfg.load();
	}

	private record Snap(String skinUrl, String cape, byte[] png) {}

	/** a cada ~5 s confere a conta: se a skin ou a capa mudou no launcher, o jogo passa a usar a mesma. */
	static void tickPoll(Minecraft mc) {
		if (++pollCounter < 100) return;
		pollCounter = 0;
		if (polling || loading || lastRefresh == 0 || !Cfg.d.syncAccount) return;
		final String token = Account.readToken();
		if (token == null) return;
		polling = true;
		final String known = seenSkinUrl;
		CompletableFuture.supplyAsync(() -> {
			try {
				Account.Profile p = Account.profile(token);
				String cape = Library.NONE;
				for (Account.CapeInfo c : p.capes()) {
					if (c.active()) cape = "mojang:" + c.id();
				}
				byte[] png = null;
				if (p.skinUrl() != null && !p.skinUrl().equals(known)) png = Http.get(p.skinUrl(), 64_000);
				return new Snap(p.skinUrl(), cape, png);
			} catch (Exception e) {
				return null;
			}
		}, EXEC).whenComplete((snap, err) -> mc.execute(() -> applyPoll(snap)));
	}

	private static void applyPoll(Snap s) {
		polling = false;
		if (s == null) return;
		if (!seenInit) {
			seenInit = true;
			seenSkinUrl = s.skinUrl();
			seenCape = s.cape();
			return;
		}
		// logo depois de uma gravacao do proprio mod, a conta pode devolver o valor velho: so acompanha
		boolean quiet = Account.recentlyPushed();

		if (s.skinUrl() != null && !s.skinUrl().equals(seenSkinUrl)) {
			if (quiet) {
				seenSkinUrl = s.skinUrl();
			} else if (s.png() != null) {
				String id = matchSkin(s.png());
				if (id != null) {
					seenSkinUrl = s.skinUrl();
					SKINS.adopt(id);
				} else {
					// skin que ainda nao esta na lista (o launcher pode ter acabado de gravar o arquivo)
					refresh(false);
				}
			}
		}

		if (!s.cape().equals(seenCape)) {
			seenCape = s.cape();
			if (!quiet && (s.cape().equals(Library.NONE) || CAPES.find(s.cape()) != null)) {
				CAPES.adopt(s.cape());
			}
		}
	}

	private static String matchSkin(byte[] png) {
		for (Library.Entry e : SKINS.entries()) {
			if (java.util.Arrays.equals(e.png(), png)) return e.id();
		}
		for (Library.Entry e : SKINS.entries()) {
			if (Images.samePixels(e.png(), png)) return e.id();
		}
		return null;
	}

	/** busca as listas em segundo plano. sem force, no maximo uma vez por minuto. */
	static void refresh(boolean force) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (loading || (!force && now - lastRefresh < REFRESH_GAP)) return;

		String own = ownNick(mc);
		ownLower = own == null ? null : own.toLowerCase(Locale.ROOT);
		List<String> nicks = new ArrayList<>();
		if (own != null && NICK.matcher(own).matches()) nicks.add(own);
		for (String n : Cfg.d.extraNicks) {
			if (n == null || !NICK.matcher(n).matches() || nicks.size() >= 9) continue;
			boolean dup = false;
			for (String x : nicks) dup |= x.equalsIgnoreCase(n);
			if (!dup) nicks.add(n);
		}

		// as skins padrao vem do gerenciador de recursos, que e lido aqui na thread principal
		List<Sources.Raw> defaults = Defaults.load();
		String token = Account.readToken();

		loading = true;
		version++;
		CompletableFuture
				.supplyAsync(() -> Sources.fetch(nicks, own, defaults, token), EXEC)
				.whenComplete((res, err) -> mc.execute(() -> apply(res, err)));
	}

	private static void apply(Sources.Result res, Throwable err) {
		loading = false;
		lastRefresh = System.currentTimeMillis();
		if (err != null) LOGGER.warn("falha ao atualizar as listas", err);

		if (res != null) {
			Library.Entry oldSkin = SKINS.equipped();
			Library.Entry oldCape = CAPES.equipped();

			SKINS.rebuild(res.skins(), res.failed());
			baselineSkin = baselineSkin(res);
			baselineCape = baseline(res);
			CAPES.rebuild(res.capes(), res.failed());
			snapshotOriginal(res);
			reconcile(res);

			// o que esta salvo no config so aparece depois que a lista chega: avisa o servidor/lan
			if (oldSkin != SKINS.equipped() || oldCape != CAPES.equipped()) ClientNet.sendCurrent();
		}
		version++;
	}

	/** ao abrir o jogo (ou recarregar a lista): se a conta mudou no launcher desde a ultima vez, o jogo acompanha. */
	private static void reconcile(Sources.Result res) {
		if (!Cfg.d.syncAccount || Account.recentlyPushed() || Account.readToken() == null) return;
		if (baselineSkin != null && !baselineSkin.equals(Cfg.d.skin)) {
			SKINS.adopt(baselineSkin);
		}
		String mine = Cfg.d.cape;
		if (mine != null && (mine.startsWith("mojang:") || mine.equals(Library.NONE))
				&& !res.failed().contains("mojang:")) {
			String acct = res.activeCape() != null ? res.activeCape() : Library.NONE;
			if (!acct.equals(mine) && (acct.equals(Library.NONE) || CAPES.find(acct) != null)) {
				CAPES.adopt(acct);
			}
		}
	}

	private static String baselineSkin(Sources.Result res) {
		byte[] acc = res.accountSkin();
		// a conta nao respondeu: mantem o que ja se sabia
		if (acc == null) return baselineSkin;
		for (Sources.Raw r : res.skins()) {
			if (java.util.Arrays.equals(r.png(), acc)) return r.id();
		}
		for (Sources.Raw r : res.skins()) {
			if (Images.samePixels(r.png(), acc)) return r.id();
		}
		return null;
	}

	private static String baseline(Sources.Result res) {
		if (ownLower != null && FabricLoader.getInstance().isModLoaded("customskinloader")) {
			String of = "optifine:" + ownLower;
			for (Sources.Raw r : res.capes()) {
				if (r.id().equals(of)) return of;
			}
		}
		if (res.activeCape() != null) return res.activeCape();
		// a conta nao respondeu: nao troca o que ja se sabia por "sem capa"
		if (res.failed().contains("mojang:")) return baselineCape;
		return Library.NONE;
	}

	/** com nenhuma skin forcada pelo mod, a skin da conta e a "original": guarda para o undo voltar a ela. */
	private static void snapshotOriginal(Sources.Result res) {
		if (Cfg.d.skin != null || res.accountSkin() == null) return;
		String b64 = Base64.getEncoder().encodeToString(res.accountSkin());
		if (b64.equals(Cfg.d.originalSkin) && res.accountSlim() == Cfg.d.originalSlim) return;
		Cfg.d.originalSkin = b64;
		Cfg.d.originalSlim = res.accountSlim();
		Cfg.save();
	}

	private static String ownNick(Minecraft mc) {
		try {
			return mc.getUser().getName();
		} catch (Exception e) {
			return null;
		}
	}
}
