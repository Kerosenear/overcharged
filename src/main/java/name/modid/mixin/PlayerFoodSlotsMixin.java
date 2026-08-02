package name.modid.mixin;

import name.modid.PlayerFoodSlots;
import name.modid.FoodBalanceConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerFoodSlotsMixin implements PlayerFoodSlots {
	@Unique
	private static final String FOOD_SLOTS_TAG = "OverchargedFoodSlots";
	@Unique
	private static final String FOOD_ITEM_TAG = "Item";
	@Unique
	private static final String FOOD_TIME_TAG = "Time";
	@Unique
	private static final String FOOD_INITIAL_TIME_TAG = "InitialTime";
	@Unique
	private static final String STARTING_APPLE_TAG = "OverchargedReceivedStartingApple";
	@Unique
	private boolean overcharged$receivedStartingApple;
	@Unique
	private static final EntityDataAccessor<ItemStack> FOOD_SLOT_0 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.ITEM_STACK
	);
	@Unique
	private static final EntityDataAccessor<ItemStack> FOOD_SLOT_1 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.ITEM_STACK
	);
	@Unique
	private static final EntityDataAccessor<ItemStack> FOOD_SLOT_2 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.ITEM_STACK
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_TIME_0 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_TIME_1 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_TIME_2 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_INITIAL_TIME_0 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_INITIAL_TIME_1 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);
	@Unique
	private static final EntityDataAccessor<Integer> FOOD_INITIAL_TIME_2 = SynchedEntityData.defineId(
		Player.class,
		EntityDataSerializers.INT
	);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void defineFoodSlots(SynchedEntityData.Builder builder, CallbackInfo callbackInfo) {
		builder.define(FOOD_SLOT_0, ItemStack.EMPTY);
		builder.define(FOOD_SLOT_1, ItemStack.EMPTY);
		builder.define(FOOD_SLOT_2, ItemStack.EMPTY);
		builder.define(FOOD_TIME_0, 0);
		builder.define(FOOD_TIME_1, 0);
		builder.define(FOOD_TIME_2, 0);
		builder.define(FOOD_INITIAL_TIME_0, 0);
		builder.define(FOOD_INITIAL_TIME_1, 0);
		builder.define(FOOD_INITIAL_TIME_2, 0);
	}

	@Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
	private void allowEatingAtAnyTime(boolean canAlwaysEat, CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(true);
	}

	@Inject(
		method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("HEAD"),
		cancellable = true
	)
	private void fillFoodSlot(
		Level level,
		ItemStack stack,
		FoodProperties properties,
		CallbackInfoReturnable<ItemStack> callbackInfo
	) {
		if (!level.isClientSide) {
			if (stack.is(Items.SPIDER_EYE)) {
				overcharged$setFoodSlot(SLOT_COUNT - 1, ItemStack.EMPTY, 0);
				overcharged$getPlayer().hurt(overcharged$getPlayer().damageSources().magic(), 4.0F);
				return;
			}
			if (!overcharged$tryAddFood(stack.copyWithCount(1), properties)) {
				callbackInfo.setReturnValue(stack);
			}
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void tickFoodSlots(CallbackInfo callbackInfo) {
		Player player = (Player) (Object) this;
		if (player.level().isClientSide) {
			return;
		}

		int timerDecay = player.hasEffect(MobEffects.HUNGER) ? 10 : 1;
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			int remainingTime = overcharged$getFoodTime(slot);
			if (remainingTime <= timerDecay) {
				if (!overcharged$getFoodSlot(slot).isEmpty()) {
					overcharged$setFoodSlot(slot, ItemStack.EMPTY, 0);
				}
			} else {
				overcharged$setFoodTime(slot, remainingTime - timerDecay);
			}
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveFoodSlots(CompoundTag tag, CallbackInfo callbackInfo) {
		Player player = (Player) (Object) this;
		ListTag foods = new ListTag();
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			CompoundTag food = new CompoundTag();
			food.put(FOOD_ITEM_TAG, overcharged$getFoodSlot(slot).saveOptional(player.registryAccess()));
			food.putInt(FOOD_TIME_TAG, overcharged$getFoodTime(slot));
			food.putInt(FOOD_INITIAL_TIME_TAG, overcharged$getFoodInitialTime(slot));
			foods.add(food);
		}
		tag.put(FOOD_SLOTS_TAG, foods);
		tag.putBoolean(STARTING_APPLE_TAG, overcharged$receivedStartingApple);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadFoodSlots(CompoundTag tag, CallbackInfo callbackInfo) {
		Player player = (Player) (Object) this;
		ListTag foods = tag.getList(FOOD_SLOTS_TAG, Tag.TAG_COMPOUND);
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			if (slot >= foods.size()) {
				overcharged$setFoodSlot(slot, ItemStack.EMPTY, 0);
				continue;
			}
			CompoundTag food = foods.getCompound(slot);
			ItemStack stack = ItemStack.parseOptional(
				player.registryAccess(),
				food.getCompound(FOOD_ITEM_TAG)
			);
			int remainingTime = Math.max(0, food.getInt(FOOD_TIME_TAG));
			overcharged$setFoodSlot(slot, stack, remainingTime);
			overcharged$setFoodInitialTime(
				slot,
				food.contains(FOOD_INITIAL_TIME_TAG, Tag.TAG_INT)
					? Math.max(0, food.getInt(FOOD_INITIAL_TIME_TAG))
					: remainingTime
			);
		}
		overcharged$receivedStartingApple = tag.getBoolean(STARTING_APPLE_TAG);
	}

	@Override
	public ItemStack overcharged$getFoodSlot(int slot) {
		return overcharged$getPlayer().getEntityData().get(overcharged$getFoodAccessor(slot));
	}

	@Override
	public int overcharged$getFoodTime(int slot) {
		return overcharged$getPlayer().getEntityData().get(overcharged$getTimeAccessor(slot));
	}

	@Override
	public int overcharged$getFoodInitialTime(int slot) {
		return overcharged$getPlayer().getEntityData().get(overcharged$getInitialTimeAccessor(slot));
	}

	@Override
	public void overcharged$setFoodSlot(int slot, ItemStack stack, int remainingTime) {
		overcharged$getPlayer().getEntityData().set(
			overcharged$getFoodAccessor(slot),
			stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1)
		);
		overcharged$setFoodTime(slot, Math.max(0, remainingTime));
		overcharged$setFoodInitialTime(slot, remainingTime);
	}

	@Override
	public void overcharged$setFoodInitialTime(int slot, int initialTime) {
		overcharged$getPlayer().getEntityData().set(
			overcharged$getInitialTimeAccessor(slot),
			Math.max(0, initialTime)
		);
	}

	@Override
	public void overcharged$addFood(ItemStack stack, FoodProperties properties) {
		overcharged$tryAddFood(stack, properties);
	}

	@Override
	public boolean overcharged$tryAddFood(ItemStack stack, FoodProperties properties) {
		if (!overcharged$hasAvailableFoodSlot()) {
			return false;
		}
		int duration = FoodBalanceConfig.getSettings(stack, properties).durationTicks();
		int targetSlot = -1;
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			ItemStack activeFood = overcharged$getFoodSlot(slot);
			int remainingTime = overcharged$getFoodTime(slot);
			if (activeFood.isEmpty() || remainingTime <= 0) {
				targetSlot = slot;
				break;
			}
		}
		if (targetSlot < 0) {
			int shortestTime = Integer.MAX_VALUE;
			for (int slot = 0; slot < SLOT_COUNT; slot++) {
				int remainingTime = overcharged$getFoodTime(slot);
				int initialTime = overcharged$getFoodInitialTime(slot);
				if (initialTime > 0 && remainingTime * 10 <= initialTime && remainingTime < shortestTime) {
				shortestTime = remainingTime;
				targetSlot = slot;
				}
			}
		}
		if (targetSlot < 0) {
			return false;
		}
		overcharged$setFoodSlot(targetSlot, stack, duration);
		return true;
	}

	@Override
	public boolean overcharged$hasAvailableFoodSlot() {
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			ItemStack activeFood = overcharged$getFoodSlot(slot);
			int remainingTime = overcharged$getFoodTime(slot);
			if (activeFood.isEmpty() || remainingTime <= 0) {
				return true;
			}
			int initialTime = overcharged$getFoodInitialTime(slot);
			if (initialTime > 0 && remainingTime * 10 <= initialTime) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean overcharged$hasReceivedStartingApple() {
		return overcharged$receivedStartingApple;
	}

	@Override
	public void overcharged$setReceivedStartingApple(boolean receivedStartingApple) {
		overcharged$receivedStartingApple = receivedStartingApple;
	}

	@Unique
	private void overcharged$setFoodTime(int slot, int remainingTime) {
		overcharged$getPlayer().getEntityData().set(
			overcharged$getTimeAccessor(slot),
			Math.max(0, remainingTime)
		);
	}

	@Unique
	private Player overcharged$getPlayer() {
		return (Player) (Object) this;
	}

	@Unique
	private static EntityDataAccessor<ItemStack> overcharged$getFoodAccessor(int slot) {
		return switch (slot) {
			case 0 -> FOOD_SLOT_0;
			case 1 -> FOOD_SLOT_1;
			case 2 -> FOOD_SLOT_2;
			default -> throw new IndexOutOfBoundsException("Invalid food slot: " + slot);
		};
	}

	@Unique
	private static EntityDataAccessor<Integer> overcharged$getTimeAccessor(int slot) {
		return switch (slot) {
			case 0 -> FOOD_TIME_0;
			case 1 -> FOOD_TIME_1;
			case 2 -> FOOD_TIME_2;
			default -> throw new IndexOutOfBoundsException("Invalid food slot: " + slot);
		};
	}

	@Unique
	private static EntityDataAccessor<Integer> overcharged$getInitialTimeAccessor(int slot) {
		return switch (slot) {
			case 0 -> FOOD_INITIAL_TIME_0;
			case 1 -> FOOD_INITIAL_TIME_1;
			case 2 -> FOOD_INITIAL_TIME_2;
			default -> throw new IndexOutOfBoundsException("Invalid food slot: " + slot);
		};
	}
}
