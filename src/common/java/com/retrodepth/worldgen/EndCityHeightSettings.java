package com.retrodepth.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.retrodepth.compat.Compat;
import com.retrodepth.worldgen.FortressHeightSettings.HeightRange;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;

/**
 * The optional height range field of end cities, implemented on {@link EndCityStructure} by mixin.
 *
 * <p>Vanilla puts a city on the highest ground of its chunk, and only if that is at Y 60 or above, so cities can never
 * stand on ground that has more land above it. With the field, only ground within the range counts: a city stands on
 * the highest ground at or below {@code max_inclusive}, and only if that is at {@code min_inclusive} or above.
 *
 * <p>It can be written as {@value #FIELD} or {@value #SHORT_FIELD}. If both are present, {@value #FIELD} wins.
 */
public interface EndCityHeightSettings {
	String FIELD = "retrodepth:height_range";
	String SHORT_FIELD = "height_range";

	Optional<HeightRange> retrodepth$getHeightRange();

	void retrodepth$setHeightRange(Optional<HeightRange> heightRange);

	static EndCityHeightSettings of(EndCityStructure structure) {
		return (EndCityHeightSettings) (Object) structure;
	}

	/** Adds the field next to the ones already read and written by the given codec. */
	static MapCodec<EndCityStructure> extendCodec(MapCodec<EndCityStructure> codec) {
		return RecordCodecBuilder.mapCodec(instance -> instance.group(
				codec.forGetter(structure -> structure),
				Compat.optionalField(HeightRange.CODEC, FIELD).forGetter(structure -> of(structure).retrodepth$getHeightRange()),
				// Only read, never written: the range is always saved as the namespaced field.
				Compat.optionalField(HeightRange.CODEC, SHORT_FIELD).forGetter(structure -> Optional.empty())
		).apply(instance, (structure, heightRange, shortHeightRange) -> {
			of(structure).retrodepth$setHeightRange(heightRange.or(() -> shortHeightRange));
			return structure;
		}));
	}

	/**
	 * Where a city with the given range would start, replacing vanilla's choice {@code original}. Like vanilla, this is
	 * the lowest of the ground heights at the corners of a 5 by 5 box that is turned with the city.
	 */
	static BlockPos startInRange(BlockPos original, Rotation rotation, Structure.GenerationContext context, HeightRange range) {
		int offsetX = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
		int offsetZ = rotation == Rotation.CLOCKWISE_180 || rotation == Rotation.COUNTERCLOCKWISE_90 ? -5 : 5;
		int x = original.getX();
		int z = original.getZ();
		int y = Math.min(
				Math.min(groundInRange(context, x, z, range), groundInRange(context, x, z + offsetZ, range)),
				Math.min(groundInRange(context, x + offsetX, z, range), groundInRange(context, x + offsetX, z + offsetZ, range))
		);
		return new BlockPos(x, y, z);
	}

	/** The highest Y within the range with a block that vanilla would count as ground, or one below the range. */
	private static int groundInRange(Structure.GenerationContext context, int x, int z, HeightRange range) {
		// The type of the column moved to another package in 26.4.
		var column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
		Predicate<BlockState> isGround = Heightmap.Types.WORLD_SURFACE_WG.isOpaque();
		for (int y = range.maxY(); y >= range.minY(); y--) {
			// Since 26.4 the column holds null for solid blocks whose final state is not known yet.
			BlockState block = column.getBlock(y);
			if (block == null || isGround.test(block)) {
				return y;
			}
		}
		return range.minY() - 1;
	}
}
