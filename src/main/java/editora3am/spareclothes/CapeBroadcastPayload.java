package editora3am.spareclothes;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/**
 * servidor para clientes: "este jogador usa esta capa".
 * hide = true esconde a capa; hide = false e png vazio = sem alteracao (vale a capa normal do jogo).
 */
public record CapeBroadcastPayload(UUID player, boolean hide, byte[] png) implements CustomPacketPayload {
	public static final Type<CapeBroadcastPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(SpareClothes.MOD_ID, "cape_broadcast"));

	public static final StreamCodec<ByteBuf, CapeBroadcastPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, CapeBroadcastPayload::player,
			ByteBufCodecs.BOOL, CapeBroadcastPayload::hide,
			ByteBufCodecs.byteArray(SpareClothes.MAX_PNG), CapeBroadcastPayload::png,
			CapeBroadcastPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
