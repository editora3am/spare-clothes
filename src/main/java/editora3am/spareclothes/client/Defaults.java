package editora3am.spareclothes.client;

import editora3am.spareclothes.Png;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** as skins padrao do jogo (as mesmas que o launcher mostra: steve, alex, ari...). lidas do proprio jogo. */
final class Defaults {
	/** nome, pasta (modelo). o modelo de cada um segue o do launcher. */
	private static final String[][] DEFS = {
			{"steve", "wide"}, {"alex", "slim"}, {"ari", "wide"}, {"efe", "slim"}, {"kai", "wide"},
			{"makena", "slim"}, {"noor", "wide"}, {"sunny", "slim"}, {"zuri", "wide"}
	};

	private Defaults() {}

	/** roda na thread principal (usa o gerenciador de recursos). */
	static List<Sources.Raw> load() {
		List<Sources.Raw> out = new ArrayList<>();
		for (String[] d : DEFS) {
			Identifier id = Identifier.fromNamespaceAndPath("minecraft",
					"textures/entity/player/" + d[1] + "/" + d[0] + ".png");
			try {
				Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
				if (res.isEmpty()) continue;
				try (InputStream in = res.get().open()) {
					byte[] png = in.readAllBytes();
					if (Png.isSkin(png)) {
						out.add(new Sources.Raw("default:" + d[0], d[0], "slim".equals(d[1]), false, png));
					}
				}
			} catch (Exception ignored) {
				// textura ausente neste pacote de recursos: so nao aparece
			}
		}
		return out;
	}
}
