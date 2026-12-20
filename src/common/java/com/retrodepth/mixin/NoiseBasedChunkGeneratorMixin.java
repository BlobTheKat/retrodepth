package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.LavaLevelSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replaces the hardcoded lava fill level with the one from the noise settings, if they define it.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public class NoiseBasedChunkGeneratorMixin {
	@ModifyReturnValue(method = "createFluidPicker", at = @At("RETURN"))
	private static Aquifer.FluidPicker retrodepth$modifyLavaLevel(Aquifer.FluidPicker original, NoiseGeneratorSettings settings) {
		return LavaLevelSettings.of(settings).retrodepth$getLavaLevel().<Aquifer.FluidPicker>map(lavaLevel -> {
			Aquifer.FluidStatus lava = new Aquifer.FluidStatus(lavaLevel, Blocks.LAVA.defaultBlockState());
			Aquifer.FluidStatus sea = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
			int threshold = Math.min(lavaLevel, settings.seaLevel());
			return (x, y, z) -> y < threshold ? lava : sea;
		}).orElse(original);
	}
}
