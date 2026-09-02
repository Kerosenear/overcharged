package name.modid.mixin;

import name.modid.NetherPistonFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class NetherPistonFlightMixin implements NetherPistonFlight.Access {
	@Unique private final NetherPistonFlight overcharged$flight = new NetherPistonFlight();
	@Override public NetherPistonFlight overcharged$pistonFlight() { return overcharged$flight; }
	@Inject(method="checkFallDamage",at=@At("HEAD"))
	private void pistonLanding(double delta, boolean grounded, BlockState state, BlockPos pos, CallbackInfo ci) {
		Entity e = (Entity)(Object)this;
		if (overcharged$flight.landed(grounded,e.fallDistance)) e.fallDistance = 0;
	}
	@Inject(method="baseTick",at=@At("TAIL"))
	private void pistonFlightTick(CallbackInfo ci) {
		Entity e = (Entity)(Object)this; if (!e.level().isClientSide) overcharged$flight.tick(e);
	}
	@ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true)
	private Vec3 pistonApex(Vec3 motion, MoverType type, Vec3 original) {
		Entity e = (Entity)(Object)this;
		return !e.level().isClientSide && (type==MoverType.SELF || type==MoverType.PLAYER) ? overcharged$flight.limitMove(e,motion) : motion;
	}
	@Inject(method="getGravity",at=@At("RETURN"),cancellable=true)
	private void pistonGravity(CallbackInfoReturnable<Double> cir) {
		if (overcharged$flight.protectedFall() && cir.getReturnValue()==0) cir.setReturnValue(.08);
	}
	@Inject(method="saveWithoutId",at=@At("RETURN"))
	private void savePistonFlight(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
		if (overcharged$flight.protectedFall()) tag.put("OverchargedPistonFlight",overcharged$flight.save());
	}
	@Inject(method="load",at=@At("TAIL"))
	private void loadPistonFlight(CompoundTag tag, CallbackInfo ci) { overcharged$flight.load(tag.getCompound("OverchargedPistonFlight")); }
}
