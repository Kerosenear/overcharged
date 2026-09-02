package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import java.util.function.Function;

/** Independent 17-square annexes. Route actual walkable connections before
 * composing architecture; never apply the ordinary room's 19-square shell. */
final class NetherMegaRoomTowers {
	static final int ORIGIN_Y=2, TOP_WALK_Y=48;
	record Port(Direction side,int start,int center) {}
	record Plan(Rotation rotation,Map<BlockPos,StructureBlockInfo> source,Set<BlockPos> cut,List<Port> ports,int cost) {}
	private record Node(BlockPos pos,int cost) {}
	private record Pending(NetherMegaRooms.Slot slot,Plan plan) {}
	static BlockPos local(BlockPos p,NetherMegaRooms.Slot slot,Rotation facing) {
		return StructureTemplate.transform(p.offset(-8,0,-8),Mirror.NONE,facing,BlockPos.ZERO).offset(slot.x()+8,ORIGIN_Y,slot.z()+8);
	}
	static BlockPos face(NetherMegaRooms.Slot slot,Direction side,int lane,int outward) {
		return switch(side) {
			case NORTH -> new BlockPos(lane,0,slot.z()-outward);
			case SOUTH -> new BlockPos(lane,0,slot.z()+16+outward);
			case WEST -> new BlockPos(slot.x()-outward,0,lane);
			case EAST -> new BlockPos(slot.x()+16+outward,0,lane);
			default -> throw new IllegalArgumentException();
		};
	}
	private static BlockState state(Map<BlockPos,StructureBlockInfo> blocks,BlockPos p) {
		var b=blocks.get(p); return b==null ? Blocks.AIR.defaultBlockState() : b.state();
	}
	private static List<BlockPos> square(BlockPos p) {
		List<BlockPos> result=new ArrayList<>(9);
		for(int x=Math.max(0,p.getX()-1);x<=Math.min(16,p.getX()+1);x++)
			for(int z=Math.max(0,p.getZ()-1);z<=Math.min(16,p.getZ()+1);z++) result.add(new BlockPos(x,0,z));
		return result;
	}
	private static int cost(Map<BlockPos,StructureBlockInfo> blocks,BlockPos p,BlockPos piston) {
		int cost=1;
		for(BlockPos q:square(p)) {
			if(q.equals(piston.atY(0))) return 1000000; // Keep the pedestal too.
			for(int y=0;y<3;y++) {
				var b=blocks.get(q.atY(y)); if(b==null || b.state().isAir()) continue;
				if(protectedDetail(blocks,b)) return 1000000;
				cost+=4;
			}
		}
		return cost;
	}
	/** Distinguish actual climbing steps (including slabs/double slabs) from
	 * the removable soffit over the old entry, exactly as in the user's reference. */
	static boolean protectedDetail(Map<BlockPos,StructureBlockInfo> source,StructureBlockInfo b) {
		if(b.nbt()!=null) return true;
		boolean shaped=b.state().getBlock() instanceof StairBlock || b.state().getBlock() instanceof SlabBlock;
		boolean top=b.state().hasProperty(StairBlock.HALF) && b.state().getValue(StairBlock.HALF)==net.minecraft.world.level.block.state.properties.Half.TOP
			|| b.state().hasProperty(SlabBlock.TYPE) && b.state().getValue(SlabBlock.TYPE)==net.minecraft.world.level.block.state.properties.SlabType.TOP;
		boolean soffit=b.pos().getY()==2 && top && state(source,b.pos().atY(0)).isAir() && state(source,b.pos().atY(1)).isAir();
		return shaped && !soffit;
	}
	private static boolean safeCut(Map<BlockPos,StructureBlockInfo> source,Collection<BlockPos> cut,BlockPos piston) {
		for(BlockPos p:cut) {
			if(p.equals(piston.atY(0))) return false;
			for(int y=0;y<3;y++) { var b=source.get(p.atY(y)); if(b!=null && protectedDetail(source,b)) return false; }
		}
		return true;
	}
	/** Four-wide shifted entrance, two-deep broad vestibule, then the existing
	 * hall. Reproduces the reference's L-shaped recess instead of a bored tunnel. */
	private static Set<BlockPos> vestibule(Map<BlockPos,StructureBlockInfo> source,NetherMegaRooms.Slot slot,Port port,BlockPos piston) {
		int offset=port.side.getAxis()==Direction.Axis.Z ? slot.x() : slot.z();
		List<Integer> run=new ArrayList<>();
		for(int lane=0;lane<=17;lane++) {
			BlockPos p=lane<17 ? boundary(port.side,lane) : null;
			if(p!=null && state(source,p).isAir() && state(source,p.above()).isAir()) run.add(lane);
			else {
				if(run.size()>=2 && run.size()<=6 && lane<17 && lane-run.size()>0) {
					Set<BlockPos> cut=new LinkedHashSet<>(); int first=port.start+1-offset,last=port.start+4-offset;
					for(int l=first;l<=last;l++) cut.add(boundary(port.side,l));
					for(int l=Math.min(first,run.get(0));l<=Math.max(last,run.get(run.size()-1));l++) for(int depth=1;depth<=2;depth++) cut.add(boundary(port.side,l).relative(port.side.getOpposite(),depth));
					for(int l:run) for(int depth=3;depth<=4;depth++) cut.add(boundary(port.side,l).relative(port.side.getOpposite(),depth));
					if(safeCut(source,cut,piston)) return cut;
				}
				run.clear();
			}
		}
		return null;
	}
	/** Find the least destructive three-high route from each adjacent
	 * six-wide module walk into the chamber, considering all four rotations. */
	static Plan plan(StructureTemplate tower,NetherMegaRooms.Slot slot,Map<BlockPos,StructureBlockInfo> original,Rotation moduleRotation) {
		if(tower.getSize().getX()!=17 || tower.getSize().getZ()!=17 || tower.getSize().getY()!=48)
			throw new IllegalArgumentException("Room tower must be 17x48x17");
		Map<Direction,List<Port>> available=new LinkedHashMap<>();
		for(Direction side:NetherMegaPlanner.SIDES) {
			int min=side.getAxis()==Direction.Axis.Z ? slot.x() : slot.z(); List<Port> ports=new ArrayList<>();
			for(int start=min;start<=min+11;start++) {
				boolean walk=true;
				for(int lane=start;lane<start+6;lane++) for(int out=2;out<=3;out++)
					if(state(original,NetherMegaStructure.rotateCellOrigin(face(slot,side,lane,out),moduleRotation)).isAir()) walk=false;
				if(walk) for(int center=start+2;center<=start+3;center++) ports.add(new Port(side,start,center));
			}
			if(!ports.isEmpty()) {
				// Keep the six-wide facade bay aligned with the authored module:
				// an arbitrary shift would bisect closed windows or alley planters.
				int preferred=side==slot.entrance() ? slot.start() : min+6;
				int nearest=ports.stream().mapToInt(p -> Math.abs(p.start-preferred)).min().orElseThrow();
				available.put(side,ports.stream().filter(p -> Math.abs(p.start-preferred)==nearest).toList());
			}
		}
		if(available.isEmpty()) throw new IllegalStateException("Tower has no adjacent module floor: "+slot);
		Plan best=null;
		for(Rotation rotation:Rotation.values()) {
			Map<BlockPos,StructureBlockInfo> source=new LinkedHashMap<>(); BlockPos piston=null;
			for(var b:NetherMegaSupports.blocks(tower,true)) {
				BlockPos p=StructureTemplate.transform(b.pos().offset(-8,0,-8),Mirror.NONE,rotation,BlockPos.ZERO).offset(8,0,8);
				source.put(p,new StructureBlockInfo(p,b.state().rotate(rotation),NetherPistonCycle.freshTemplateTag(b.nbt())));
				if(b.nbt()!=null && b.nbt().getString("id").equals("overcharged:nether_piston")) piston=p;
			}
			if(piston==null) throw new IllegalArgumentException("Tower has no piston chamber");
			Map<BlockPos,Integer> distances=new HashMap<>(); Map<BlockPos,BlockPos> next=new HashMap<>();
			PriorityQueue<Node> queue=new PriorityQueue<>(Comparator.comparingInt(Node::cost).thenComparingLong(n -> n.pos.asLong()));
			for(int x=1;x<16;x++) for(int z=1;z<16;z++) {
				BlockPos p=new BlockPos(x,0,z);
				if(p.distManhattan(piston.atY(0))>4 || !state(source,p).isAir() || !state(source,p.above()).isAir()) continue;
				int c=cost(source,p,piston); if(c>=1000000) continue;
				distances.put(p,c); queue.add(new Node(p,c));
			}
			while(!queue.isEmpty()) {
				Node node=queue.remove(); if(distances.get(node.pos)!=node.cost) continue;
				for(Direction side:NetherMegaPlanner.SIDES) {
					BlockPos p=node.pos.relative(side); if(p.getX()<1 || p.getX()>15 || p.getZ()<1 || p.getZ()>15) continue;
					int c=node.cost+cost(source,p,piston);
					if(c<distances.getOrDefault(p,1000000)) { distances.put(p,c); next.put(p,node.pos); queue.add(new Node(p,c)); }
				}
			}
			Set<BlockPos> cut=new LinkedHashSet<>(); List<Port> ports=new ArrayList<>();
			int total=rotation.rotate(Direction.SOUTH)==slot.entrance() ? 0 : 5000;
			for(var choices:available.values()) {
				Port first=choices.get(0); Set<BlockPos> recess=vestibule(source,slot,first,piston);
				if(recess!=null) { ports.add(first);cut.addAll(recess);total+=recess.size();continue; }
				Port chosen=null; int score=1000000; BlockPos node=null;
				for(Port port:choices) {
					BlockPos p=face(slot,port.side,port.center,-1).offset(-slot.x(),0,-slot.z());
					int candidate=distances.getOrDefault(p,1000000);
					if(candidate<score) { score=candidate; chosen=port; node=p; }
				}
				if(chosen==null) { total=1000000; break; }
				ports.add(chosen); total+=score;
				while(node!=null) { cut.addAll(square(node)); node=next.get(node); }
				for(int lane=chosen.start+1;lane<=chosen.start+4;lane++) for(int depth=0;depth<=2;depth++)
					cut.add(face(slot,chosen.side,lane,-depth).offset(-slot.x(),0,-slot.z()));
			}
			if(total<1000000 && safeCut(source,cut,piston) && (best==null || total<best.cost)) best=new Plan(rotation,source,Set.copyOf(cut),List.copyOf(ports),total);
		}
		if(best==null) throw new IllegalStateException("No stair-safe entrance for tower "+slot);
		return best;
	}
	static void applyAll(Map<BlockPos,StructureBlockInfo> blocks,Map<BlockPos,StructureBlockInfo> original,NetherMegaArchitecture.Spec spec,
		int selected,int variants,Function<ResourceLocation,StructureTemplate> loader) {
		if(selected==0) return;
		Rotation rotation=NetherMegaStructure.rotationForMask(spec.mask(),null); List<Pending> pending=new ArrayList<>(); Set<BlockPos> clearing=new HashSet<>();
		var slots=NetherMegaRooms.slots(spec.module());
		for(int i=0;i<slots.size();i++) if((selected & 1<<i)!=0) {
			var slot=slots.get(i); Plan plan=plan(loader.apply(NetherMegaRooms.design("tower_"+(variants >> (i*2) & 3))),slot,original,rotation);
			pending.add(new Pending(slot,plan));
			for(int x=slot.x();x<slot.x()+17;x++) for(int z=slot.z();z<slot.z()+17;z++) for(int y=2;y<50;y++)
				clearing.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(x,y,z),rotation));
			for(Port port:plan.ports) for(int lane=port.start;lane<port.start+6;lane++) for(int out=1;out<=3;out++) for(int y=2;y<=openingHeight(spec.set());y++)
				clearing.add(NetherMegaStructure.rotateCellOrigin(face(slot,port.side,lane,out).atY(y),rotation));
		}
		// Before BOTH towers, so the second room cannot mistake the first tower
		// for a connected open_1 ornament. Trees are always removed atomically.
		NetherMegaRoomJoints.clearDecorations(blocks,spec.set(),clearing);
		for(Pending p:pending) compose(blocks,p.slot,p.plan,rotation,spec,loader);
	}
	private static int openingHeight(String style) { return switch(style) { case "closed_1" -> 9; case "closed_2" -> 6; case "ribcage" -> 5; default -> 12; }; }
	private static void compose(Map<BlockPos,StructureBlockInfo> blocks,NetherMegaRooms.Slot slot,Plan plan,Rotation rotation,
		NetherMegaArchitecture.Spec spec,Function<ResourceLocation,StructureTemplate> loader) {
		for(int x=slot.x();x<slot.x()+17;x++) for(int z=slot.z();z<slot.z()+17;z++) for(int y=0;y<50;y++)
			put(blocks,NetherMegaStructure.rotateCellOrigin(new BlockPos(x,y,z),rotation),y<2 ? Blocks.NETHER_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState(),null);
		for(var b:plan.source.values()) put(blocks,NetherMegaStructure.rotateCellOrigin(b.pos().offset(slot.x(),2,slot.z()),rotation),b.state().rotate(rotation),b.nbt());
		// Seal unused short authored entrances, but not the asymmetric template's
		// long empty strips. The planned routes will reopen only connected doors.
		for(Direction side:NetherMegaPlanner.SIDES) {
			List<BlockPos> run=new ArrayList<>();
			for(int lane=0;lane<=17;lane++) {
				BlockPos q=lane<17 ? boundary(side,lane) : null;
				if(q!=null && state(plan.source,q).isAir() && state(plan.source,q.above()).isAir()) run.add(q);
				else { if(run.size()>=2 && run.size()<=6 && lane<17 && lane-run.size()>0)
					for(BlockPos p:run) if(!plan.cut.contains(p)) for(int y=2;y<=4;y++) put(blocks,NetherMegaStructure.rotateCellOrigin(p.offset(slot.x(),y,slot.z()),rotation),Blocks.NETHER_BRICKS.defaultBlockState(),null);
					run.clear(); }
			}
		}
		for(BlockPos p:plan.cut) for(int y=2;y<=4;y++) put(blocks,NetherMegaStructure.rotateCellOrigin(p.offset(slot.x(),y,slot.z()),rotation),Blocks.AIR.defaultBlockState(),null);
		for(Port port:plan.ports) {
			int roof=openingHeight(spec.set())+1;
			for(int lane=port.start;lane<port.start+6;lane++) for(int out=1;out<=3;out++) {
				BlockPos p=face(slot,port.side,lane,out);
				for(int y=0;y<2;y++) put(blocks,NetherMegaStructure.rotateCellOrigin(p.atY(y),rotation),Blocks.NETHER_BRICKS.defaultBlockState(),null);
				for(int y=2;y<roof;y++) put(blocks,NetherMegaStructure.rotateCellOrigin(p.atY(y),rotation),Blocks.AIR.defaultBlockState(),null);
				// Only outside the tower: no roof or cornice through spiral stairs.
				if(spec.set().startsWith("closed_") || spec.set().equals("ribcage")) put(blocks,NetherMegaStructure.rotateCellOrigin(p.atY(roof),rotation),Blocks.NETHER_BRICKS.defaultBlockState(),null);
			}
			if(spec.set().startsWith("closed_")) {
				// Variant 1 has only a two-wide opening. The wide variant fits our
				// four-wide entrance without sawing through either doorway jamb.
				var doorway=loader.apply(ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,"nether_megastructure/decor/doorway_"+(spec.set().equals("closed_1") ? "tall" : "small")+"_2"));
				Rotation facing=NetherMegaStructure.rotationForPorts(1,1<<Arrays.asList(NetherMegaPlanner.SIDES).indexOf(port.side));
				for(var b:NetherMegaSupports.solidBlocks(doorway)) {
					int lane=port.start+(port.side==Direction.EAST || port.side==Direction.NORTH ? b.pos().getX() : 5-b.pos().getX());
					put(blocks,NetherMegaStructure.rotateCellOrigin(face(slot,port.side,lane,1).atY(b.pos().getY()+1),rotation),b.state().rotate(facing).rotate(rotation),b.nbt());
				}
			}
			for(int lane=port.start+1;lane<=port.start+4;lane++) for(int out=1;out<=3;out++) for(int y=2;y<=4;y++)
				put(blocks,NetherMegaStructure.rotateCellOrigin(face(slot,port.side,lane,out).atY(y),rotation),Blocks.AIR.defaultBlockState(),null);
		}
	}
	private static BlockPos boundary(Direction side,int lane) { return switch(side) {
		case NORTH -> new BlockPos(lane,0,0); case SOUTH -> new BlockPos(lane,0,16);
		case EAST -> new BlockPos(16,0,lane); case WEST -> new BlockPos(0,0,lane); default -> throw new IllegalArgumentException(); }; }
	private static void put(Map<BlockPos,StructureBlockInfo> blocks,BlockPos p,BlockState state,net.minecraft.nbt.CompoundTag tag) {
		if(p.getX()<0 || p.getX()>=48 || p.getZ()<0 || p.getZ()>=48) throw new IllegalStateException("Tower joint escaped cell "+p);
		blocks.put(p,new StructureBlockInfo(p,state,tag));
	}
}
