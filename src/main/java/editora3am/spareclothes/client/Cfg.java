package editora3am.spareclothes.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** conteudo do config/spareclothes.json (o que esta equipado, historico de undo e opcoes). */
final class Cfg {
	static final class Data {
		/** id da skin equipada pelo mod (null = skin normal do jogo). */
		String skin;
		/** para cada skin, o que estava equipado antes dela ("" = skin normal). */
		Map<String, String> before = new LinkedHashMap<>();
		/** capa: null = capa normal do jogo, "none" = sem capa, ou o id da capa equipada. */
		String cape;
		/** para cada capa, o que valia antes dela (id ou "none"). */
		Map<String, String> capeBefore = new LinkedHashMap<>();
		List<String> extraNicks = new ArrayList<>();
		/** grava skin e capa tambem na conta da mojang (aparece no launcher). */
		boolean syncAccount = true;
		/** skin que a conta tinha antes do mod mexer (base64), para o undo voltar a ela. */
		String originalSkin;
		boolean originalSlim;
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
		if (d.capeBefore == null) d.capeBefore = new LinkedHashMap<>();
		if (d.extraNicks == null) d.extraNicks = new ArrayList<>();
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
