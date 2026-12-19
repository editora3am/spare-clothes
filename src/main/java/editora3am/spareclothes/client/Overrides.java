package editora3am.spareclothes.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** monta a skin/capa que o mixin devolve no lugar da original. fica fora do mixin para o mixin ser minimo. */
public final class Overrides {
	private Overrides() {}

	/** devolve a skin alterada, ou null se nada muda para este jogador. */
	public static PlayerSkin apply(AbstractClientPlayer self, PlayerSkin original) {
		Identifier body = null;
		boolean slim = false;
		int capeMode = 0; // 0 = nao mexe, 1 = esconde, 2 = mostra a capa abaixo
		Identifier cape = null;

		if (self == Minecraft.getInstance().player) {
			// o seu jogador: o que esta equipado no menu
			Library.Entry s = Store.SKINS.equipped();
			if (s != null) {
				body = s.color();
				slim = s.slim();
			}
			capeMode = Store.CAPES.mode();
			if (capeMode == 2) cape = Store.CAPES.equipped().color();
		} else {
			// outros jogadores: o que chegou pela rede (se eles tiverem o mod)
			RemoteSkins.Remote r = RemoteSkins.get(self.getUUID());
			if (r != null) {
				body = r.texture();
				slim = r.slim();
			}
			RemoteSkins.RemoteCape rc = RemoteSkins.getCape(self.getUUID());
			if (rc != null) {
				if (rc.hide() || rc.texture() == null) {
					capeMode = 1;
				} else {
					capeMode = 2;
					cape = rc.texture();
				}
			}
		}
		if (body == null && capeMode == 0) return null;

		ClientAsset.Texture bodyAsset = body != null
				? new ClientAsset.ResourceTexture(body, body)
				: original.body();
		ClientAsset.Texture capeAsset = original.cape();
		ClientAsset.Texture elytraAsset = original.elytra();
		if (capeMode == 1) {
			capeAsset = null;
			elytraAsset = null;
		} else if (capeMode == 2) {
			capeAsset = new ClientAsset.ResourceTexture(cape, cape);
			// as asas usam a mesma textura da capa
			elytraAsset = capeAsset;
		}
		PlayerModelType model = body != null
				? (slim ? PlayerModelType.SLIM : PlayerModelType.WIDE)
				: original.model();
		return new PlayerSkin(bodyAsset, capeAsset, elytraAsset, model, original.secure());
	}
}
