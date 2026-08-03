package name.modid.mixin;

import name.modid.KnownItemsHolder;
import name.modid.NetherPortalOriginHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Mixin(Player.class)
public class PlayerKnownItemsMixin implements KnownItemsHolder, NetherPortalOriginHolder {
	@Unique
	private static final String OVERCHARGED_KNOWN_ITEMS = "OverchargedKnownItems";
	@Unique
	private static final String OVERCHARGED_NETHER_PORTAL_DIMENSION = "OverchargedNetherPortalDimension";
	@Unique
	private static final String OVERCHARGED_NETHER_PORTAL_POSITION = "OverchargedNetherPortalPosition";
	@Unique
	private final Set<String> overcharged$knownItems = new HashSet<>();
	@Unique
	private ResourceKey<Level> overcharged$netherPortalDimension;
	@Unique
	private BlockPos overcharged$netherPortalPosition;

	@Override
	public Set<String> overcharged$getKnownItems() {
		return overcharged$knownItems;
	}

	@Override
	public void overcharged$setNetherPortalOrigin(ResourceKey<Level> dimension, BlockPos position) {
		overcharged$netherPortalDimension = dimension;
		overcharged$netherPortalPosition = position.immutable();
	}

	@Override
	public Optional<NetherPortalOrigin> overcharged$getNetherPortalOrigin() {
		return overcharged$netherPortalDimension == null || overcharged$netherPortalPosition == null
			? Optional.empty()
			: Optional.of(new NetherPortalOriginHolder.NetherPortalOrigin(
				overcharged$netherPortalDimension,
				overcharged$netherPortalPosition
			));
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveKnownItems(CompoundTag tag, CallbackInfo callbackInfo) {
		CompoundTag knownItemsTag = new CompoundTag();
		for (String itemId : overcharged$knownItems) {
			knownItemsTag.putBoolean(itemId, true);
		}
		tag.put(OVERCHARGED_KNOWN_ITEMS, knownItemsTag);
		if (overcharged$netherPortalDimension != null && overcharged$netherPortalPosition != null) {
			tag.putString(OVERCHARGED_NETHER_PORTAL_DIMENSION, overcharged$netherPortalDimension.location().toString());
			tag.putLong(OVERCHARGED_NETHER_PORTAL_POSITION, overcharged$netherPortalPosition.asLong());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadKnownItems(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$knownItems.clear();
		if (tag.contains(OVERCHARGED_KNOWN_ITEMS)) {
			overcharged$knownItems.addAll(tag.getCompound(OVERCHARGED_KNOWN_ITEMS).getAllKeys());
		}
		overcharged$netherPortalDimension = null;
		overcharged$netherPortalPosition = null;
		if (tag.contains(OVERCHARGED_NETHER_PORTAL_DIMENSION) && tag.contains(OVERCHARGED_NETHER_PORTAL_POSITION)) {
			ResourceLocation dimensionId = ResourceLocation.tryParse(tag.getString(OVERCHARGED_NETHER_PORTAL_DIMENSION));
			if (dimensionId != null) {
				overcharged$netherPortalDimension = ResourceKey.create(Registries.DIMENSION, dimensionId);
				overcharged$netherPortalPosition = BlockPos.of(tag.getLong(OVERCHARGED_NETHER_PORTAL_POSITION));
			}
		}
	}
}
