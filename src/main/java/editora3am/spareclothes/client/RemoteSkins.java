package editora3am.spareclothes.client;

import com.mojang.blaze3d.platform.NativeImage;
import editora3am.spareclothes.CapeBroadcastPayload;
import editora3am.spareclothes.SkinBroadcastPayload;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** skins e capas dos outros jogadores, recebidas pela rede. */
public final class RemoteSkins {
	public record Remote(Identifier texture, boolean slim) {}

	/** hide = true esconde a capa; senao texture e a capa a mostrar. */
	public record RemoteCape(Identifier texture, boolean hide) {}

	private static final Map<UUID, Remote> SKINS = new HashMap<>();
	private static final Map<UUID, RemoteCape> CAPES = new HashMap<>();

	private RemoteSkins() {}

	public static Remote get(UUID player) {
		return SKINS.get(player);
	}

	public static RemoteCape getCape(UUID player) {
		return CAPES.get(player);
	}

	public static void apply(SkinBroadcastPayload p) {
		Remote old = SKINS.remove(p.player());
		if (old != null) Images.release(old.texture());
		if (p.png().length == 0) return;
		NativeImage img = Images.skin(p.png());
		if (img == null) return;
		SKINS.put(p.player(), new Remote(Images.register(img), p.slim()));
	}

	public static void applyCape(CapeBroadcastPayload p) {
		RemoteCape old = CAPES.remove(p.player());
		if (old != null) Images.release(old.texture());
		if (p.hide()) {
			CAPES.put(p.player(), new RemoteCape(null, true));
			return;
		}
		if (p.png().length == 0) return;
		NativeImage img = Images.cape(p.png());
		if (img == null) return;
		CAPES.put(p.player(), new RemoteCape(Images.register(img), false));
	}

	public static void clearAll() {
		for (Remote r : SKINS.values()) Images.release(r.texture());
		for (RemoteCape c : CAPES.values()) Images.release(c.texture());
		SKINS.clear();
		CAPES.clear();
	}
}
