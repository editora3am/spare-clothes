package editora3am.spareclothes;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** cliente para servidor: "esta e a minha skin agora". png vazio = skin original. */
public record SkinUploadPayload(boolean slim, byte[] png) implements CustomPacketPayload {
	public static final Type<SkinUploadPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(SpareClothes.MOD_ID, "skin_upload"));

	public static final StreamCodec<ByteBuf, SkinUploadPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SkinUploadPayload::slim,
			ByteBufCodecs.byteArray(SpareClothes.MAX_PNG), SkinUploadPayload::png,
			SkinUploadPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
