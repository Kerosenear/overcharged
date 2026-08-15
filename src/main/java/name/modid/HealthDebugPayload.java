package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HealthDebugPayload(boolean enabled) implements CustomPacketPayload {
	public static final Type<HealthDebugPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "health_debug")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, HealthDebugPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL,
		HealthDebugPayload::enabled,
		HealthDebugPayload::new
	);

	@Override
	public Type<HealthDebugPayload> type() {
		return TYPE;
	}
}
