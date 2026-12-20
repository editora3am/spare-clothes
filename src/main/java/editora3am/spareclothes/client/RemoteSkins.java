package editora3am.spareclothes.client;

import com.mojang.blaze3d.platform.NativeImage;
import editora3am.spareclothes.SkinBroadcastPayload;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** skins dos outros jogadores, recebidas pela rede. */
public final class RemoteSkins {
	public record Remote(Identifier texture, boolean slim) {}

	private static final Map<UUID, Remote> SKINS = new HashMap<>();

	private RemoteSkins() {}

	public static Remote get(UUID player) {
		return SKINS.get(player);
	}

	public static void apply(SkinBroadcastPayload p) {
		Remote old = SKINS.remove(p.player());
		if (old != null) Images.release(old.texture());
		if (p.png().length == 0) return;
		NativeImage img = Images.skin(p.png());
		if (img == null) return;
		SKINS.put(p.player(), new Remote(Images.register(img), p.slim()));
	}

	public static void clearAll() {
		for (Remote r : SKINS.values()) Images.release(r.texture());
		SKINS.clear();
	}
}
