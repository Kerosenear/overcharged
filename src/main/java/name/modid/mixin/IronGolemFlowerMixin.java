package name.modid.mixin;

import java.util.Comparator;
import java.util.List;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IronGolem.class)
public class IronGolemFlowerMixin {
	@Unique
	private static final double OVERCHARGED_FLOWER_PICKUP_RANGE = 2.0D;

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void holdRealFlowers(CallbackInfo callbackInfo) {
		IronGolem golem = (IronGolem) (Object) this;
		if (golem.level().isClientSide()) {
			return;
		}

		ItemStack heldItem = golem.getMainHandItem();
		if (heldItem.isEmpty() && golem.tickCount % 10 == 0) {
			overcharged$pickUpNearbyFlower(golem);
			heldItem = golem.getMainHandItem();
		}

		if (heldItem.isEmpty() && golem.getOfferFlowerTick() > 0) {
			overcharged$equipFlower(golem, new ItemStack(Items.POPPY));
			heldItem = golem.getMainHandItem();
		}

		if (overcharged$isFlower(heldItem) && golem.getOfferFlowerTick() <= 1) {
			golem.offerFlower(true);
		}
	}

	@Unique
	private static void overcharged$pickUpNearbyFlower(IronGolem golem) {
		List<ItemEntity> flowers = golem.level().getEntitiesOfClass(
			ItemEntity.class,
			golem.getBoundingBox().inflate(OVERCHARGED_FLOWER_PICKUP_RANGE),
			itemEntity -> itemEntity.isAlive()
				&& !itemEntity.hasPickUpDelay()
				&& overcharged$isFlower(itemEntity.getItem())
		);
		flowers.stream()
			.min(Comparator.comparingDouble(golem::distanceToSqr))
			.ifPresent(itemEntity -> {
				ItemStack flower = itemEntity.getItem().split(1);
				overcharged$equipFlower(golem, flower);
				golem.take(itemEntity, 1);
				if (itemEntity.getItem().isEmpty()) {
					itemEntity.discard();
				}
			});
	}

	@Unique
	private static void overcharged$equipFlower(IronGolem golem, ItemStack flower) {
		golem.setItemSlot(EquipmentSlot.MAINHAND, flower);
		golem.setGuaranteedDrop(EquipmentSlot.MAINHAND);
		golem.offerFlower(true);
	}

	@Unique
	private static boolean overcharged$isFlower(ItemStack stack) {
		return stack.getItem() instanceof BlockItem blockItem
			&& blockItem.getBlock().defaultBlockState().is(BlockTags.FLOWERS);
	}
}
