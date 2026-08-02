package name.modid;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class SomberCharterItem extends Item {
	public SomberCharterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof EnderMan enderman)) {
			return InteractionResult.PASS;
		}

		if (enderman.level() instanceof ServerLevel serverLevel) {
			((BondedEnderman) enderman).overcharged$bondTo(player.getUUID());
			enderman.stopBeingAngry();
			enderman.setTarget(null);
			enderman.setPersistenceRequired();
			enderman.spawnAtLocation(PersonalPearlItem.createFor(enderman));
			serverLevel.sendParticles(
				ParticleTypes.HEART,
				enderman.getX(),
				enderman.getY() + enderman.getBbHeight() * 0.75D,
				enderman.getZ(),
				7,
				0.5D,
				0.65D,
				0.5D,
				0.05D
			);
			stack.consume(1, player);
		}

		return InteractionResult.sidedSuccess(enderman.level().isClientSide());
	}
}
