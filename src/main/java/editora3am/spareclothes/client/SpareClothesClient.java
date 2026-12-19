package editora3am.spareclothes.client;

import editora3am.spareclothes.CapeBroadcastPayload;
import editora3am.spareclothes.SkinBroadcastPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class SpareClothesClient implements ClientModInitializer {
	public static final String MOD_ID = "spareclothes";

	private static final int KEY_F10 = 291; // tecla f10 (GLFW_KEY_F10)

	private static KeyMapping openKey;
	private static boolean started;

	/** a tecla de abrir/fechar a janela (a tela usa para fechar ao apertar de novo). */
	static KeyMapping openKey() {
		return openKey;
	}

	@Override
	public void onInitializeClient() {
		Store.init();

		KeyMapping.Category category =
				KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		// tecla padrao: f10 (pode ser trocada em opcoes > controles)
		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.spareclothes.open",
				KEY_F10,
				category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			// primeira carga das listas, ja com a conta do launcher disponivel
			if (!started && mc.getUser() != null) {
				started = true;
				Store.refresh(true);
			}
			ClientNet.tick();
			Store.tickPoll(mc);
			while (openKey.consumeClick()) {
				if (mc.player != null && mc.gui.screen() == null) {
					Store.refresh(false);
					mc.getSoundManager().play(
							net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
									net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F));
					mc.gui.setScreen(new SpareScreen());
				}
			}
		});

		// skins e capas dos outros jogadores chegando pela rede
		ClientPlayNetworking.registerGlobalReceiver(SkinBroadcastPayload.TYPE,
				(payload, context) -> context.client().execute(() -> RemoteSkins.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(CapeBroadcastPayload.TYPE,
				(payload, context) -> context.client().execute(() -> RemoteSkins.applyCape(payload)));

		// ao entrar em um mundo ou servidor: limpa o que sobrou e manda o seu visual
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			RemoteSkins.clearAll();
			ClientNet.sendCurrent();
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RemoteSkins.clearAll());
	}
}
