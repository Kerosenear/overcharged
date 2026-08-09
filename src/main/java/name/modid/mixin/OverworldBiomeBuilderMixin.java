package name.modid.mixin;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

@Mixin(OverworldBiomeBuilder.class)
public class OverworldBiomeBuilderMixin {
	@Unique
	private static final long HUMIDITY_EXPANSION = Climate.quantizeCoord(0.08F);
	@Unique
	private static final long CONTINENTALNESS_EXPANSION = Climate.quantizeCoord(0.06F);
	@Unique
	private static final long EROSION_EXPANSION = Climate.quantizeCoord(0.06F);
	@Unique
	private static final long WEIRDNESS_EXPANSION = Climate.quantizeCoord(0.08F);

	@ModifyVariable(method = "addBiomes", at = @At("HEAD"), argsOnly = true)
	private Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> configureOverworldBiomes(
		Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> original
	) {
		return entry -> {
			ResourceKey<Biome> biome = entry.getSecond();
			if (biome.equals(Biomes.CHERRY_GROVE)) {
				return;
			}
			if (biome.equals(Biomes.SWAMP) || biome.equals(Biomes.MANGROVE_SWAMP)) {
				original.accept(Pair.of(expandSwampRegion(entry.getFirst()), biome));
			}
			original.accept(entry);
		};
	}

	@Unique
	private static Climate.ParameterPoint expandSwampRegion(Climate.ParameterPoint point) {
		return new Climate.ParameterPoint(
			point.temperature(),
			expand(point.humidity(), HUMIDITY_EXPANSION),
			expand(point.continentalness(), CONTINENTALNESS_EXPANSION),
			expand(point.erosion(), EROSION_EXPANSION),
			point.depth(),
			expand(point.weirdness(), WEIRDNESS_EXPANSION),
			point.offset()
		);
	}

	@Unique
	private static Climate.Parameter expand(Climate.Parameter parameter, long amount) {
		long climateMinimum = Climate.quantizeCoord(-2.0F);
		long climateMaximum = Climate.quantizeCoord(2.0F);
		return new Climate.Parameter(
			Math.max(climateMinimum, parameter.min() - amount),
			Math.min(climateMaximum, parameter.max() + amount)
		);
	}
}
