package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;

public class KindnessEffect extends MobEffect {
	private static final int HOSTILE_PACIFICATION_TICKS = 20 * 20;
	private static final int DROPPED_ITEM_PICKUP_DELAY_TICKS = 3 * 20;

	public KindnessEffect() {
		super(MobEffectCategory.BENEFICIAL, 0xF2D675);
	}

	@Override
	public boolean isInstantenous() {
		return true;
	}

	@Override
	public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity target, int amplifier) {
		applyKindness(target);
		return true;
	}

	@Override
	public void applyInstantenousEffect(Entity source, Entity indirectSource, net.minecraft.world.entity.LivingEntity target, int amplifier, double proximity) {
		if (proximity > 0.0D) {
			applyKindness(target);
		}
	}

	private static void applyKindness(net.minecraft.world.entity.LivingEntity target) {
		if (target.level().isClientSide() || target instanceof Player) {
			return;
		}
		if (target instanceof EtherealArcherEntity archer) {
			archer.acceptKindness();
			return;
		}

		if (target instanceof AgeableMob ageableMob && ageableMob.getAge() > 0) {
			ageableMob.setAge(0);
		}

		if (target instanceof NeutralMob neutralMob) {
			neutralMob.stopBeingAngry();
		} else if (target instanceof Mob mob && target instanceof Enemy) {
			((KindnessPacifiedMob) mob).overcharged$pacifyFor(HOSTILE_PACIFICATION_TICKS);
		}

		if (target instanceof EnderMan enderman) {
			dropEndermanBlock(enderman);
		}
		if (target instanceof IronGolem ironGolem) {
			ironGolem.offerFlower(false);
		}
		if (target instanceof Mob mob) {
			dropEquipment(mob);
		}
	}

	private static void dropEndermanBlock(EnderMan enderman) {
		BlockState carriedBlock = enderman.getCarriedBlock();
		if (carriedBlock == null) {
			return;
		}

		ItemStack droppedBlock = new ItemStack(carriedBlock.getBlock());
		CarriedBlockEntityDataHolder dataHolder = (CarriedBlockEntityDataHolder) enderman;
		CompoundTag blockEntityData = dataHolder.overcharged$getCarriedBlockEntityData();
		if (!droppedBlock.isEmpty() && blockEntityData != null) {
			CompoundTag itemData = blockEntityData.copy();
			itemData.remove("x");
			itemData.remove("y");
			itemData.remove("z");
			droppedBlock.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(itemData));
		}

		if (!droppedBlock.isEmpty()) {
			spawnWithPickupDelay(enderman, droppedBlock);
		}
		dataHolder.overcharged$setCarriedBlockEntityData(null);
		enderman.setCarriedBlock(null);
	}

	private static void dropEquipment(Mob mob) {
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			ItemStack equipped = mob.getItemBySlot(slot);
			if (equipped.isEmpty()) {
				continue;
			}

			ItemStack dropped = equipped.copy();
			mob.setItemSlot(slot, ItemStack.EMPTY);
			spawnWithPickupDelay(mob, dropped);
		}
	}

	private static void spawnWithPickupDelay(Mob mob, ItemStack stack) {
		ItemEntity droppedItem = mob.spawnAtLocation(stack);
		if (droppedItem != null) {
			droppedItem.setPickUpDelay(DROPPED_ITEM_PICKUP_DELAY_TICKS);
		}
	}
}
