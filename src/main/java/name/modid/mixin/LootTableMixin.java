package name.modid.mixin;

import name.modid.CopperContent;
import name.modid.BredMob;
import name.modid.DisabledTools;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(LootTable.class)
public class LootTableMixin {
	@ModifyVariable(
		method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
		at = @At("HEAD"),
		argsOnly = true,
		ordinal = 0
	)
	private Consumer<ItemStack> adjustDisabledItemsInLoot(Consumer<ItemStack> consumer, LootContext context) {
		Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
		boolean doubleDrops = entity instanceof BredMob bredMob && bredMob.overcharged$isBred();
		return stack -> {
			if (DisabledTools.isShovel(stack) || DisabledTools.isNonIronHoe(stack)
				|| DisabledTools.isBundle(stack) || DisabledTools.isFishingRod(stack)
				|| DisabledTools.isFishingEnchantmentBook(stack)) {
				return;
			}
			if (stack.is(Items.RABBIT_HIDE)) {
				acceptLoot(consumer, stack.transmuteCopy(Items.LEATHER, stack.getCount()), doubleDrops);
				return;
			}
			acceptLoot(consumer, stack, doubleDrops);
		};
	}

	private static void acceptLoot(Consumer<ItemStack> consumer, ItemStack stack, boolean doubleDrops) {
		if (!doubleDrops) {
			consumer.accept(stack);
			return;
		}

		int remaining = stack.getCount() * 2;
		while (remaining > 0) {
			ItemStack doubledStack = stack.copy();
			doubledStack.setCount(Math.min(remaining, doubledStack.getMaxStackSize()));
			consumer.accept(doubledStack);
			remaining -= doubledStack.getCount();
		}
	}

	@Inject(method = "fill", at = @At("RETURN"))
	private void removeIronArmorFromOverworldContainers(
		Container container,
		LootParams lootParams,
		long seed,
		CallbackInfo callbackInfo
	) {
		boolean isOverworld = lootParams.getLevel().dimension().equals(Level.OVERWORLD);
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack stack = container.getItem(slot);
			if (DisabledTools.isShovel(stack) || DisabledTools.isNonIronHoe(stack)
				|| DisabledTools.isBundle(stack) || DisabledTools.isFishingRod(stack)
				|| DisabledTools.isFishingEnchantmentBook(stack)) {
				container.setItem(slot, ItemStack.EMPTY);
				continue;
			}
			if (stack.is(Items.RABBIT_HIDE)) {
				container.setItem(slot, stack.transmuteCopy(Items.LEATHER, stack.getCount()));
				continue;
			}
			if (!isOverworld) {
				continue;
			}
			if (CopperContent.isCopperItem(stack)
				|| stack.is(Items.IRON_HELMET)
				|| stack.is(Items.IRON_CHESTPLATE)
				|| stack.is(Items.IRON_LEGGINGS)
				|| stack.is(Items.IRON_BOOTS)
				|| stack.is(Items.LEATHER_HELMET)
				|| stack.is(Items.LEATHER_CHESTPLATE)
				|| stack.is(Items.LEATHER_LEGGINGS)
				|| stack.is(Items.LEATHER_BOOTS)
				|| stack.is(Items.OBSIDIAN)
				|| stack.is(Items.CRYING_OBSIDIAN)
				|| stack.is(Items.GRINDSTONE)) {
				container.setItem(slot, ItemStack.EMPTY);
				continue;
			}
			if (stack.is(Items.LAPIS_LAZULI) || stack.is(Items.REDSTONE)) {
				if (lootParams.getLevel().random.nextBoolean()) {
					container.setItem(slot, ItemStack.EMPTY);
				} else {
					stack.setCount(Math.max(1, (stack.getCount() + 1) / 2));
				}
			}
		}
		container.setChanged();
	}
}
