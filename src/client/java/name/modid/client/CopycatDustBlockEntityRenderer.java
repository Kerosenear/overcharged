package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import name.modid.CopycatDustBlockEntity;
import name.modid.Overcharged;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

public class CopycatDustBlockEntityRenderer implements BlockEntityRenderer<CopycatDustBlockEntity> {
	private final BlockRenderDispatcher blockRenderer;

	public CopycatDustBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
		blockRenderer = context.getBlockRenderDispatcher();
	}

	@Override
	public void render(CopycatDustBlockEntity copycat, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
		BlockState displayedState = copycat.hasCopiedState()
			? copycat.getCopiedState()
			: Overcharged.COPYCAT_DUST_BLOCK.defaultBlockState();
		blockRenderer.renderBatched(
			displayedState,
			copycat.getBlockPos(),
			copycat.getLevel(),
			poseStack,
			bufferSource.getBuffer(ItemBlockRenderTypes.getChunkRenderType(displayedState)),
			false,
			RandomSource.create()
		);
	}
}
