package name.modid;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.BlockItem;

public class MarkingLapisItem extends BlockItem {
	public MarkingLapisItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public String getDescriptionId() {
		return "item.overcharged.marking_lapis";
	}
}
