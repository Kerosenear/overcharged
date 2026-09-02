package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Facades have the lowest placement priority: never overwrite existing objects.
 * The same rule applies to the receiving sector's overflow proxy. */
public final class NetherMegaFacadeProtection extends StructureProcessor {
	public static final MapCodec<NetherMegaFacadeProtection> CODEC=RecordCodecBuilder.mapCodec(i -> i.group(
		Codec.INT.fieldOf("padding").forGetter(p -> p.padding), Codec.INT.fieldOf("floor_y").forGetter(p -> p.floorY),
		Codec.INT.fieldOf("neighbors").forGetter(p -> p.mask), Codec.BOOL.fieldOf("proxy").forGetter(p -> p.proxy)
	).apply(i,NetherMegaFacadeProtection::new));
	private final int padding,floorY,mask; private final boolean proxy;
	NetherMegaFacadeProtection(int padding,int floorY,int mask,boolean proxy) { this.padding=padding;this.floorY=floorY;this.mask=mask;this.proxy=proxy; }
	static boolean replaceable(BlockState state) { return state.isAir() || state.is(Blocks.LAVA); }
	boolean relief(BlockPos p) {
		if(proxy) return true;
		int x=p.getX()-padding,z=p.getZ()-padding;
		return p.getY()>=floorY-47+NetherMegaSolids.PATTERN_RAISE
			&& ((mask&1)==0 && z<=0 || (mask&2)==0 && x>=47 || (mask&4)==0 && z>=47 || (mask&8)==0 && x<=0);
	}
	@Override public StructureBlockInfo processBlock(LevelReader level,BlockPos origin,BlockPos pivot,StructureBlockInfo original,StructureBlockInfo current,StructurePlaceSettings settings) {
		return relief(original.pos()) && !replaceable(level.getBlockState(current.pos())) ? null : current;
	}
	@Override protected StructureProcessorType<?> getType() { return Overcharged.NETHER_MEGA_FACADE_PROCESSOR_TYPE; }
}
