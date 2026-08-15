package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

public class PotionTrapBlockEntity extends BlockEntity {
	private static final String POTION_TAG = "Potion";
	private static final String OWNER_TAG = "Owner";
	private static final String READY_AT_TAG = "ReadyAt";
	private static final long ARMING_DELAY_TICKS = 60L;
	private PotionContents potionContents = PotionContents.EMPTY;
	private boolean armed;
	private UUID owner;
	private long readyAt;

	public PotionTrapBlockEntity(BlockPos position, BlockState state) {
		super(Overcharged.POTION_TRAP_BLOCK_ENTITY, position, state);
	}

	public boolean isArmed() {
		return armed;
	}

	public int getPotionColor() {
		return potionContents.getColor();
	}

	public PotionContents getPotionContents() {
		return potionContents;
	}

	public void arm(PotionContents contents) {
		potionContents = contents;
		armed = true;
		readyAt = level == null ? 0L : level.getGameTime() + ARMING_DELAY_TICKS;
		sync();
	}

	public void setOwner(UUID owner) {
		this.owner = owner;
		sync();
	}

	public boolean canActivate(Entity entity) {
		return owner == null || !owner.equals(entity.getUUID());
	}

	public static void serverTick(Level level, BlockPos position, BlockState state, PotionTrapBlockEntity trap) {
		if (!trap.armed || level.getGameTime() < trap.readyAt || !(level instanceof ServerLevel serverLevel)) {
			return;
		}

		AABB activationArea = new AABB(
			position.getX() - 1.0D,
			position.getY(),
			position.getZ() - 1.0D,
			position.getX() + 2.0D,
			position.getY() + 2.0D,
			position.getZ() + 2.0D
		);
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, activationArea, trap::canActivate)) {
			trap.activate(serverLevel, position);
			break;
		}
	}

	public void activate(ServerLevel level, BlockPos position) {
		if (!armed) {
			return;
		}

		AreaEffectCloud cloud = new AreaEffectCloud(level, position.getX() + 0.5D, position.getY() + 0.25D, position.getZ() + 0.5D);
		cloud.setRadius(3.0F);
		cloud.setRadiusOnUse(-0.5F);
		cloud.setWaitTime(10);
		cloud.setPotionContents(potionContents);
		((PoisonSourceHolder) cloud).overcharged$setPoisonSourceKey("overcharged:potion_trap");
		level.playSound(null, position, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.8F, 1.0F);
		level.playSound(null, position, SoundEvents.SPLASH_POTION_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
		level.addFreshEntity(cloud);
		potionContents = PotionContents.EMPTY;
		armed = false;
		readyAt = 0L;
		sync();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (owner != null) {
			tag.putUUID(OWNER_TAG, owner);
		}
		if (readyAt > 0L) {
			tag.putLong(READY_AT_TAG, readyAt);
		}
		if (armed) {
			ItemStack potionStack = new ItemStack(net.minecraft.world.item.Items.POTION);
			potionStack.set(DataComponents.POTION_CONTENTS, potionContents);
			tag.put(POTION_TAG, potionStack.save(registries));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		armed = false;
		potionContents = PotionContents.EMPTY;
		owner = tag.hasUUID(OWNER_TAG) ? tag.getUUID(OWNER_TAG) : null;
		readyAt = tag.contains(READY_AT_TAG) ? tag.getLong(READY_AT_TAG) : 0L;
		if (tag.contains(POTION_TAG)) {
			ItemStack.parse(registries, tag.getCompound(POTION_TAG)).ifPresent(stack -> {
				PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
				if (contents != null) {
					potionContents = contents;
					armed = true;
				}
			});
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	private void sync() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}
}
