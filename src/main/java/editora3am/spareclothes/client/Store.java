package editora3am.spareclothes.client;

import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** le a pasta skins/ em segundo plano e guarda o estado compartilhado. */
final class Store {
	static final Library SKINS = new Library();

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	/** a pasta e local, entao pode reler com frequencia (so evita reler a cada quadro). */
	private static final long REFRESH_GAP = 2_000L;
	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "spareclothes-files");
		t.setDaemon(true);
		return t;
	});

	private static boolean loading;
	private static long lastRefresh;
	private static volatile int version;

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

	/** le a pasta skins/ em segundo plano. sem force, no maximo uma vez a cada 2 s. */
	static void refresh(boolean force) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (loading || (!force && now - lastRefresh < REFRESH_GAP)) return;

		loading = true;
		version++;
		CompletableFuture
				.supplyAsync(Sources::fetch, EXEC)
				.whenComplete((res, err) -> mc.execute(() -> apply(res, err)));
	}

	private static void apply(Sources.Result res, Throwable err) {
		loading = false;
		lastRefresh = System.currentTimeMillis();
		if (err != null) LOGGER.warn("falha ao ler a pasta skins", err);

		if (res != null) {
			Library.Entry old = SKINS.equipped();
			SKINS.rebuild(res.skins(), res.failed());
			// o que esta salvo no config so aparece depois que a lista chega: avisa o servidor/lan
			if (old != SKINS.equipped()) ClientNet.sendCurrent();
		}
		version++;
	}
}
