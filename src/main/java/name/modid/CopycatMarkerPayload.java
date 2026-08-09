package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CopycatMarkerPayload(ResourceLocation dimension, long position, boolean marked) implements CustomPacketPayload {
	public static final Type<CopycatMarkerPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "copycat_marker")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, CopycatMarkerPayload> CODEC = StreamCodec.of(
		(buffer, payload) -> {
			buffer.writeResourceLocation(payload.dimension());
			buffer.writeLong(payload.position());
			buffer.writeBoolean(payload.marked());
		},
		buffer -> new CopycatMarkerPayload(
			buffer.readResourceLocation(),
			buffer.readLong(),
			buffer.readBoolean()
		)
	);

	@Override
	public Type<CopycatMarkerPayload> type() {
		return TYPE;
	}
}
