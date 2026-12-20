package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps the biomes in the old range of chunks that are being extended.
 */
@Mixin(ChunkAccess.class)
public class ChunkAccessMixin {
	@WrapOperation(
		method = "fillBiomesFromNoise",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;Lnet/minecraft/world/level/biome/Climate$Sampler;III)V"
		)
	)
	private void retrodepth$keepOldBiomes(
			LevelChunkSection section, BiomeResolver resolver, Climate.Sampler sampler, int quartX, int quartY, int quartZ, Operation<Void> original
	) {
		OldRange range = OldRange.of((ChunkAccess) (Object) this);
		if (range == null || !range.contains(QuartPos.toBlock(quartY))) {
			original.call(section, resolver, sampler, quartX, quartY, quartZ);
		}
	}
}
