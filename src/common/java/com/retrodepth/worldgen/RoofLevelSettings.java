package com.retrodepth.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.retrodepth.compat.Compat;
import java.util.Optional;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/**
 * The optional roof level field of noise settings, implemented on {@link NoiseGeneratorSettings} by mixin. This is the
 * first Y above the bedrock roof of dimensions like the nether, which is 128 in vanilla. Everything from there upwards is
 * not part of the terrain, and moves along when the level changes.
 *
 * <p>It can be written as {@value #FIELD} or {@value #SHORT_FIELD}. If both are present, {@value #FIELD} wins.
 */
public interface RoofLevelSettings {
	String FIELD = "retrodepth:roof_level";
	String SHORT_FIELD = "roof_level";

	Optional<Integer> retrodepth$getRoofLevel();

	void retrodepth$setRoofLevel(Optional<Integer> roofLevel);

	static RoofLevelSettings of(NoiseGeneratorSettings settings) {
		return (RoofLevelSettings) (Object) settings;
	}

	/** Adds the field next to the ones already read and written by the given codec. */
	static Codec<NoiseGeneratorSettings> extendCodec(Codec<NoiseGeneratorSettings> codec) {
		Codec<Integer> levelCodec = Codec.intRange(DimensionType.MIN_Y, DimensionType.MAX_Y + 1)
				.flatXmap(RoofLevelSettings::validate, RoofLevelSettings::validate);
		return RecordCodecBuilder.create(instance -> instance.group(
				Compat.toMapCodec(codec).forGetter(settings -> settings),
				Compat.optionalField(levelCodec, FIELD).forGetter(settings -> of(settings).retrodepth$getRoofLevel()),
				// Only read, never written: the level is always saved as the namespaced field.
				Compat.optionalField(levelCodec, SHORT_FIELD).forGetter(settings -> Optional.empty())
		).apply(instance, (settings, roofLevel, shortRoofLevel) -> {
			of(settings).retrodepth$setRoofLevel(roofLevel.or(() -> shortRoofLevel));
			return settings;
		}));
	}

	private static DataResult<Integer> validate(int level) {
		return level % 16 == 0
				? DataResult.success(level)
				: DataResult.error(() -> "roof_level has to be a multiple of 16: " + level);
	}
}
