package name.modid.mixin;

import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Function;

@Mixin(targets = "net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList$Preset$1")
public class NetherBiomePresetMixin {
	@Redirect(
		method = "apply",
		at = @At(
			value = "INVOKE",
			target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"
		)
	)
	private Object replaceBasaltDeltas(
		Function<Object, Object> biomeFactory,
		Object biomeKey
	) {
		return biomeFactory.apply(
			biomeKey.equals(Biomes.BASALT_DELTAS)
				|| biomeKey.equals(Biomes.WARPED_FOREST)
				|| biomeKey.equals(Biomes.CRIMSON_FOREST)
				? Biomes.NETHER_WASTES
				: biomeKey
		);
	}
}
