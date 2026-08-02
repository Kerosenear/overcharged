package name.modid;

import java.util.UUID;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public class PersonalPearlItem extends EnderpearlItem {
	private static final String ENDERMAN_ID = "OverchargedEndermanId";
	private static final String ENDERMAN_DIMENSION = "OverchargedEndermanDimension";
	private static final String ENDERMAN_X = "OverchargedEndermanX";
	private static final String ENDERMAN_Y = "OverchargedEndermanY";
	private static final String ENDERMAN_Z = "OverchargedEndermanZ";

	public PersonalPearlItem(Properties properties) {
		super(properties);
	}

	public static ItemStack createFor(EnderMan enderman) {
		ItemStack stack = new ItemStack(Overcharged.PERSONAL_PEARL);
		CompoundTag data = new CompoundTag();
		data.putUUID(ENDERMAN_ID, enderman.getUUID());
		data.putString(ENDERMAN_DIMENSION, enderman.level().dimension().location().toString());
		data.putInt(ENDERMAN_X, enderman.getBlockX());
		data.putInt(ENDERMAN_Y, enderman.getBlockY());
		data.putInt(ENDERMAN_Z, enderman.getBlockZ());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		PersonalPearlTracker.remember(enderman);
		return stack;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		UUID endermanId = getEndermanId(stack);
		if (endermanId == null) {
			return InteractionResultHolder.fail(stack);
		}

		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResultHolder.sidedSuccess(stack, true);
		}

		PersonalPearlTracker.EndermanLocation fallbackLocation = getFallbackLocation(stack);
		Entity boundEntity = PersonalPearlTracker.findAndLoad(serverLevel, endermanId, fallbackLocation);
		if (!(boundEntity instanceof EnderMan enderman) || !enderman.isAlive()) {
			player.displayClientMessage(Component.translatable("message.overcharged.personal_pearl_unavailable"), true);
			return InteractionResultHolder.fail(stack);
		}

		serverLevel.playSound(
			null,
			player.getX(),
			player.getY(),
			player.getZ(),
			SoundEvents.ENDER_PEARL_THROW,
			SoundSource.NEUTRAL,
			0.5F,
			0.4F / (serverLevel.getRandom().nextFloat() * 0.4F + 0.8F)
		);

		ItemStack returnedPearl = stack.copyWithCount(1);
		ThrownEnderpearl pearl = new ThrownEnderpearl(serverLevel, player);
		pearl.setOwner(enderman);
		pearl.setItem(returnedPearl);
		pearl.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
		serverLevel.addFreshEntity(pearl);
		PersonalPearlTracker.track(pearl, returnedPearl, enderman);

		player.awardStat(Stats.ITEM_USED.get(this));
		player.getCooldowns().addCooldown(this, 20);
		stack.consume(1, player);
		return InteractionResultHolder.sidedSuccess(stack, false);
	}

	private static UUID getEndermanId(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}

		CompoundTag tag = data.copyTag();
		return tag.hasUUID(ENDERMAN_ID) ? tag.getUUID(ENDERMAN_ID) : null;
	}

	private static PersonalPearlTracker.EndermanLocation getFallbackLocation(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}

		CompoundTag tag = data.copyTag();
		if (!tag.contains(ENDERMAN_DIMENSION)
			|| !tag.contains(ENDERMAN_X)
			|| !tag.contains(ENDERMAN_Y)
			|| !tag.contains(ENDERMAN_Z)) {
			return null;
		}

		ResourceLocation dimensionId = ResourceLocation.tryParse(tag.getString(ENDERMAN_DIMENSION));
		if (dimensionId == null) {
			return null;
		}
		return new PersonalPearlTracker.EndermanLocation(
			ResourceKey.create(Registries.DIMENSION, dimensionId),
			new BlockPos(
				tag.getInt(ENDERMAN_X),
				tag.getInt(ENDERMAN_Y),
				tag.getInt(ENDERMAN_Z)
			)
		);
	}
}
