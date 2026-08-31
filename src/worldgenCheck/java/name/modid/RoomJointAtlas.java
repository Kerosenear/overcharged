package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

/** Geometry-derived review sheets, not schematic illustrations. */
final class RoomJointAtlas {
	static void render() throws Exception {
		for (String set : List.of("open_1", "open_2", "closed_1", "closed_2", "ribcage", "alley")) {
			BufferedImage img = new BufferedImage(1440, 1080, BufferedImage.TYPE_INT_RGB); Graphics2D g = img.createGraphics();
			g.setColor(new Color(21,26,32)); g.fillRect(0,0,1440,1080); g.setFont(new Font("SansSerif", Font.PLAIN, 12)); int index = 0;
			for (int mask : new int[]{1, 9, 11, 15}) {
				String module = NetherMegaStructure.templateForMask(mask, false).getPath().replace("nether_megastructure/layout/", "");
				var a = new NetherMegaArchitecture.Spec(set,set,module,mask,0,0,"default",2);
				var rotation = NetherMegaStructure.rotationForMask(mask,null); var slots = NetherMegaRooms.slots(module);
				for (int s = 0; s < slots.size(); s++) {
					int ox = index % 4 * 360 + 8, oy = index / 4 * 360 + 24; index++;
					var blocks = ArchitectureChecks.blocks(NetherMegaAssembly.template(AssemblyChecks::template,new NetherMegaAssembly.Spec(a,1 << s,List.of())));
					g.setColor(Color.WHITE); g.drawString(set + " / " + module.replace("_small", "") + " / slot " + s,ox,oy-8);
					// Cutaway at eye level: floors, planters, walls and window openings.
					for (int z = 0; z < 48; z++) for (int x = 0; x < 48; x++) {
						BlockState state = null; int level = -1;
						for (int y = 0; y <= 4; y++) { var b = blocks.get(new BlockPos(x,y,z)); if (b != null && !b.isAir()) { state = b; level = y; } }
						g.setColor(color(state,level)); g.fillRect(ox+x*4,oy+z*4,4,4);
					}
					var slot = slots.get(s); BlockPos door = NetherMegaStructure.rotateCellOrigin(slot.door(0,0,0),rotation);
					g.setColor(Color.YELLOW); g.drawRect(ox+door.getX()*4-2,oy+door.getZ()*4-2,7,7);
					g.setColor(Color.WHITE); g.drawString("Portal elevation / depth 0",ox,oy+212);
					for (int lane = -4; lane <= 9; lane++) for (int y = 0; y <= 12; y++) {
						var state = blocks.get(NetherMegaStructure.rotateCellOrigin(slot.door(lane,y,0),rotation));
						g.setColor(color(state,y)); g.fillRect(ox+(lane+4)*9,oy+220+(12-y)*9,8,8);
					}
					g.setColor(Color.WHITE); g.drawString("Roof plan Y6+",ox+204,oy+10);
					for (int z = 0; z < 48; z++) for (int x = 0; x < 48; x++) {
						BlockState state = null;
						for (int y = 6; y <= 12; y++) { var b = blocks.get(new BlockPos(x,y,z)); if (b != null && !b.isAir()) state = b; }
						g.setColor(color(state,6)); g.fillRect(ox+204+x*3,oy+18+z*3,3,3);
					}
					g.setColor(Color.WHITE); g.drawString("Axial section / lane 2",ox+144,oy+212);
					for (int depth = -6; depth <= 12; depth++) for (int y = 0; y <= 12; y++) {
						var state = blocks.get(NetherMegaStructure.rotateCellOrigin(slot.door(2,y,depth),rotation));
						g.setColor(color(state,y)); g.fillRect(ox+146+(depth+6)*10,oy+220+(12-y)*9,9,8);
					}
				}
			}
			g.dispose(); ImageIO.write(img,"png",Path.of("room-joints-"+set+".png").toFile());
		}
		System.out.println("Exported six room-joint geometry review sheets (72 unique joints).");
	}
	private static Color color(BlockState b,int y) {
		if (b == null || b.isAir()) return new Color(35,43,52);
		if (b.is(Blocks.NETHER_WART_BLOCK)) return new Color(227,65,86);
		if (b.is(Blocks.NETHERRACK) || b.is(Blocks.CRIMSON_HYPHAE) || b.is(Blocks.CRIMSON_TRAPDOOR)) return new Color(125,45,70);
		if (b.is(Blocks.STRIPPED_CRIMSON_STEM)) return new Color(185,91,155);
		if (b.is(Blocks.NETHER_BRICK_STAIRS)) return new Color(240,173,66);
		if (b.is(Blocks.NETHER_BRICK_SLAB)) return new Color(184,140,83);
		return y < 2 ? new Color(99,81,85) : new Color(190,162,165);
	}
}
