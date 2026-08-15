package name.modid;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** Adds a small, independent feather roll to selected vanilla chest loot tables. */
public final class FeatherLoot {
	private FeatherLoot() {
	}

	public static void initialize() {
		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			if (!source.isBuiltin() || !shouldAddFeathers(key.location())) {
				return;
			}

			tableBuilder.pool(LootPool.lootPool()
				.when(LootItemRandomChanceCondition.randomChance(0.6F))
				.add(LootItem.lootTableItem(Items.FEATHER)
					.apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0F, 3.0F))))
				.build());
		});
	}

	private static boolean shouldAddFeathers(ResourceLocation id) {
		String path = id.getPath();
		return path.startsWith("chests/village/")
			|| path.equals("chests/simple_dungeon")
			|| path.equals("chests/abandoned_mineshaft")
			|| path.equals("chests/pillager_outpost");
	}
}
