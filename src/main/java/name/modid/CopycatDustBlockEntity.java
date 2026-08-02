package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CopycatDustBlockEntity extends BlockEntity {
	private static final String COPIED_STATE_TAG = "CopiedState";
	private BlockState copiedState = Blocks.AIR.defaultBlockState();

	public CopycatDustBlockEntity(BlockPos position, BlockState state) {
		super(Overcharged.COPYCAT_DUST_BLOCK_ENTITY, position, state);
	}

	public BlockState getCopiedState() {
		return copiedState;
	}

	public boolean hasCopiedState() {
		return !copiedState.isAir();
	}

	public void setCopiedState(BlockState state) {
		copiedState = state;
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (hasCopiedState()) {
			tag.put(COPIED_STATE_TAG, NbtUtils.writeBlockState(copiedState));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		copiedState = tag.contains(COPIED_STATE_TAG)
			? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound(COPIED_STATE_TAG))
			: Blocks.AIR.defaultBlockState();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
