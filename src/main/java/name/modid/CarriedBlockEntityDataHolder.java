package name.modid;

import net.minecraft.nbt.CompoundTag;

public interface CarriedBlockEntityDataHolder {
	CompoundTag overcharged$getCarriedBlockEntityData();

	void overcharged$setCarriedBlockEntityData(CompoundTag data);
}
