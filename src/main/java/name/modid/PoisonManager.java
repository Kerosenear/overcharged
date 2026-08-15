package name.modid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class PoisonManager {
	private static final int DAMAGE_TICKS_PER_SOURCE = 6;
	private static final int DAMAGE_INTERVAL_TICKS = 25;
	private static final ThreadLocal<PoisonApplication> CURRENT_APPLICATION = new ThreadLocal<>();
	private static final Map<UUID, ActivePoisonTarget> ACTIVE_POISONS = new HashMap<>();

	private PoisonManager() {
	}

	public static MobEffectInstance normalizeDuration(MobEffectInstance effect) {
		if (!effect.is(MobEffects.POISON) || effect.getDuration() == MobEffectInstance.INFINITE_DURATION) {
			return effect;
		}
		return new MobEffectInstance(
			effect.getEffect(),
			DAMAGE_TICKS_PER_SOURCE * DAMAGE_INTERVAL_TICKS,
			effect.getAmplifier(),
			effect.isAmbient(),
			effect.isVisible(),
			effect.showIcon()
		);
	}

	public static void beginSource(String sourceKey) {
		CURRENT_APPLICATION.set(new PoisonApplication(sourceKey, 1.0F));
	}

	public static void beginSource(String sourceKey, float damagePerTick) {
		CURRENT_APPLICATION.set(new PoisonApplication(sourceKey, Math.max(1.0F, damagePerTick)));
	}

	public static void endSource() {
		CURRENT_APPLICATION.remove();
	}

	public static void apply(LivingEntity target, MobEffectInstance effect, Entity source) {
		if (target.level().isClientSide || !effect.is(MobEffects.POISON)) {
			return;
		}
		PoisonApplication application = CURRENT_APPLICATION.get();
		String sourceKey = application == null ? sourceKey(source) : application.sourceKey();
		float damagePerTick = application == null ? 1.0F : application.damagePerTick();
		ACTIVE_POISONS
			.computeIfAbsent(target.getUUID(), ignored -> new ActivePoisonTarget(target))
			.sources()
			.put(sourceKey, new ActivePoison(DAMAGE_TICKS_PER_SOURCE, DAMAGE_INTERVAL_TICKS, damagePerTick));
	}

	public static void applyWeaponPoison(LivingEntity target, Entity attacker, String sourceKey, int damagePerTick) {
		if (target.level().isClientSide) {
			return;
		}
		beginSource(sourceKey, damagePerTick);
		try {
			target.addEffect(new MobEffectInstance(MobEffects.POISON, DAMAGE_TICKS_PER_SOURCE * DAMAGE_INTERVAL_TICKS), attacker);
		} finally {
			endSource();
		}
	}

	public static void tick(MinecraftServer server) {
		Iterator<Map.Entry<UUID, ActivePoisonTarget>> targets = ACTIVE_POISONS.entrySet().iterator();
		while (targets.hasNext()) {
			ActivePoisonTarget targetPoison = targets.next().getValue();
			LivingEntity target = targetPoison.target();
			if (!target.isAlive() || target.level().isClientSide) {
				targets.remove();
				continue;
			}

			Iterator<ActivePoison> poisons = targetPoison.sources().values().iterator();
			float pendingDamage = 0.0F;
			while (poisons.hasNext()) {
				ActivePoison poison = poisons.next();
				if (poison.shouldDealDamage()) {
					pendingDamage += poison.damagePerTick();
				}
				if (poison.isFinished()) {
					poisons.remove();
				}
			}
			if (pendingDamage > 0.0F && target.getHealth() > 1.0F) {
				float poisonDamage = Math.min(pendingDamage, target.getHealth() - 1.0F);
				target.invulnerableTime = 0;
				target.hurt(target.damageSources().magic(), poisonDamage);
			}
			if (targetPoison.sources().isEmpty()) {
				targets.remove();
			}
		}
	}

	public static String sourceKeyForWeapon(ItemStack weapon) {
		if (weapon == null || weapon.isEmpty()) {
			return "minecraft:dispenser";
		}
		return BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString();
	}

	private static String sourceKey(Entity source) {
		if (source instanceof PoisonSourceHolder holder && holder.overcharged$getPoisonSourceKey() != null) {
			return holder.overcharged$getPoisonSourceKey();
		}
		return source == null
			? "overcharged:unknown_poison_source"
			: BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).toString();
	}

	private record ActivePoisonTarget(LivingEntity target, Map<String, ActivePoison> sources) {
		private ActivePoisonTarget(LivingEntity target) {
			this(target, new HashMap<>());
		}
	}

	private static final class ActivePoison {
		private int remainingDamageTicks;
		private int ticksUntilDamage;
		private final int damageInterval;
		private final float damagePerTick;

		private ActivePoison(int remainingDamageTicks, int damageInterval, float damagePerTick) {
			this.remainingDamageTicks = remainingDamageTicks;
			this.ticksUntilDamage = 0;
			this.damageInterval = damageInterval;
			this.damagePerTick = damagePerTick;
		}

		private boolean shouldDealDamage() {
			if (ticksUntilDamage > 0) {
				ticksUntilDamage--;
				return false;
			}
			remainingDamageTicks--;
			ticksUntilDamage = damageInterval - 1;
			return true;
		}

		private boolean isFinished() {
			return remainingDamageTicks <= 0;
		}

		private float damagePerTick() {
			return damagePerTick;
		}
	}

	private record PoisonApplication(String sourceKey, float damagePerTick) {
	}
}
