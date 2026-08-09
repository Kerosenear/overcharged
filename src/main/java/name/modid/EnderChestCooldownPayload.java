package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EnderChestCooldownPayload(int ticks) implements CustomPacketPayload {
	public static final Type<EnderChestCooldownPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "ender_chest_cooldown")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, EnderChestCooldownPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		EnderChestCooldownPayload::ticks,
		EnderChestCooldownPayload::new
	);

	@Override
	public Type<EnderChestCooldownPayload> type() {
		return TYPE;
	}
}
