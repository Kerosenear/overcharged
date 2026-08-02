package name.modid.mixin;

import name.modid.DungeonMonumentGenerator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MonsterRoomFeature.class)
public class MonsterRoomFeatureMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void placeSurfaceMonument(
		FeaturePlaceContext<NoneFeatureConfiguration> context,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (callbackInfo.getReturnValue()) {
			DungeonMonumentGenerator.placeAboveDungeon(context);
		}
	}
}
