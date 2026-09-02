package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Distance-based landmarks, not per-module random rolls. Each spacing cell
 * nominates the closest existing room to a seeded target; conflicting nominees
 * use a stable priority across cell/sector/biome/floor boundaries. */
final class NetherMegaCrystalTowers {
	static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
		"nether_megastructure/decor/nether_crystal_tower");
	record Settings(boolean enabled, int spacing, int minimumDistance) {
		static final Settings DEFAULT = new Settings(true, 500, 400);
		static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
			Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Settings::enabled),
			Codec.intRange(192, 2048).optionalFieldOf("spacing_blocks", 500).forGetter(Settings::spacing),
			Codec.intRange(96, 2048).optionalFieldOf("minimum_distance_blocks", 400).forGetter(Settings::minimumDistance)
		).apply(i, Settings::new)).validate(s -> s.minimumDistance <= s.spacing
			? DataResult.success(s) : DataResult.error(() -> "Tower minimum distance must not exceed target spacing"));
	}
	record Site(int cellX, int cellZ, int slot, BlockPos center, long priority) {}
	/** Authored roofless room designs, including alley. Existing authored trees
	 * are never cleared for a crystal. */
	static boolean eligible(NetherMegaArchitecture.Spec a) {
		return a != null && !a.zoneRuined() && !a.ruined() && Set.of("open_1", "open_2", "alley").contains(a.set());
	}
	private final long seed;
	private final Settings settings;
	private final NetherMegaRooms.Settings rooms;
	private final NetherMegaPlanner planner;
	private final Map<NetherMegaPlanner.Cell, Optional<Site>> candidates = new LinkedHashMap<>(128, .75f, true);
	NetherMegaCrystalTowers(long seed, NetherMegaConfig config, NetherMegaPlanner planner) {
		this.seed = seed; this.settings = config.decor().crystalTowers(); this.rooms = config.rooms(); this.planner = planner;
	}
	synchronized int rooms(int x, int z) {
		if (!settings.enabled) return 0;
		// A rotated room remains inside its module, but a 500-block cell edge
		// need not coincide with a 48-block module edge.
		for (int gx = Math.floorDiv(x*48, settings.spacing); gx <= Math.floorDiv(x*48+47, settings.spacing); gx++)
			for (int gz = Math.floorDiv(z*48, settings.spacing); gz <= Math.floorDiv(z*48+47, settings.spacing); gz++) {
				Site site = selected(gx,gz);
				if (site != null && site.cellX == x && site.cellZ == z) return 1 << site.slot;
			}
		return 0;
	}
	synchronized Site selected(int gx, int gz) {
		if (!settings.enabled) return null;
		Site site = candidate(gx,gz); if (site == null) return null;
		// All nominees live strictly inside their spacing cell, so only the
		// eight touching cells can violate minimumDistance <= spacing.
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
			if (dx == 0 && dz == 0) continue;
			Site other = candidate(gx+dx,gz+dz);
			if (other != null && horizontalDistance(site,other) < settings.minimumDistance
				&& compare(other,site) < 0) return null;
		}
		return site;
	}
	static double horizontalDistance(Site a, Site b) {
		return Math.hypot((double)a.center.getX()-b.center.getX(), (double)a.center.getZ()-b.center.getZ());
	}
	private static int compare(Site a, Site b) {
		int c = Long.compareUnsigned(a.priority,b.priority);
		if (c != 0) return c;
		c = Integer.compare(a.cellX,b.cellX); return c != 0 ? c : Integer.compare(a.cellZ,b.cellZ);
	}
	private Site candidate(int gx, int gz) {
		var key = new NetherMegaPlanner.Cell(gx,gz); var cached = candidates.get(key);
		if (cached != null) return cached.orElse(null);
		int size = settings.spacing, ox = gx*size, oz = gz*size;
		Random random = new Random(NetherMegaStructure.mix(seed ^ 0x4352595354414C54L,gx,gz));
		double tx = ox+size*(.4+.2*random.nextDouble()), tz = oz+size*(.4+.2*random.nextDouble());
		Site best = null; double bestDistance = Double.POSITIVE_INFINITY;
		for (int x = Math.floorDiv(ox,48); x <= Math.floorDiv(ox+size-1,48); x++)
			for (int z = Math.floorDiv(oz,48); z <= Math.floorDiv(oz+size-1,48); z++) {
				var tile = planner.tile(x,z);
				if (tile == null || tile.platform() || tile.low() != null || tile.narrow()
					|| NetherMegaRooms.slots(tile.moduleName()+"_small").isEmpty()) continue;
				var a = planner.architecture(x,z);
				// Intact landmark rooms keep their authored floor/support. Ruined
				// modules elsewhere retain their existing erosion behavior.
				if (!eligible(a)) continue;
				int selected = NetherMegaRooms.select(a,rooms); if (selected == 0) continue;
				var slots = NetherMegaRooms.slots(a.module()); var rotation = NetherMegaStructure.rotationForMask(tile.mask(),null);
				for (int i = 0; i < slots.size(); i++) if ((selected & 1 << i) != 0) {
					if (NetherMegaRooms.towerVariant(a,i,rooms,tile.floorY())!=0) continue; // Tower-room roofs are never crystal sites.
					var slot = slots.get(i);
					// The authored crystal is (5,5,6) in the centered 11x36x12 tower.
					BlockPos center = NetherMegaStructure.rotateCellOrigin(new BlockPos(slot.x()+8,7,slot.z()+8),rotation)
						.offset(x*48,tile.floorY(),z*48);
					if (center.getX() < ox || center.getX() >= ox+size || center.getZ() < oz || center.getZ() >= oz+size) continue;
					double distance = Math.hypot(center.getX()-tx,center.getZ()-tz);
					if (distance < bestDistance) {
						bestDistance = distance;
						best = new Site(x,z,i,center,NetherMegaStructure.mix(seed ^ 0x544F574552505249L,gx,gz));
					}
				}
			}
		if (candidates.size() >= 512) candidates.remove(candidates.keySet().iterator().next());
		candidates.put(key, Optional.ofNullable(best)); return best;
	}

	/** Add only the authored tower's solid blocks. Never carve a roof, tree,
	 * wall, cornice or any other part of the architecture. */
	static void apply(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaAssembly.Spec assembly, StructureTemplate tower) {
		if (assembly.towerRooms() == 0 || !eligible(assembly.architecture())) return;
		if (tower.getSize().getX() != 11 || tower.getSize().getZ() != 12 || tower.getSize().getY() != 36)
			throw new IllegalArgumentException("Expected authored 11x36x12 nether crystal tower");
		var a = assembly.architecture(); var slots = NetherMegaRooms.slots(a.module());
		Rotation rotation = NetherMegaStructure.rotationForMask(a.mask(),null);
		for (int i = 0; i < slots.size(); i++) if ((assembly.towerRooms() & 1 << i) != 0) {
			var slot = slots.get(i);
			// The tower's flat bottom sits ON the existing room floor (local y=1).
			// Authored approach stairs are on its north face. Point that face at
			// the room entry, rotating about the crystal rather than the NBT corner.
			Rotation facing = entranceRotation(slot);
			Map<BlockPos, StructureBlockInfo> addition = new LinkedHashMap<>();
			for (var b : NetherMegaSupports.solidBlocks(tower)) {
				BlockPos relative = StructureTemplate.transform(b.pos().offset(-5,2,-6),Mirror.NONE,facing,BlockPos.ZERO);
				BlockPos p = NetherMegaStructure.rotateCellOrigin(relative.offset(slot.x()+8,0,slot.z()+8),rotation);
				addition.put(p,new StructureBlockInfo(p,b.state().rotate(facing).rotate(rotation),b.nbt()));
			}
			// Defensive guard if an authored open room changes in a future pack.
			if (addition.keySet().stream().anyMatch(p -> blocks.containsKey(p) && !blocks.get(p).state().isAir())) continue;
			blocks.putAll(addition);
		}
	}
	static Rotation entranceRotation(NetherMegaRooms.Slot slot) {
		return switch (slot.entrance()) {
			case NORTH -> Rotation.NONE;
			case EAST -> Rotation.CLOCKWISE_90;
			case SOUTH -> Rotation.CLOCKWISE_180;
			case WEST -> Rotation.COUNTERCLOCKWISE_90;
			default -> throw new IllegalArgumentException("Room entry must be horizontal");
		};
	}
}
