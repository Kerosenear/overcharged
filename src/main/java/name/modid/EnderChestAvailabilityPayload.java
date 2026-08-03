package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EnderChestAvailabilityPayload(boolean available) implements CustomPacketPayload {
	public static final Type<EnderChestAvailabilityPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "ender_chest_availability")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, EnderChestAvailabilityPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL,
		EnderChestAvailabilityPayload::available,
		EnderChestAvailabilityPayload::new
	);

	@Override
	public Type<EnderChestAvailabilityPayload> type() {
		return TYPE;
	}
}
