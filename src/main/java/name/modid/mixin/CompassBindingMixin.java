package name.modid.mixin;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Item.class)
public class CompassBindingMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void overcharged$bindCompassToStandingBlock(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
		ItemStack heldStack = player.getItemInHand(hand);
		if (!heldStack.is(Items.COMPASS) || !player.isShiftKeyDown()) {
			return;
		}

		LodestoneTracker target = new LodestoneTracker(
			Optional.of(GlobalPos.of(level.dimension(), player.getOnPos())),
			false
		);
		if (!level.isClientSide) {
			if (heldStack.getCount() == 1) {
				heldStack.set(DataComponents.LODESTONE_TRACKER, target);
			} else {
				ItemStack boundCompass = heldStack.copyWithCount(1);
				boundCompass.set(DataComponents.LODESTONE_TRACKER, target);
				if (!player.hasInfiniteMaterials()) {
					heldStack.shrink(1);
				}
				if (!player.getInventory().add(boundCompass)) {
					player.drop(boundCompass, false);
				}
			}
			level.playSound(null, player.getOnPos(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
		}

		cir.setReturnValue(InteractionResultHolder.sidedSuccess(heldStack, level.isClientSide));
	}
}
