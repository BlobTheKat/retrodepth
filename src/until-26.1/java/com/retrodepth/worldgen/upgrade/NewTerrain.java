package com.retrodepth.worldgen.upgrade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseChunk;

/**
 * Generates the base terrain below and above the old range of a chunk.
 */
public final class NewTerrain {
	private NewTerrain() {
	}

	/**
	 * Does the same as {@code NoiseBasedChunkGenerator.doFill}, but skips the old range. Vanilla can only fill a single
	 * range that starts at the bottom of the chunk.
	 *
	 * @param minCellY the Y of the lowest noise cell, in cells
	 * @param cellCountY the number of noise cells from there to the top
	 */
	public static void fill(ChunkAccess chunk, OldRange oldRange, NoiseChunk noiseChunk, BlockState defaultBlock, int minCellY, int cellCountY) {
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		ChunkPos chunkPos = chunk.getPos();
		Aquifer aquifer = noiseChunk.aquifer();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int cellWidth = noiseChunk.cellWidth();
		int cellHeight = noiseChunk.cellHeight();
		int cellCountXZ = 16 / cellWidth;

		noiseChunk.initializeForFirstCellX();
		for (int cellX = 0; cellX < cellCountXZ; cellX++) {
			noiseChunk.advanceCellX(cellX);

			for (int cellZ = 0; cellZ < cellCountXZ; cellZ++) {
				for (int cellY = cellCountY - 1; cellY >= 0; cellY--) {
					int cellMinY = (minCellY + cellY) * cellHeight;
					if (oldRange.contains(cellMinY) && oldRange.contains(cellMinY + cellHeight - 1)) {
						continue;
					}

					noiseChunk.selectCellYZ(cellY, cellZ);
					for (int inCellY = cellHeight - 1; inCellY >= 0; inCellY--) {
						int y = cellMinY + inCellY;
						if (oldRange.contains(y)) {
							continue;
						}

						noiseChunk.updateForY(y, (double) inCellY / cellHeight);
						for (int inCellX = 0; inCellX < cellWidth; inCellX++) {
							int localX = cellX * cellWidth + inCellX;
							int x = chunkPos.getBlockX(localX);
							noiseChunk.updateForX(x, (double) inCellX / cellWidth);

							for (int inCellZ = 0; inCellZ < cellWidth; inCellZ++) {
								int localZ = cellZ * cellWidth + inCellZ;
								int z = chunkPos.getBlockZ(localZ);
								noiseChunk.updateForZ(z, (double) inCellZ / cellWidth);

								BlockState state = noiseChunk.getInterpolatedState();
								if (state == null) {
									state = defaultBlock;
								}

								if (state.isAir()) {
									continue;
								}

								chunk.getSection(chunk.getSectionIndex(y)).setBlockState(localX, SectionPos.sectionRelative(y), localZ, state, false);
								oceanFloor.update(localX, y, localZ, state);
								worldSurface.update(localX, y, localZ, state);
								if (aquifer.shouldScheduleFluidUpdate() && !state.getFluidState().isEmpty()) {
									chunk.markPosForPostprocessing(pos.set(x, y, z));
								}
							}
						}
					}
				}
			}

			noiseChunk.swapSlices();
		}

		noiseChunk.stopInterpolation();
	}
}
