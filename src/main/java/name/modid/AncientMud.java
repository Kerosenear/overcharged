package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.Map;
import java.util.Set;

/** Double ground acceleration with normal-floor friction, not ice momentum. */
public final class AncientMud {
	public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("overcharged","ancient_mud");
	public static final float SPEED=2f, FRICTION=.6f;
	public static float acceleration(float vanilla,boolean touching) { return touching ? vanilla*SPEED : vanilla; }
	public static boolean touching(LivingEntity entity) {
		return entity.onGround() && !entity.isInWater() && !entity.isInLava() && !entity.isFallFlying()
			&& !(entity instanceof Player p && p.getAbilities().flying)
			&& BuiltInRegistries.BLOCK.getKey(entity.level().getBlockState(entity.getBlockPosBelowThatAffectsMyMovement()).getBlock()).equals(ID);
	}
	static void floor(Map<BlockPos,StructureBlockInfo> blocks,Set<BlockPos> layout,String biome) {
		if(!biome.equals("pipes")) return;
		// Pure geometry checks use vanilla's corresponding full-cube material;
		// Fabric registers the real block before any in-game structure generation.
		BlockState mud=BuiltInRegistries.BLOCK.getOptional(ID).orElse(Blocks.PACKED_MUD).defaultBlockState();
		for(BlockPos p:layout) { var b=blocks.get(p);
			if(b!=null && (b.state().is(Blocks.NETHER_BRICKS) || b.state().is(Blocks.CRACKED_NETHER_BRICKS)))
				blocks.put(p,new StructureBlockInfo(p,mud,b.nbt()));
		}
	}
}
