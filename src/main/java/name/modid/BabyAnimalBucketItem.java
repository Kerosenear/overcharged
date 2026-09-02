package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** A bucket that stores and restores one baby animal, including its entity data. */
public final class BabyAnimalBucketItem extends Item {
	public BabyAnimalBucketItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		CustomData data = stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY);
		return EntityType.by(data.copyTag())
			.<Component>map(type -> Component.translatable("item.overcharged.baby_animal_bucket.named", type.getDescription()))
			.orElseGet(() -> super.getName(stack));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}

		Level level = context.getLevel();
		BlockPos clickedPos = context.getClickedPos();
		Direction clickedFace = context.getClickedFace();
		ItemStack stack = context.getItemInHand();
		if (!player.mayUseItemAt(clickedPos, clickedFace, stack)) {
			return InteractionResult.FAIL;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}

		CustomData storedData = stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY);
		if (storedData.isEmpty()) {
			return InteractionResult.FAIL;
		}

		BlockState clickedState = level.getBlockState(clickedPos);
		BlockPos spawnPos = clickedState.getCollisionShape(level, clickedPos).isEmpty()
			? clickedPos
			: clickedPos.relative(clickedFace);
		CompoundTag entityTag = storedData.copyTag();
		Entity entity = EntityType.loadEntityRecursive(entityTag, serverLevel, loaded -> {
			loaded.moveTo(
				spawnPos.getX() + 0.5D,
				spawnPos.getY(),
				spawnPos.getZ() + 0.5D,
				player.getYRot(),
				0.0F
			);
			loaded.setDeltaMovement(Vec3.ZERO);
			return loaded;
		});
		if (!(entity instanceof Animal animal) || !animal.isBaby() || !serverLevel.noCollision(entity)) {
			return InteractionResult.FAIL;
		}
		if (!serverLevel.tryAddFreshEntityWithPassengers(entity)) {
			return InteractionResult.FAIL;
		}

		serverLevel.playSound(player, spawnPos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.NEUTRAL, 1.0F, 1.0F);
		serverLevel.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		player.awardStat(Stats.ITEM_USED.get(this));
		if (!player.hasInfiniteMaterials()) {
			player.setItemInHand(context.getHand(), new ItemStack(Items.BUCKET));
		}
		return InteractionResult.CONSUME;
	}
}
