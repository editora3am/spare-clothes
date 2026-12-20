package editora3am.spareclothes.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** conteudo do config/spareclothes.json (a skin equipada e o historico de undo). */
final class Cfg {
	static final class Data {
		/** id da skin equipada pelo mod (null = skin normal do jogo). */
		String skin;
		/** para cada skin, o que estava equipado antes dela (\"\" = skin normal). */
		Map<String, String> before = new LinkedHashMap<>();
	}

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	static Data d = new Data();

	private Cfg() {}

	static void load() {
		try {
			Path f = file();
			if (Files.isRegularFile(f)) {
				Data c = GSON.fromJson(Files.readString(f), Data.class);
				if (c != null) d = c;
			}
		} catch (Exception e) {
			LOGGER.warn("nao consegui ler o config", e);
		}
		if (d.before == null) d.before = new LinkedHashMap<>();
	}

	static void save() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(d));
		} catch (IOException e) {
			LOGGER.warn("nao consegui salvar o config", e);
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("spareclothes.json");
	}
}
