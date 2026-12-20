package com.retrodepth.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.retrodepth.worldgen.upgrade.NewTerrain;
import com.retrodepth.worldgen.upgrade.OldBedrock;
import com.retrodepth.worldgen.upgrade.OldRange;
import com.retrodepth.worldgen.upgrade.SurfaceRulesGround;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends the terrain of old chunks below and above their old range.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public class TerrainMixin {
	@Shadow
	@Final
	private Holder<NoiseGeneratorSettings> settings;

	@Shadow
	private NoiseChunk createNoiseChunk(ChunkAccess chunk, StructureManager structureManager, Blender blender, RandomState randomState) {
		throw new AssertionError();
	}

	@Inject(method = "doFill", at = @At("HEAD"), cancellable = true)
	private void retrodepth$fillOutsideOldRange(
			Blender blender, StructureManager structureManager, RandomState randomState, ChunkAccess chunk, int minCellY, int cellCountY,
			CallbackInfoReturnable<ChunkAccess> cir
	) {
		OldRange oldRange = OldRange.of(chunk);
		if (oldRange != null) {
			NoiseChunk noiseChunk = chunk.getOrCreateNoiseChunk(c -> this.createNoiseChunk(c, structureManager, blender, randomState));
			NewTerrain.fill(chunk, oldRange, noiseChunk, this.settings.value().defaultBlock(), minCellY, cellCountY);
			cir.setReturnValue(chunk);
		}
	}

	@Inject(
		method = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V",
		at = @At("TAIL")
	)
	private void retrodepth$replaceOldBedrock(
			ChunkAccess chunk, WorldGenerationContext generationContext, RandomState randomState, StructureManager structureManager,
			BiomeManager biomeManager, Registry<Biome> biomes, Blender blender, CallbackInfo ci, @Local NoiseChunk noiseChunk
	) {
		OldRange oldRange = OldRange.of(chunk);
		if (oldRange != null) {
			NoiseGeneratorSettings settings = this.settings.value();
			OldBedrock.replace(chunk, oldRange, () -> new SurfaceRulesGround(
					new SurfaceRules.Context(
							randomState.surfaceSystem(), randomState, chunk, noiseChunk, biomeManager::getBiome, biomes, generationContext
					),
					settings.surfaceRule(),
					settings.defaultBlock()
			));
		}
	}
}
