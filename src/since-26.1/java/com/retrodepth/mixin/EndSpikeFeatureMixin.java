package com.retrodepth.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.retrodepth.worldgen.EndSpikes;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Makes the end spikes start at a depth that depends on their height, instead of at the bottom of the world.
 */
@Mixin(EndSpikeFeature.class)
public class EndSpikeFeatureMixin {
	@ModifyArg(
		method = "placeSpike",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;<init>(III)V", ordinal = 0),
		index = 1
	)
	private int retrodepth$spikeBottom(int minY, @Local(argsOnly = true) EndSpikeFeature.EndSpike spike) {
		return EndSpikes.bottom(spike.getHeight(), minY);
	}
}
