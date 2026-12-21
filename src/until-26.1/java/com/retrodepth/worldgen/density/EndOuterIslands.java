package com.retrodepth.worldgen.density;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * Backport of 26.4's {@code minecraft:end_outer_islands}: {@code minecraft:end_islands} without the main island.
 *
 * <p>It wraps a vanilla end islands function so that the world seed reaches it the same way.
 */
public record EndOuterIslands(DensityFunctions.EndIslandDensityFunction islands) implements DensityFunction.SimpleFunction {
	public static final KeyDispatchDataCodec<EndOuterIslands> CODEC = KeyDispatchDataCodec.of(
			MapCodec.unit(() -> new EndOuterIslands(new DensityFunctions.EndIslandDensityFunction(0L)))
	);

	@Override
	public double compute(FunctionContext context) {
		return (getHeightValue(this.islands.islandNoise, context.blockX() / 8, context.blockZ() / 8) - 8.0) / 128.0;
	}

	/** Vanilla's height value, starting from nothing instead of from the main island. */
	private static float getHeightValue(SimplexNoise islandNoise, int sectionX, int sectionZ) {
		int chunkX = sectionX / 2;
		int chunkZ = sectionZ / 2;
		int subSectionX = sectionX % 2;
		int subSectionZ = sectionZ % 2;
		float doffs = -100.0F;

		for (int xo = -12; xo <= 12; xo++) {
			for (int zo = -12; zo <= 12; zo++) {
				long totalChunkX = chunkX + xo;
				long totalChunkZ = chunkZ + zo;
				if (totalChunkX * totalChunkX + totalChunkZ * totalChunkZ > 4096L && islandNoise.getValue(totalChunkX, totalChunkZ) < -0.9F) {
					float islandSize = (Mth.abs((float) totalChunkX) * 3439.0F + Mth.abs((float) totalChunkZ) * 147.0F) % 13.0F + 9.0F;
					float xd = subSectionX - xo * 2;
					float zd = subSectionZ - zo * 2;
					float newDoffs = 100.0F - Mth.sqrt(xd * xd + zd * zd) * islandSize;
					newDoffs = Mth.clamp(newDoffs, -100.0F, 80.0F);
					doffs = Math.max(doffs, newDoffs);
				}
			}
		}

		return doffs;
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		// Vanilla's visitor replaces the end islands function with one made from the world seed.
		DensityFunction mapped = this.islands.mapAll(visitor);
		DensityFunctions.EndIslandDensityFunction islands =
				mapped instanceof DensityFunctions.EndIslandDensityFunction seeded ? seeded : this.islands;
		return visitor.apply(new EndOuterIslands(islands));
	}

	@Override
	public double minValue() {
		return -0.84375;
	}

	@Override
	public double maxValue() {
		return 0.5625;
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		return CODEC;
	}
}
