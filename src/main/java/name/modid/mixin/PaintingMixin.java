package name.modid.mixin;

import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class PaintingMixin {
	@Inject(method = "removePassenger", at = @At("TAIL"))
	private void dropMinecartWhenPlayerDismounts(Entity passenger, CallbackInfo callbackInfo) {
		Entity entity = (Entity) (Object) this;
		if (!entity.level().isClientSide
			&& entity instanceof Minecart minecart
			&& passenger instanceof Player player
			&& player.isShiftKeyDown()
			&& !minecart.isRemoved()) {
			minecart.spawnAtLocation(Items.MINECART);
			minecart.discard();
		}
	}

	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void breakMinecartFromAnyPlayerHit(
		DamageSource damageSource,
		float amount,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> callbackInfo
	) {
		Entity entity = (Entity) (Object) this;
		if (!entity.level().isClientSide
			&& entity instanceof AbstractMinecart minecart
			&& damageSource.getEntity() instanceof Player) {
			((VehicleEntityAccessor) minecart).overcharged$destroy(damageSource);
			callbackInfo.setReturnValue(true);
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void removeVanillaPaintings(CallbackInfo callbackInfo) {
		Entity entity = (Entity) (Object) this;
		if (entity instanceof MinecartFurnace) {
			entity.discard();
			return;
		}

		if (!(entity instanceof Painting painting)
			|| painting.level().isClientSide
			|| !painting.getVariant().unwrapKey()
				.map(key -> key.location().getNamespace().equals("minecraft"))
				.orElse(true)) {
			return;
		}

		painting.discard();
	}
}
