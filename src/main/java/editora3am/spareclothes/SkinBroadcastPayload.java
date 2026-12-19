package editora3am.spareclothes;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** servidor para clientes: "este jogador usa esta skin". png vazio = skin original. */
public record SkinBroadcastPayload(UUID player, boolean slim, byte[] png) implements CustomPacketPayload {
	public static final Type<SkinBroadcastPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(SpareClothes.MOD_ID, "skin_broadcast"));

	public static final StreamCodec<ByteBuf, SkinBroadcastPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, SkinBroadcastPayload::player,
			ByteBufCodecs.BOOL, SkinBroadcastPayload::slim,
			ByteBufCodecs.byteArray(SpareClothes.MAX_PNG), SkinBroadcastPayload::png,
			SkinBroadcastPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
