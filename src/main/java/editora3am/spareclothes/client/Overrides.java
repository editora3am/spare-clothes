package editora3am.spareclothes.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** monta a skin que o mixin devolve no lugar da original. fica fora do mixin para o mixin ser minimo. */
public final class Overrides {
	private Overrides() {}

	/** devolve a skin alterada, ou null se nada muda para este jogador. a capa nunca e mexida. */
	public static PlayerSkin apply(AbstractClientPlayer self, PlayerSkin original) {
		Identifier body = null;
		boolean slim = false;

		if (self == Minecraft.getInstance().player) {
			// o seu jogador: o que esta equipado no menu
			Library.Entry s = Store.SKINS.equipped();
			if (s != null) {
				body = s.color();
				slim = s.slim();
			}
		} else {
			// outros jogadores: o que chegou pela rede (se eles tiverem o mod)
			RemoteSkins.Remote r = RemoteSkins.get(self.getUUID());
			if (r != null) {
				body = r.texture();
				slim = r.slim();
			}
		}
		if (body == null) return null;

		ClientAsset.Texture bodyAsset = new ClientAsset.ResourceTexture(body, body);
		PlayerModelType model = slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
		return new PlayerSkin(bodyAsset, original.cape(), original.elytra(), model, original.secure());
	}
}
