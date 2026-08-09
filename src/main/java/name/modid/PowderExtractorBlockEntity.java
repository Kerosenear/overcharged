package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PowderExtractorBlockEntity extends BlockEntity implements MenuProvider {
	private static final int INPUT_SLOT = 0;
	private static final int OUTPUT_SLOT = 1;
	private static final int REQUIRED_POTIONS = 3;
	private static final int PROCESSING_TICKS = 140;
	private static final int EXTRACTION_RADIUS = 15;
	private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
	private int fluidUnits;
	private int processingTicks;
	private final ContainerData data = new SimpleContainerData(2) {
		@Override
		public int get(int index) {
			return index == 0 ? fluidUnits : processingTicks;
		}

		@Override
		public void set(int index, int value) {
			if (index == 0) {
				fluidUnits = value;
			} else {
				processingTicks = value;
			}
		}
	};

	public PowderExtractorBlockEntity(BlockPos position, BlockState state) {
		super(Overcharged.POWDER_EXTRACTOR_BLOCK_ENTITY, position, state);
	}

	public static void serverTick(Level level, BlockPos position, BlockState state, PowderExtractorBlockEntity extractor) {
		extractor.tickServer();
	}

	private void tickServer() {
		if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
			return;
		}
		if (processingTicks > 0) {
			processingTicks--;
			if (processingTicks % 10 == 0) {
				serverLevel.playSound(null, worldPosition, Overcharged.EXTRACTION, SoundSource.BLOCKS, 0.9F, 1.0F);
			}
			if (processingTicks == 0) {
				extractNearbyBedrock(serverLevel);
			}
			setChanged();
			return;
		}

		ItemStack input = items.get(INPUT_SLOT);
		if (isHarmfulPotion(input) && fluidUnits < REQUIRED_POTIONS) {
			items.set(INPUT_SLOT, new ItemStack(Items.GLASS_BOTTLE));
			fluidUnits++;
			setChanged();
		}
		if (fluidUnits >= REQUIRED_POTIONS && isPlacedOnInfusedBedrock()) {
			fluidUnits = 0;
			processingTicks = PROCESSING_TICKS;
			serverLevel.playSound(null, worldPosition, Overcharged.EXTRACTION, SoundSource.BLOCKS, 0.9F, 1.0F);
			setChanged();
		}
	}

	private boolean isPlacedOnInfusedBedrock() {
		return level != null && level.getBlockState(worldPosition.below()).is(Overcharged.INFUSED_BEDROCK);
	}

	private void extractNearbyBedrock(Level level) {
		int extracted = 0;
		for (BlockPos position : BlockPos.betweenClosed(
			worldPosition.offset(-EXTRACTION_RADIUS, -EXTRACTION_RADIUS, -EXTRACTION_RADIUS),
			worldPosition.offset(EXTRACTION_RADIUS, EXTRACTION_RADIUS, EXTRACTION_RADIUS)
		)) {
			if (position.distSqr(worldPosition) > EXTRACTION_RADIUS * EXTRACTION_RADIUS
				|| !level.getBlockState(position).is(Overcharged.INFUSED_BEDROCK)
				|| supportsVolcanoPortal(level, position)) {
				continue;
			}
			level.setBlockAndUpdate(position, Blocks.BEDROCK.defaultBlockState());
			extracted++;
		}
		addExtractedPowder(level, extracted);
	}

	private static boolean supportsVolcanoPortal(Level level, BlockPos position) {
		for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
			if (level.getBlockState(position.relative(direction)).is(Overcharged.VOLCANO_NETHER_PORTAL)) {
				return true;
			}
		}
		return false;
	}

	private void addExtractedPowder(Level level, int amount) {
		if (amount <= 0) {
			return;
		}
		ItemStack output = items.get(OUTPUT_SLOT);
		if (output.isEmpty()) {
			int placed = Math.min(amount, Overcharged.INFUSED_POWDER.getDefaultMaxStackSize());
			items.set(OUTPUT_SLOT, new ItemStack(Overcharged.INFUSED_POWDER, placed));
			amount -= placed;
		} else if (output.is(Overcharged.INFUSED_POWDER)) {
			int placed = Math.min(amount, output.getMaxStackSize() - output.getCount());
			output.grow(placed);
			amount -= placed;
		}
		if (amount > 0) {
			Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), new ItemStack(Overcharged.INFUSED_POWDER, amount));
		}
		setChanged();
	}

	public boolean canAcceptPotion(ItemStack stack) {
		return isHarmfulPotion(stack) && fluidUnits < REQUIRED_POTIONS && processingTicks == 0;
	}

	private static boolean isHarmfulPotion(ItemStack stack) {
		if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) {
			return false;
		}
		PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
		return contents != null && (
			contents.is(Potions.POISON) || contents.is(Potions.LONG_POISON) || contents.is(Potions.STRONG_POISON)
				|| contents.is(Potions.WEAKNESS) || contents.is(Potions.LONG_WEAKNESS)
				|| contents.is(Potions.SLOWNESS) || contents.is(Potions.LONG_SLOWNESS) || contents.is(Potions.STRONG_SLOWNESS)
				|| contents.is(Potions.HARMING) || contents.is(Potions.STRONG_HARMING)
		);
	}

	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		setChanged();
	}

	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = ContainerHelper.removeItem(items, slot, amount);
		if (!result.isEmpty()) {
			setChanged();
		}
		return result;
	}

	public boolean stillValid(Player player) {
		return level != null && level.getBlockEntity(worldPosition) == this && player.distanceToSqr(
			worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D
		) <= 64.0D;
	}

	public ContainerData data() {
		return data;
	}

	public void dropContents() {
		if (level != null && !level.isClientSide) {
			Containers.dropContents(level, worldPosition, items);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
		tag.putInt("FluidUnits", fluidUnits);
		tag.putInt("ProcessingTicks", processingTicks);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		ContainerHelper.loadAllItems(tag, items, registries);
		fluidUnits = tag.getInt("FluidUnits");
		processingTicks = tag.getInt("ProcessingTicks");
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.overcharged.extractor");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new PowderExtractorMenu(containerId, inventory, this, data);
	}
}
