package editora3am.spareclothes.client;

import editora3am.spareclothes.Png;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** a unica fonte de skins: os arquivos .png da pasta skins/ (na pasta do jogo). nao acessa a internet. */
final class Sources {
	record Raw(String id, String label, boolean slim, byte[] png) {}

	record Result(List<Raw> skins, boolean failed) {}

	private static final Logger LOGGER = LoggerFactory.getLogger("spareclothes");
	private static final int MAX_LOCAL = 64;

	private Sources() {}

	static Result fetch() {
		List<Raw> skins = new ArrayList<>();
		boolean failed = false;
		try {
			localFolder(skins);
		} catch (Exception e) {
			failed = true;
			LOGGER.warn("pasta skins/ falhou: {}", e.toString());
		}
		return new Result(dedupe(skins), failed);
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

	private static void localFolder(List<Raw> out) throws IOException {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("skins");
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
				if (!Png.isSkin(png)) continue;
				String name = p.getFileName().toString();
				if (name.length() > 4) name = name.substring(0, name.length() - 4);
				out.add(new Raw("local:" + name, name, Images.guessSlim(png), png));
				count++;
			}
		}
	}
}
