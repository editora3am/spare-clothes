package editora3am.spareclothes.client;

import editora3am.spareclothes.SkinUploadPayload;
import editora3am.spareclothes.SpareClothes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * envia ao servidor (ou lan) a skin que esta equipada agora.
 * os envios sao juntados: trocas seguidas viram um envio so, com o estado final (o servidor nunca perde a ultima).
 */
public final class ClientNet {
	private static final byte[] EMPTY = new byte[0];
	private static final long DEBOUNCE_NS = 250_000_000L;

	private static boolean pending;
	private static long due;

	private ClientNet() {}

	public static void sendCurrent() {
		pending = true;
		due = System.nanoTime() + DEBOUNCE_NS;
	}

	/** chamado a cada tick do cliente. */
	public static void tick() {
		if (!pending || System.nanoTime() - due < 0) return;
		pending = false;
		if (Minecraft.getInstance().player == null) return;
		flush();
	}

	private static void flush() {
		// servidor sem o mod: nao faz nada
		if (!ClientPlayNetworking.canSend(SkinUploadPayload.TYPE)) return;
		Library.Entry e = Store.SKINS.equipped();
		byte[] png = e == null ? EMPTY : e.png();
		if (png.length <= SpareClothes.MAX_PNG) {
			ClientPlayNetworking.send(new SkinUploadPayload(e != null && e.slim(), png));
		}
	}
}
