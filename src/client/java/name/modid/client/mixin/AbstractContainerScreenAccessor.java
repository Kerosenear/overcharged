package name.modid.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int overcharged$getLeftPos();

	@Accessor("topPos")
	int overcharged$getTopPos();

	@Accessor("topPos")
	void overcharged$setTopPos(int topPos);

	@Accessor("imageHeight")
	void overcharged$setImageHeight(int imageHeight);

	@Accessor("menu")
	AbstractContainerMenu overcharged$getMenu();
}
