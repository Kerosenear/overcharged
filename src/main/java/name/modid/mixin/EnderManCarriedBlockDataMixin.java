package name.modid.mixin;

import java.util.UUID;

import name.modid.BondedEnderman;
import name.modid.CarriedBlockEntityDataHolder;
import name.modid.LapisMarkBlock;
import name.modid.LapisMarkDirectedEnderman;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderMan.class)
public class EnderManCarriedBlockDataMixin implements BondedEnderman, CarriedBlockEntityDataHolder, LapisMarkDirectedEnderman {
	@Shadow
	@Final
	private static EntityDataAccessor<Boolean> DATA_CREEPY;

	@Unique
	private static final String OVERCHARGED_CARRIED_BLOCK_ENTITY_DATA = "OverchargedCarriedBlockEntityData";
	@Unique
	private static final String OVERCHARGED_BONDED_PLAYER = "OverchargedBondedPlayer";
	@Unique
	private CompoundTag overcharged$carriedBlockEntityData;
	@Unique
	private UUID overcharged$bondedPlayer;
	@Unique
	private BlockPos overcharged$lapisMarkPosition;
	@Unique
	private long overcharged$lastLapisMarkCommandTick;

	@Override
	public CompoundTag overcharged$getCarriedBlockEntityData() {
		return overcharged$carriedBlockEntityData;
	}

	@Override
	public void overcharged$setCarriedBlockEntityData(CompoundTag data) {
		overcharged$carriedBlockEntityData = data == null ? null : data.copy();
	}

	@Override
	public void overcharged$bondTo(UUID playerId) {
		overcharged$bondedPlayer = playerId;
	}

	@Override
	public boolean overcharged$isBondedTo(UUID playerId) {
		return overcharged$bondedPlayer != null && overcharged$bondedPlayer.equals(playerId);
	}

	@Override
	public void overcharged$followLapisMark(BlockPos position) {
		EnderMan enderman = (EnderMan) (Object) this;
		overcharged$lapisMarkPosition = position.immutable();
		overcharged$lastLapisMarkCommandTick = enderman.level().getGameTime();
		enderman.getEntityData().set(DATA_CREEPY, true);
	}

	@Override
	public void overcharged$stopFollowingLapisMark() {
		EnderMan enderman = (EnderMan) (Object) this;
		overcharged$lapisMarkPosition = null;
		enderman.getEntityData().set(DATA_CREEPY, enderman.getTarget() != null);
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void clearDestroyedLapisMarkState(CallbackInfo callbackInfo) {
		if (overcharged$lapisMarkPosition == null) {
			return;
		}

		EnderMan enderman = (EnderMan) (Object) this;
		boolean commandExpired = enderman.level().getGameTime() - overcharged$lastLapisMarkCommandTick > 10;
		boolean markRemoved = !(enderman.level().getBlockState(overcharged$lapisMarkPosition).getBlock() instanceof LapisMarkBlock);
		if (commandExpired || markRemoved) {
			overcharged$stopFollowingLapisMark();
		} else {
			enderman.getEntityData().set(DATA_CREEPY, true);
		}
	}

	@Inject(method = "isLookingAtMe", at = @At("HEAD"), cancellable = true)
	private void ignoreBondedPlayerGaze(net.minecraft.world.entity.player.Player player, CallbackInfoReturnable<Boolean> callbackInfo) {
		EnderMan enderman = (EnderMan) (Object) this;
		if (overcharged$isBondedTo(player.getUUID()) && !enderman.isAngryAt(player)) {
			callbackInfo.setReturnValue(false);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveCarriedBlockEntityData(CompoundTag tag, CallbackInfo callbackInfo) {
		if (overcharged$carriedBlockEntityData != null) {
			tag.put(OVERCHARGED_CARRIED_BLOCK_ENTITY_DATA, overcharged$carriedBlockEntityData.copy());
		}
		if (overcharged$bondedPlayer != null) {
			tag.putUUID(OVERCHARGED_BONDED_PLAYER, overcharged$bondedPlayer);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadCarriedBlockEntityData(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$carriedBlockEntityData = tag.contains(OVERCHARGED_CARRIED_BLOCK_ENTITY_DATA)
			? tag.getCompound(OVERCHARGED_CARRIED_BLOCK_ENTITY_DATA).copy()
			: null;
		overcharged$bondedPlayer = tag.hasUUID(OVERCHARGED_BONDED_PLAYER)
			? tag.getUUID(OVERCHARGED_BONDED_PLAYER)
			: null;
	}
}
