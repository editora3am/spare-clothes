package editora3am.spareclothes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * conta da mojang: le skin e capas da conta e grava a skin/capa escolhida, para o launcher
 * mostrar a mesma selecao quando for aberto de novo. so funciona com conta original (token valido).
 * as gravacoes esperam 1,5 s sem novas trocas, para nao estourar o limite da api.
 */
final class Account {
	record CapeInfo(String id, String alias, String url, boolean active) {}

	record Profile(String skinUrl, boolean skinSlim, List<CapeInfo> capes) {}

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	private static final String API = "https://api.minecraftservices.com/minecraft/profile";
	private static final long DELAY_MS = 1500;

	private static final ScheduledExecutorService SCHED = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "spareclothes-account");
		t.setDaemon(true);
		return t;
	});
	private static ScheduledFuture<?> skinTask;
	private static ScheduledFuture<?> capeTask;
	/** quando o mod gravou algo na conta pela ultima vez: logo depois, o que a conta devolve pode estar velho. */
	private static volatile long lastPush;

	static boolean recentlyPushed() {
		return System.currentTimeMillis() - lastPush < 15_000L;
	}

	private Account() {}

	// ---------- token ----------

	/**
	 * token de acesso do launcher. lido por reflexao porque o nome do metodo ja mudou entre versoes
	 * do jogo (assim um nome diferente so desliga a sincronizacao, em vez de quebrar a compilacao).
	 */
	private static String rawToken() {
		try {
			Object user = Minecraft.getInstance().getUser();
			if (user == null) return null;
			Object t = user.getClass().getMethod("getAccessToken").invoke(user);
			return t == null ? null : t.toString();
		} catch (Throwable e) {
			return null;
		}
	}

	/** token valido de conta original (contas offline/pirata tem token curto ou falso). */
	static String readToken() {
		String t = rawToken();
		return t != null && t.length() > 100 ? t : null;
	}

	/** token, mas so se a sincronizacao com a conta estiver ligada no config. */
	static String usableToken() {
		return Cfg.d.syncAccount ? readToken() : null;
	}

	// ---------- leitura ----------

	static Profile profile(String token) throws IOException, InterruptedException {
		byte[] data = Http.request("GET", API, token, null, null, 200_000);
		if (data == null) throw new IOException("perfil vazio");
		JsonObject root = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();

		String skinUrl = null;
		boolean slim = false;
		if (root.has("skins") && root.get("skins").isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray("skins")) {
				if (!el.isJsonObject()) continue;
				JsonObject o = el.getAsJsonObject();
				if ("ACTIVE".equals(str(o, "state"))) {
					skinUrl = str(o, "url");
					slim = "SLIM".equalsIgnoreCase(str(o, "variant"));
				}
			}
		}

		List<CapeInfo> capes = new ArrayList<>();
		if (root.has("capes") && root.get("capes").isJsonArray()) {
			JsonArray arr = root.getAsJsonArray("capes");
			for (JsonElement el : arr) {
				if (!el.isJsonObject()) continue;
				JsonObject o = el.getAsJsonObject();
				String id = str(o, "id");
				String url = str(o, "url");
				if (id == null || url == null) continue;
				capes.add(new CapeInfo(id, str(o, "alias"), url, "ACTIVE".equals(str(o, "state"))));
			}
		}
		return new Profile(skinUrl, slim, capes);
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
	}

	// ---------- gravacao (com espera) ----------

	/** grava esta skin na conta. */
	static synchronized void pushSkin(byte[] png, boolean slim) {
		String token = usableToken();
		if (token == null || png == null) return;
		lastPush = System.currentTimeMillis();
		if (skinTask != null) skinTask.cancel(false);
		skinTask = SCHED.schedule(() -> {
			try {
				uploadSkin(token, png, slim);
				LOGGER.info("skin gravada na conta");
			} catch (Exception e) {
				LOGGER.warn("nao consegui gravar a skin na conta: {}", e.toString());
			} finally {
				lastPush = System.currentTimeMillis();
			}
		}, DELAY_MS, TimeUnit.MILLISECONDS);
	}

	/** volta a conta para a skin que ela tinha antes do mod (se o mod chegou a guardar uma). */
	static void restoreSkin() {
		if (Cfg.d.originalSkin == null) return;
		try {
			pushSkin(Base64.getDecoder().decode(Cfg.d.originalSkin), Cfg.d.originalSlim);
		} catch (IllegalArgumentException ignored) {
			// base64 corrompido no config: ignora
		}
	}

	/** ativa a capa da conta com este id; null tira a capa da conta. */
	static synchronized void pushCape(String capeId) {
		String token = usableToken();
		if (token == null) return;
		if (capeId != null && !capeId.matches("[A-Za-z0-9-]{1,64}")) return;
		lastPush = System.currentTimeMillis();
		if (capeTask != null) capeTask.cancel(false);
		capeTask = SCHED.schedule(() -> {
			try {
				setCape(token, capeId);
				LOGGER.info("capa gravada na conta");
			} catch (Exception e) {
				LOGGER.warn("nao consegui gravar a capa na conta: {}", e.toString());
			} finally {
				lastPush = System.currentTimeMillis();
			}
		}, DELAY_MS, TimeUnit.MILLISECONDS);
	}

	private static void uploadSkin(String token, byte[] png, boolean slim) throws IOException, InterruptedException {
		String boundary = "----spareclothes" + System.nanoTime();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"
				+ (slim ? "slim" : "classic") + "\r\n").getBytes(StandardCharsets.UTF_8));
		out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n"
				+ "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
		out.write(png);
		out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
		Http.request("POST", API + "/skins", token, "multipart/form-data; boundary=" + boundary, out.toByteArray(), 200_000);
	}

	private static void setCape(String token, String capeId) throws IOException, InterruptedException {
		if (capeId == null) {
			Http.request("DELETE", API + "/capes/active", token, null, null, 200_000);
		} else {
			byte[] body = ("{\"capeId\":\"" + capeId + "\"}").getBytes(StandardCharsets.UTF_8);
			Http.request("PUT", API + "/capes/active", token, "application/json", body, 200_000);
		}
	}
}
