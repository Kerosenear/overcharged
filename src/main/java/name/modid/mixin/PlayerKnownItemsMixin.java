package name.modid.mixin;

import name.modid.KnownItemsHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Set;

@Mixin(Player.class)
public class PlayerKnownItemsMixin implements KnownItemsHolder {
	@Unique
	private static final String OVERCHARGED_KNOWN_ITEMS = "OverchargedKnownItems";
	@Unique
	private final Set<String> overcharged$knownItems = new HashSet<>();

	@Override
	public Set<String> overcharged$getKnownItems() {
		return overcharged$knownItems;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveKnownItems(CompoundTag tag, CallbackInfo callbackInfo) {
		CompoundTag knownItemsTag = new CompoundTag();
		for (String itemId : overcharged$knownItems) {
			knownItemsTag.putBoolean(itemId, true);
		}
		tag.put(OVERCHARGED_KNOWN_ITEMS, knownItemsTag);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadKnownItems(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$knownItems.clear();
		if (tag.contains(OVERCHARGED_KNOWN_ITEMS)) {
			overcharged$knownItems.addAll(tag.getCompound(OVERCHARGED_KNOWN_ITEMS).getAllKeys());
		}
	}
}
