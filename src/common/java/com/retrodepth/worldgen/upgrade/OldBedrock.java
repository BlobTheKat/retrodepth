package com.retrodepth.worldgen.upgrade;

import java.util.function.Supplier;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Replaces the bedrock at the old ends of a chunk with what the generator would place there underground.
 */
public final class OldBedrock {
	/** Vanilla generates bedrock in the outermost 5 layers. */
	static final int LAYERS = 5;
	/** Makes surface rules treat a block as deep inside of the ground. */
	public static final int BURIED = 1 << 16;

	private OldBedrock() {
	}

	/**
	 * Most dimensions have no bedrock at the top, so it only counts as generated if it covers most of the highest layer.
	 * Otherwise, it was probably placed by a player.
	 */
	static boolean isRoof(int bedrockInHighestLayer) {
		return bedrockInHighestLayer > 128;
	}

	/** @param ground only used if there is bedrock to replace */
	public static void replace(ChunkAccess chunk, OldRange oldRange, Supplier<Ground> ground) {
		boolean floor = oldRange.extendsDown() && getSection(chunk, oldRange.minY()).maybeHas(state -> state.is(Blocks.BEDROCK));
		boolean roof = oldRange.extendsUp() && isRoof(countBedrock(chunk, oldRange.maxY()));
		if (!floor && !roof) {
			return;
		}

		Ground blocks = ground.get();
		if (floor) {
			replace(chunk, oldRange.minY(), blocks);
		}

		if (roof) {
			replace(chunk, oldRange.maxY() - LAYERS + 1, blocks);
		}
	}

	private static void replace(ChunkAccess chunk, int minY, Ground ground) {
		LevelChunkSection section = getSection(chunk, minY);
		ChunkPos chunkPos = chunk.getPos();
		for (int localX = 0; localX < 16; localX++) {
			for (int localZ = 0; localZ < 16; localZ++) {
				int x = chunkPos.getBlockX(localX);
				int z = chunkPos.getBlockZ(localZ);
				ground.startColumn(x, z);

				for (int y = minY; y < minY + LAYERS; y++) {
					int localY = SectionPos.sectionRelative(y);
					if (section.getBlockState(localX, localY, localZ).is(Blocks.BEDROCK)) {
						// Written to the section directly because the chunk refuses changes to the old range.
						section.setBlockState(localX, localY, localZ, ground.getBlock(x, y, z));
					}
				}
			}
		}
	}
	private static int countBedrock(ChunkAccess chunk, int y) {
		LevelChunkSection section = getSection(chunk, y);
		if (!section.maybeHas(state -> state.is(Blocks.BEDROCK))) {
			return 0;
		}

		int count = 0;
		for (int i = 0; i < 256; i++) {
			if (section.getBlockState(i & 15, SectionPos.sectionRelative(y), i >> 4).is(Blocks.BEDROCK)) {
				count++;
			}
		}

		return count;
	}

	private static LevelChunkSection getSection(ChunkAccess chunk, int y) {
		return chunk.getSection(chunk.getSectionIndex(y));
	}

	/** What the generator places deep inside of the ground. */
	public interface Ground {
		void startColumn(int x, int z);

		BlockState getBlock(int x, int y, int z);
	}
}
