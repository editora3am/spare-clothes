package editora3am.spareclothes;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** cliente para servidor: "esta e a minha capa agora" (mesma regra do broadcast). */
public record CapeUploadPayload(boolean hide, byte[] png) implements CustomPacketPayload {
	public static final Type<CapeUploadPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(SpareClothes.MOD_ID, "cape_upload"));

	public static final StreamCodec<ByteBuf, CapeUploadPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, CapeUploadPayload::hide,
			ByteBufCodecs.byteArray(SpareClothes.MAX_PNG), CapeUploadPayload::png,
			CapeUploadPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
