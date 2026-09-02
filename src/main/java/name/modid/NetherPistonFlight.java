package name.modid;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Per-entity, saved, single-flight protection. No global UUID map or timeout
 * which could expire while falling off a cliff, unloading, or reconnecting. */
public final class NetherPistonFlight {
	public interface Access { NetherPistonFlight overcharged$pistonFlight(); }
	public static final double HEIGHT = 50;
	private boolean protectedFall, airborne, capped;
	private double ceiling;
	public boolean protectedFall() { return protectedFall; }
	public void clear() { protectedFall = false; airborne = false; capped = false; }
	public void launch(Entity entity) {
		clear(); double gravity = Math.max(.001,entity.getGravity());
		if (entity.getGravity()==0) gravity = .08;
		double drag = entity instanceof Projectile ? .99 : .98;
		double velocity = impulse(gravity,drag);
		// Item/TNT/falling-block ticks subtract gravity before their first move.
		if (entity instanceof ItemEntity || entity instanceof PrimedTnt || entity instanceof FallingBlockEntity) velocity += gravity;
		protectedFall = true; ceiling = entity.getY()+HEIGHT;
		entity.fallDistance = 0; entity.setOnGround(false);
		entity.setDeltaMovement(entity.getDeltaMovement().x,velocity,entity.getDeltaMovement().z);
		entity.hasImpulse = true; entity.hurtMarked = true;
	}
	/** Vanilla airborne integration, not sqrt(2gh): Minecraft applies drag. */
	public static double apex(double velocity, double gravity, double drag) {
		double height = 0;
		for (int i = 0; i < 10000 && velocity > 0; i++) { height += velocity; velocity = (velocity-gravity)*drag; }
		return height;
	}
	public static double impulse(double gravity, double drag) {
		double low = 0, high = 16;
		for (int i = 0; i < 64; i++) { double mid = (low+high)/2; if (apex(mid,gravity,drag)<HEIGHT) low = mid; else high = mid; }
		return (low+high)/2;
	}
	/** Stop upward overshoot for entity classes with a different drag law.
	 * Normal collision still wins: a ceiling stops the jump; no teleporting. */
	public Vec3 limitMove(Entity e, Vec3 motion) {
		if (!protectedFall || motion.y<=0) return motion;
		double remaining = Math.max(0,ceiling-e.getY());
		if (motion.y < remaining) return motion;
		capped = true;
		e.setDeltaMovement(e.getDeltaMovement().x,0,e.getDeltaMovement().z); e.hurtMarked = true;
		return new Vec3(motion.x,remaining,motion.z);
	}
	public void tick(Entity e) {
		if (!protectedFall) return;
		if (!e.onGround()) airborne = true;
		if (airborne && (e.onGround() || e.isInWater() || e.isInLava()
			|| e instanceof net.minecraft.world.entity.LivingEntity living && living.isFallFlying())) clear();
	}
	public boolean landed(boolean onGround, float distance) {
		if (!protectedFall || !onGround || distance<=0 && !airborne) return false;
		clear(); return true;
	}
	public CompoundTag save() {
		CompoundTag tag = new CompoundTag(); tag.putBoolean("Protected",protectedFall); tag.putBoolean("Airborne",airborne);
		tag.putBoolean("Capped",capped); tag.putDouble("Ceiling",ceiling); return tag;
	}
	public void load(CompoundTag tag) {
		protectedFall = tag.getBoolean("Protected"); airborne = tag.getBoolean("Airborne"); capped = tag.getBoolean("Capped"); ceiling = tag.getDouble("Ceiling");
	}
}
