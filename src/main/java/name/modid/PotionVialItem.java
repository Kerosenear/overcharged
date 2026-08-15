package name.modid;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

/** A stackable potion container that is consumed together with its contents. */
public class PotionVialItem extends PotionItem {
	private static final int DRINK_DURATION_TICKS = 16;
	public PotionVialItem(Properties properties) {
		super(properties);
	}

	@Override
	public String getDescriptionId(ItemStack stack) {
		PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		return Potion.getName(contents.potion(), Items.POTION.getDescriptionId() + ".effect.");
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity livingEntity) {
		return DRINK_DURATION_TICKS;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.DRINK;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
		Player player = livingEntity instanceof Player value ? value : null;
		if (player instanceof ServerPlayer serverPlayer) {
			CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
		}
		if (!level.isClientSide) {
			PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
			contents.forEachEffect(effect -> applyEffect(effect, player, livingEntity));
		}
		if (player != null) {
			player.awardStat(Stats.ITEM_USED.get(this));
			stack.consume(1, player);
		}
		livingEntity.gameEvent(GameEvent.DRINK);
		return stack;
	}

	private static void applyEffect(MobEffectInstance effect, Player player, LivingEntity target) {
		if (effect.getEffect().value().isInstantenous()) {
			effect.getEffect().value().applyInstantenousEffect(player, player, target, effect.getAmplifier(), 1.0D);
		} else {
			target.addEffect(effect);
		}
	}
}
