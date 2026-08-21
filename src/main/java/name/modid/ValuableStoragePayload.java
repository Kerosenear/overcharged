package name.modid;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ValuableStoragePayload(int slot, boolean withdraw, int amount) implements CustomPacketPayload {
	public static final Type<ValuableStoragePayload> TYPE = new Type<>(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "valuable_storage")
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, ValuableStoragePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ValuableStoragePayload::slot,
		ByteBufCodecs.BOOL, ValuableStoragePayload::withdraw,
		ByteBufCodecs.VAR_INT, ValuableStoragePayload::amount,
		ValuableStoragePayload::new
	);

	@Override
	public Type<ValuableStoragePayload> type() {
		return TYPE;
	}
}
