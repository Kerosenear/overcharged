package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EnchantmentSelectionPayload(int containerId, ResourceLocation enchantmentId) implements CustomPacketPayload {
	public static final Type<EnchantmentSelectionPayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "select_enchantment")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, EnchantmentSelectionPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		EnchantmentSelectionPayload::containerId,
		ResourceLocation.STREAM_CODEC,
		EnchantmentSelectionPayload::enchantmentId,
		EnchantmentSelectionPayload::new
	);

	@Override
	public Type<EnchantmentSelectionPayload> type() {
		return TYPE;
	}
}
