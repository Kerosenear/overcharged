package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import java.util.Comparator;

public final class NetherPistonBlockEntity extends BlockEntity {
	private final NetherPistonCycle cycle = new NetherPistonCycle();
	public NetherPistonBlockEntity(BlockPos pos, BlockState state) { super(Overcharged.NETHER_PISTON_BLOCK_ENTITY,pos,state); }
	public long firedAt() { return cycle.firedAt(); }
	public static AABB launchArea(BlockPos p) {
		// Three by three horizontally, targeting entities at floor height, not
		// another storey above or mobs walking underneath the launcher.
		return new AABB(p.getX()-1,p.getY()+.95,p.getZ()-1,p.getX()+2,p.getY()+3,p.getZ()+2);
	}
	public static boolean standingOn(BlockPos p, Entity e) {
		return e.isAlive() && !e.isSpectator() && e.onGround() && !e.isPassenger()
			&& Math.abs(e.getBoundingBox().minY-(p.getY()+1))<.08
			&& e.getBoundingBox().maxX>p.getX()+.01 && e.getBoundingBox().minX<p.getX()+.99
			&& e.getBoundingBox().maxZ>p.getZ()+.01 && e.getBoundingBox().minZ<p.getZ()+.99;
	}
	public static void tick(Level level, BlockPos pos, BlockState state, NetherPistonBlockEntity piston) {
		long now = level.getGameTime();
		if (piston.cycle.repairClock(now)) piston.sync();
		LivingEntity standing = null;
		if (piston.cycle.ready(now)) {
			var occupants = level.getEntitiesOfClass(LivingEntity.class,new AABB(pos).inflate(0,.12,0).move(0,1,0),e -> standingOn(pos,e));
			standing = occupants.stream().filter(e -> e.getUUID().equals(piston.cycle.occupant())).findFirst()
				.orElseGet(() -> occupants.stream().min(Comparator.comparingInt(Entity::getId)).orElse(null));
		}
		if (piston.cycle.tick(now,standing == null ? null : standing.getUUID())) {
			for (Entity entity : level.getEntities((Entity)null,launchArea(pos),e -> e.isAlive() && !e.isSpectator())) {
				entity.stopRiding();
				((NetherPistonFlight.Access)entity).overcharged$pistonFlight().launch(entity);
				// Players predict their own motion: send the impulse explicitly,
				// while the tracker updates other entities through hurtMarked.
				if (entity instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(entity));
			}
			level.playSound(null,pos,SoundEvents.PISTON_EXTEND,SoundSource.BLOCKS,1f,.7f);
			piston.sync();
		}
		if (piston.cycle.chargeCue()) level.playSound(null,pos,SoundEvents.NOTE_BLOCK_PLING.value(),SoundSource.BLOCKS,
			.45f,.65f+piston.cycle.heldTicks()/(float)NetherPistonCycle.STAND_TICKS);
		boolean ready = piston.cycle.ready(now);
		if (state.getValue(NetherPistonBlock.READY) != ready) {
			level.setBlock(pos,state.setValue(NetherPistonBlock.READY,ready),3);
			if (ready) level.playSound(null,pos,SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.BLOCKS,.5f,1.4f);
			piston.sync();
		}
		if (piston.firedAt()>=0 && now == piston.firedAt()+5) level.playSound(null,pos,SoundEvents.PISTON_CONTRACT,SoundSource.BLOCKS,.7f,.8f);
	}
	private void sync() {
		setChanged(); if (level != null) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
	}
	@Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag,registries); tag.putLong("FiredAt",cycle.firedAt());
	}
	@Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag,registries); cycle.restore(tag.contains("FiredAt") ? tag.getLong("FiredAt") : -1);
	}
	@Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
	@Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
}
