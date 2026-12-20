package com.retrodepth.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.retrodepth.compat.Compat;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;

/**
 * The optional height range field of nether fortresses, implemented on {@link NetherFortressStructure} by mixin. The
 * whole fortress is placed at a random height within it, or at its lower end if it does not fit. Vanilla always uses
 * 48 to 70.
 *
 * <p>It can be written as {@value #FIELD} or {@value #SHORT_FIELD}. If both are present, {@value #FIELD} wins.
 */
public interface FortressHeightSettings {
	String FIELD = "retrodepth:height_range";
	String SHORT_FIELD = "height_range";

	Optional<HeightRange> retrodepth$getHeightRange();

	void retrodepth$setHeightRange(Optional<HeightRange> heightRange);

	static FortressHeightSettings of(NetherFortressStructure structure) {
		return (FortressHeightSettings) (Object) structure;
	}

	/** Adds the field next to the ones already read and written by the given codec. */
	static MapCodec<NetherFortressStructure> extendCodec(MapCodec<NetherFortressStructure> codec) {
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

	record HeightRange(int minY, int maxY) {
		static final Codec<HeightRange> CODEC = RecordCodecBuilder.<HeightRange>create(instance -> instance.group(
				Codec.INT.fieldOf("min_inclusive").forGetter(HeightRange::minY),
				Codec.INT.fieldOf("max_inclusive").forGetter(HeightRange::maxY)
		).apply(instance, HeightRange::new)).flatXmap(HeightRange::validate, HeightRange::validate);

		private static DataResult<HeightRange> validate(HeightRange range) {
			return range.minY <= range.maxY
					? DataResult.success(range)
					: DataResult.error(() -> "min_inclusive is above max_inclusive: " + range.minY + " > " + range.maxY);
		}
	}
}
