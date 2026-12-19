package editora3am.spareclothes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import editora3am.spareclothes.Png;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * fontes de skin e de capa:
 * - conta mojang (capas da conta + skin atual, so com token valido)
 * - optifine (capa pelo nick)
 * - biblioteca do launcher oficial (launcher_custom_skins.json)
 * - tlauncher (so se detectado)
 * - pastas locais skins/ e capes/
 * - skins padrao do jogo (steve, alex...)
 */
final class Sources {
	/** locked = capa de servico externo: nao da para remover pelo mod (so pelo proprio servico). */
	record Raw(String id, String label, boolean slim, boolean locked, byte[] png) {}

	record Result(List<Raw> skins, List<Raw> capes, Set<String> failed,
				  String activeCape, byte[] accountSkin, boolean accountSlim) {}

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	private static final int MAX_LOCAL = 64;
	private static final int MAX_LAUNCHER = 100;

	private Sources() {}

	static Result fetch(List<String> nicks, String own, List<Raw> defaults, String token) {
		List<Raw> skins = new ArrayList<>();
		List<Raw> capes = new ArrayList<>();
		Set<String> failed = new HashSet<>();
		String activeCape = null;
		byte[] accountSkin = null;
		boolean accountSlim = false;

		// 1. conta mojang: capas da conta e a skin que ela tem agora
		if (token != null) {
			try {
				Account.Profile p = Account.profile(token);
				for (Account.CapeInfo c : p.capes()) {
					byte[] png = Http.get(c.url(), 64_000);
					if (png == null || !Png.isCape(png)) continue;
					String alias = c.alias() == null || c.alias().isBlank() ? "cape" : c.alias().toLowerCase(Locale.ROOT);
					capes.add(new Raw("mojang:" + c.id(), "mojang: " + alias, false, false, png));
					if (c.active()) activeCape = "mojang:" + c.id();
				}
				if (p.skinUrl() != null) {
					byte[] png = Http.get(p.skinUrl(), 64_000);
					if (png != null && Png.isSkin(png)) {
						accountSkin = png;
						accountSlim = p.skinSlim();
					}
				}
			} catch (Exception e) {
				failed.add("mojang:");
				LOGGER.warn("conta mojang falhou: {}", e.toString());
			}
		}

		// 2. capa do optifine para cada nick
		for (String nick : nicks) {
			try {
				optifine(nick, nick.equalsIgnoreCase(own), capes);
			} catch (Exception e) {
				failed.add("optifine:" + nick.toLowerCase(Locale.ROOT));
				LOGGER.warn("optifine falhou para {}: {}", nick, e.toString());
			}
		}

		// 3. biblioteca do launcher oficial
		try {
			launcherLibrary(skins);
		} catch (Exception e) {
			failed.add("launcher:");
			LOGGER.warn("launcher_custom_skins.json falhou: {}", e.toString());
		}

		// 4. tlauncher so se o jogo veio dele
		if (LauncherDetect.isTLauncher()) {
			for (String nick : nicks) {
				boolean mine = nick.equalsIgnoreCase(own);
				try {
					tlauncher(nick, mine, skins, capes);
				} catch (Exception e) {
					failed.add("tlauncher:" + nick);
					LOGGER.warn("tlauncher falhou para {}: {}", nick, e.toString());
				}
			}
		}

		// 5. pastas locais
		try {
			localFolder("skins", false, skins);
		} catch (Exception e) {
			failed.add("local:");
			LOGGER.warn("pasta skins/ falhou: {}", e.toString());
		}
		try {
			migrateOldCapeFolder();
			localFolder("capes", true, capes);
		} catch (Exception e) {
			failed.add("localcape:");
			LOGGER.warn("pasta capes/ falhou: {}", e.toString());
		}

		// 6. skins padrao do jogo no fim da lista
		skins.addAll(defaults);

		return new Result(dedupe(skins), dedupe(capes), failed, activeCape, accountSkin, accountSlim);
	}

	/** a mesma imagem nao aparece duas vezes; vale a primeira da ordem da lista. */
	private static List<Raw> dedupe(List<Raw> in) {
		List<Raw> out = new ArrayList<>();
		Set<ByteBuffer> seen = new HashSet<>();
		for (Raw r : in) {
			if (seen.add(ByteBuffer.wrap(r.png()))) out.add(r);
		}
		return out;
	}

	// ---------- optifine ----------

	private static void optifine(String nick, boolean mine, List<Raw> out) throws Exception {
		byte[] png;
		try {
			png = Http.get("https://s.optifine.net/capes/" + nick + ".png", 200_000);
		} catch (IOException e) {
			// o servidor as vezes nao atende https
			png = Http.get("http://s.optifine.net/capes/" + nick + ".png", 200_000);
		}
		if (png == null || !Png.isCape(png)) return;
		String lower = nick.toLowerCase(Locale.ROOT);
		out.add(new Raw("optifine:" + lower, mine ? "optifine" : "optifine: " + lower, false, true, png));
	}

	// ---------- tlauncher (so se detectado) ----------

	private static void tlauncher(String nick, boolean mine, List<Raw> skins, List<Raw> capes) throws Exception {
		String body = Http.text("https://auth.tlauncher.org/skin/profile/texture/login/" + nick);
		if (body == null || body.isBlank()) return;
		JsonObject t = texturesOf(JsonParser.parseString(body).getAsJsonObject());
		addSkin("tlauncher", nick, mine, t, skins);
		addCape("tlauncher", nick, mine, t, capes);
	}

	// ---------- pastas locais skins/ e capes/ ----------

	/** versoes antigas criavam a pasta como capas/: se ela existe e capes/ ainda nao, renomeia para nao perder as capas. */
	private static void migrateOldCapeFolder() {
		Path game = FabricLoader.getInstance().getGameDir();
		Path old = game.resolve("capas");
		Path now = game.resolve("capes");
		if (Files.isDirectory(old) && !Files.exists(now)) {
			try {
				Files.move(old, now);
			} catch (IOException ignored) {
				// nao deu para renomear: capes/ sera criada vazia e a antiga fica como esta
			}
		}
	}

	private static void localFolder(String dirName, boolean cape, List<Raw> out) throws IOException {
		Path dir = FabricLoader.getInstance().getGameDir().resolve(dirName);
		if (!Files.isDirectory(dir)) {
			try {
				Files.createDirectories(dir);
			} catch (IOException ignored) {
				// sem permissao para criar: so nao lista
			}
			return;
		}
		int count = 0;
		try (Stream<Path> stream = Files.list(dir)) {
			List<Path> files = stream
					.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
					.sorted()
					.toList();
			for (Path p : files) {
				if (count >= MAX_LOCAL) break;
				byte[] png = Files.readAllBytes(p);
				boolean ok = cape ? Png.isCape(png) : Png.isSkin(png);
				if (!ok) continue;
				String name = p.getFileName().toString();
				if (name.length() > 4) name = name.substring(0, name.length() - 4);
				if (cape) {
					out.add(new Raw("localcape:" + name, name, false, false, png));
				} else {
					out.add(new Raw("local:" + name, name, Images.guessSlim(png), false, png));
				}
				count++;
			}
		}
	}

	// ---------- biblioteca do launcher oficial ----------

	private static void launcherLibrary(List<Raw> out) throws IOException {
		int count = 0;
		for (Path p : launcherFiles()) {
			if (!Files.isRegularFile(p) || Files.size(p) > 32_000_000L) continue;
			JsonObject root = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
			JsonElement skins = root.get("customSkins");
			if (skins == null || !skins.isJsonObject()) continue;
			for (Map.Entry<String, JsonElement> en : skins.getAsJsonObject().entrySet()) {
				if (count >= MAX_LAUNCHER || !en.getValue().isJsonObject()) continue;
				JsonObject o = en.getValue().getAsJsonObject();

				byte[] png = null;
				// prefere skinImage, depois qualquer data:image
				if (o.has("skinImage")) png = decodeData(o.get("skinImage"));
				if (png == null) {
					for (Map.Entry<String, JsonElement> f : o.entrySet()) {
						png = decodeData(f.getValue());
						if (png != null) break;
					}
				}
				if (png == null || !Png.isSkin(png)) continue;

				boolean slim;
				if (o.has("slim") && o.get("slim").isJsonPrimitive()) {
					slim = o.get("slim").getAsBoolean();
				} else if (o.has("model") && o.get("model").isJsonPrimitive()) {
					slim = "slim".equalsIgnoreCase(o.get("model").getAsString());
				} else {
					slim = Images.guessSlim(png);
				}

				String label = en.getKey();
				if (o.has("name") && o.get("name").isJsonPrimitive()) {
					String n = o.get("name").getAsString();
					if (n != null && !n.isBlank() && !n.equals("...")) label = n;
				}
				out.add(new Raw("launcher:" + en.getKey(), label, slim, false, png));
				count++;
			}
		}
	}

	private static List<Path> launcherFiles() {
		Set<Path> set = new LinkedHashSet<>();
		Path d = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
		for (int i = 0; i < 4 && d != null; i++, d = d.getParent()) {
			set.add(d.resolve("launcher_custom_skins.json"));
			set.add(d.resolve("launcher_skins.json"));
		}
		String home = System.getProperty("user.home", "");
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String appdata = System.getenv("APPDATA");
		if (os.contains("win") && appdata != null) {
			set.add(Path.of(appdata, ".minecraft", "launcher_custom_skins.json"));
			set.add(Path.of(appdata, ".minecraft", "launcher_skins.json"));
		} else if (os.contains("mac")) {
			Path mac = Path.of(home, "Library", "Application Support", "minecraft");
			set.add(mac.resolve("launcher_custom_skins.json"));
			set.add(mac.resolve("launcher_skins.json"));
		} else {
			set.add(Path.of(home, ".minecraft", "launcher_custom_skins.json"));
			set.add(Path.of(home, ".minecraft", "launcher_skins.json"));
		}
		return new ArrayList<>(set);
	}

	private static byte[] decodeData(JsonElement e) {
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
		String s = e.getAsString();
		if (s.length() < 40 || s.length() > 400_000) return null;
		int comma = s.indexOf("base64,");
		if (comma >= 0) s = s.substring(comma + 7);
		if (!s.startsWith("iVBOR")) return null;
		try {
			return Base64.getMimeDecoder().decode(s);
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	// ---------- texturas no formato mojang/tlauncher ----------

	private static JsonObject texturesOf(JsonObject root) {
		if (root.has("properties") && root.get("properties").isJsonArray()) {
			JsonArray props = root.getAsJsonArray("properties");
			for (JsonElement el : props) {
				JsonObject o = el.getAsJsonObject();
				if (o.has("name") && "textures".equals(o.get("name").getAsString()) && o.has("value")) {
					String dec = new String(Base64.getDecoder().decode(o.get("value").getAsString()), StandardCharsets.UTF_8);
					JsonObject inner = JsonParser.parseString(dec).getAsJsonObject();
					if (inner.has("textures") && inner.get("textures").isJsonObject()) {
						return inner.getAsJsonObject("textures");
					}
				}
			}
			return new JsonObject();
		}
		if (root.has("textures") && root.get("textures").isJsonObject()) {
			return root.getAsJsonObject("textures");
		}
		return root;
	}

	private static void addSkin(String source, String nick, boolean mine, JsonObject t, List<Raw> out) throws Exception {
		String label = mine ? source : source + ": " + nick.toLowerCase(Locale.ROOT);
		if (!t.has("SKIN") || !t.get("SKIN").isJsonObject()) return;
		JsonObject o = t.getAsJsonObject("SKIN");
		if (!o.has("url")) return;

		byte[] png = Http.get(o.get("url").getAsString(), 64_000);
		if (png == null || !Png.isSkin(png)) return;

		boolean slim;
		JsonElement meta = o.get("metadata");
		if (meta != null && meta.isJsonObject() && meta.getAsJsonObject().has("model")) {
			slim = "slim".equalsIgnoreCase(meta.getAsJsonObject().get("model").getAsString());
		} else {
			slim = Images.guessSlim(png);
		}
		out.add(new Raw(source + ":" + nick, label, slim, false, png));
	}

	private static void addCape(String source, String nick, boolean mine, JsonObject t, List<Raw> out) throws Exception {
		String label = mine ? source : source + ": " + nick.toLowerCase(Locale.ROOT);
		if (!t.has("CAPE") || !t.get("CAPE").isJsonObject()) return;
		JsonObject o = t.getAsJsonObject("CAPE");
		if (!o.has("url")) return;

		byte[] png = Http.get(o.get("url").getAsString(), 200_000);
		if (png == null || !Png.isCape(png)) return;
		out.add(new Raw(source + ":" + nick, label + " cape", false, true, png));
	}
}
