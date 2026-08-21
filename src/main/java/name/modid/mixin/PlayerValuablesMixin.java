package name.modid.mixin;

import name.modid.PlayerValuables;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerValuablesMixin implements PlayerValuables {
	@Unique private static final String VALUABLES_TAG = "OverchargedValuables";
	@Unique private static final EntityDataAccessor<Integer> VALUABLE_0 = SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
	@Unique private static final EntityDataAccessor<Integer> VALUABLE_1 = SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
	@Unique private static final EntityDataAccessor<Integer> VALUABLE_2 = SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
	@Unique private static final EntityDataAccessor<Integer> VALUABLE_3 = SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void defineValuables(SynchedEntityData.Builder builder, CallbackInfo callbackInfo) {
		builder.define(VALUABLE_0, 0);
		builder.define(VALUABLE_1, 0);
		builder.define(VALUABLE_2, 0);
		builder.define(VALUABLE_3, 0);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveValuables(CompoundTag tag, CallbackInfo callbackInfo) {
		CompoundTag valuables = new CompoundTag();
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			valuables.putInt(Integer.toString(slot), overcharged$getValuableCount(slot));
		}
		tag.put(VALUABLES_TAG, valuables);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadValuables(CompoundTag tag, CallbackInfo callbackInfo) {
		CompoundTag valuables = tag.getCompound(VALUABLES_TAG);
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			overcharged$setValuableCount(slot, Math.max(0, valuables.getInt(Integer.toString(slot))));
		}
	}

	@Override
	public int overcharged$getValuableCount(int slot) {
		return ((Player) (Object) this).getEntityData().get(accessor(slot));
	}

	@Override
	public void overcharged$setValuableCount(int slot, int count) {
		((Player) (Object) this).getEntityData().set(accessor(slot), Math.max(0, count));
	}

	@Unique
	private static EntityDataAccessor<Integer> accessor(int slot) {
		return switch (slot) {
			case 0 -> VALUABLE_0;
			case 1 -> VALUABLE_1;
			case 2 -> VALUABLE_2;
			case 3 -> VALUABLE_3;
			default -> throw new IndexOutOfBoundsException("Invalid valuable slot: " + slot);
		};
	}
}
