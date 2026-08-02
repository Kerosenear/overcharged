package name.modid.mixin;

import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(HarvestFarmland.class)
public class HarvestFarmlandMixin {
	@Redirect(
		method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/Villager;J)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/tags/TagKey;)Z"
		)
	)
	private boolean preventFarmerPlanting(ItemStack stack, TagKey<Item> tag) {
		return false;
	}
}
