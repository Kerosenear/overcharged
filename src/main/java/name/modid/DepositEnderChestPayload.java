package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DepositEnderChestPayload() implements CustomPacketPayload {
	public static final Type<DepositEnderChestPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "deposit_ender_chest")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, DepositEnderChestPayload> CODEC = StreamCodec.unit(
		new DepositEnderChestPayload()
	);

	@Override
	public Type<DepositEnderChestPayload> type() {
		return TYPE;
	}
}
