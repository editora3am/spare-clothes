package editora3am.spareclothes;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * parte comum (servidor dedicado ou mundo aberto em lan).
 * recebe skin e capa do cliente e retransmite para os outros jogadores que tem o mod.
 */
public class SpareClothes implements ModInitializer {
	public static final String MOD_ID = "spareclothes";
	/** tamanho maximo do png enviado pela rede (bytes). */
	public static final int MAX_PNG = 32_000;
	/** intervalo minimo entre envios do mesmo jogador (nanos). o cliente ja junta os envios, isso so segura spam. */
	private static final long MIN_GAP_NS = 100_000_000L;

	private static final Map<UUID, SkinBroadcastPayload> SKINS = new ConcurrentHashMap<>();
	private static final Map<UUID, CapeBroadcastPayload> CAPES = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_SKIN = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_CAPE = new ConcurrentHashMap<>();

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(SkinUploadPayload.TYPE, SkinUploadPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SkinBroadcastPayload.TYPE, SkinBroadcastPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CapeUploadPayload.TYPE, CapeUploadPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CapeBroadcastPayload.TYPE, CapeBroadcastPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(SkinUploadPayload.TYPE, (payload, context) -> {
			ServerPlayer sender = context.player();
			UUID id = sender.getUUID();

			if (payload.png().length > 0 && !Png.isSkin(payload.png())) return;
			if (!allow(LAST_SKIN, id)) return;

			SkinBroadcastPayload out = new SkinBroadcastPayload(id, payload.slim(), payload.png());
			if (payload.png().length == 0) {
				SKINS.remove(id);
			} else {
				SKINS.put(id, out);
			}
			broadcast(context.server(), sender, out);
		});

		ServerPlayNetworking.registerGlobalReceiver(CapeUploadPayload.TYPE, (payload, context) -> {
			ServerPlayer sender = context.player();
			UUID id = sender.getUUID();

			if (payload.png().length > 0 && !Png.isCape(payload.png())) return;
			if (!allow(LAST_CAPE, id)) return;

			CapeBroadcastPayload out = new CapeBroadcastPayload(id, payload.hide(), payload.png());
			if (!payload.hide() && payload.png().length == 0) {
				CAPES.remove(id);
			} else {
				CAPES.put(id, out);
			}
			broadcast(context.server(), sender, out);
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer joined = handler.getPlayer();
			if (ServerPlayNetworking.canSend(joined, SkinBroadcastPayload.TYPE)) {
				for (SkinBroadcastPayload p : SKINS.values()) {
					if (!p.player().equals(joined.getUUID())) {
						ServerPlayNetworking.send(joined, p);
					}
				}
			}
			if (ServerPlayNetworking.canSend(joined, CapeBroadcastPayload.TYPE)) {
				for (CapeBroadcastPayload p : CAPES.values()) {
					if (!p.player().equals(joined.getUUID())) {
						ServerPlayNetworking.send(joined, p);
					}
				}
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer left = handler.getPlayer();
			UUID id = left.getUUID();
			LAST_SKIN.remove(id);
			LAST_CAPE.remove(id);
			if (SKINS.remove(id) != null) {
				broadcast(server, left, new SkinBroadcastPayload(id, false, new byte[0]));
			}
			if (CAPES.remove(id) != null) {
				broadcast(server, left, new CapeBroadcastPayload(id, false, new byte[0]));
			}
		});

		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SKINS.clear();
			CAPES.clear();
			LAST_SKIN.clear();
			LAST_CAPE.clear();
		});
	}

	/** so registra o horario quando o envio e aceito (antes, um envio recusado tambem renovava o relogio). */
	private static boolean allow(Map<UUID, Long> last, UUID id) {
		long now = System.nanoTime();
		Long prev = last.get(id);
		if (prev != null && now - prev < MIN_GAP_NS) return false;
		last.put(id, now);
		return true;
	}

	private static void broadcast(MinecraftServer server, ServerPlayer except, CustomPacketPayload payload) {
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			if (other != except && ServerPlayNetworking.canSend(other, payload.type())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
	}
}
