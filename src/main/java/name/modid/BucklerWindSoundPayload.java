package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record BucklerWindSoundPayload() implements CustomPacketPayload {
	public static final Type<BucklerWindSoundPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "buckler_wind_sound")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, BucklerWindSoundPayload> CODEC = StreamCodec.unit(new BucklerWindSoundPayload());

	@Override
	public Type<BucklerWindSoundPayload> type() {
		return TYPE;
	}
}
