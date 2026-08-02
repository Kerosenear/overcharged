package name.modid.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IronGolemFlowerLayer.class)
public class IronGolemFlowerLayerMixin {
	@Unique
	private IronGolem overcharged$renderedGolem;

	@Inject(
		method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/IronGolem;FFFFFF)V",
		at = @At("HEAD")
	)
	private void captureRenderedGolem(
		PoseStack poseStack,
		MultiBufferSource buffers,
		int packedLight,
		IronGolem golem,
		float limbSwing,
		float limbSwingAmount,
		float partialTick,
		float ageInTicks,
		float netHeadYaw,
		float headPitch,
		CallbackInfo callbackInfo
	) {
		overcharged$renderedGolem = golem;
	}

	@ModifyArg(
		method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/IronGolem;FFFFFF)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderSingleBlock(Lnet/minecraft/world/level/block/state/BlockState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"
		),
		index = 0
	)
	private BlockState renderHeldFlower(BlockState original) {
		ItemStack heldItem = overcharged$renderedGolem == null
			? ItemStack.EMPTY
			: overcharged$renderedGolem.getMainHandItem();
		if (heldItem.getItem() instanceof BlockItem blockItem
			&& blockItem.getBlock().defaultBlockState().is(BlockTags.FLOWERS)) {
			return blockItem.getBlock().defaultBlockState();
		}
		return original;
	}
}
