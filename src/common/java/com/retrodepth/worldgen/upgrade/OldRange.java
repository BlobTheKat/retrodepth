package com.retrodepth.worldgen.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.retrodepth.compat.Compat;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jspecify.annotations.Nullable;

/**
 * The part of a chunk that existed before the height of the world changed. It is protected from world generation while
 * the chunk is being extended below and above it.
 *
 * <p>It is stored by mixin on the {@code BelowZeroRetrogen} of the chunk, which is called {@code RetroGen} since 26.4.
 * Vanilla uses that to generate Y -64 to -1 below chunks from before 1.18, and still does so if there is no old range.
 *
 * @param minY the lowest old Y, or {@link Integer#MIN_VALUE} if the chunk is not extended downwards
 * @param maxY the highest old Y, or {@link Integer#MAX_VALUE} if the chunk is not extended upwards
 * @param aboveRoofY the Y from which everything is old again because it was above the roof, or {@link Integer#MAX_VALUE}
 *                   if the dimension has no roof
 * @param noiseBiomes whether the biomes of the old range still have to be made from its noise biomes, like vanilla does for
 *                    chunks from before 26.4
 */
public record OldRange(int minY, int maxY, int aboveRoofY, boolean noiseBiomes) {
	public static final String MIN_FIELD = "retrodepth:old_min_y";
	public static final String MAX_FIELD = "retrodepth:old_max_y";
	public static final String ABOVE_ROOF_FIELD = "retrodepth:above_roof_y";
	public static final String NOISE_BIOMES_FIELD = "retrodepth:noise_biomes";

	/** Implemented by vanilla's {@code BelowZeroRetrogen} or {@code RetroGen}. */
	public interface Holder {
		@Nullable OldRange retrodepth$getOldRange();

		void retrodepth$setOldRange(@Nullable OldRange range);
	}

	/** The old range of a chunk that is currently being extended by this mod, or null for any other chunk. */
	public static @Nullable OldRange of(ChunkAccess chunk) {
		Object retrogen = Compat.getRetrogen(chunk);
		return retrogen == null ? null : ofRetrogen(retrogen);
	}

	private static @Nullable OldRange ofRetrogen(Object retrogen) {
		return ((Holder) retrogen).retrodepth$getOldRange();
	}

	/** Whether the position belongs to the already existing part of a chunk that is currently being extended. */
	public static boolean isProtected(ChunkAccess chunk, BlockPos pos) {
		OldRange range = of(chunk);
		return range != null && range.contains(pos.getY());
	}

	public boolean contains(int y) {
		return y >= this.minY && y <= this.maxY || y >= this.aboveRoofY;
	}

	/** Whether any Y between the two given ones is old. */
	public boolean intersects(int fromY, int toY) {
		return toY >= this.minY && fromY <= this.maxY || toY >= this.aboveRoofY;
	}

	public boolean extendsDown() {
		return this.minY != Integer.MIN_VALUE;
	}

	public boolean extendsUp() {
		return this.maxY != Integer.MAX_VALUE;
	}

	/** Adds the old range to the fields already read and written by the given codec. */
	public static <T> Codec<T> extendCodec(Codec<T> codec) {
		return RecordCodecBuilder.create(instance -> instance.group(
				Compat.toMapCodec(codec).forGetter(retrogen -> retrogen),
				Codec.INT.optionalFieldOf(MIN_FIELD)
						.forGetter(retrogen -> Optional.ofNullable(ofRetrogen(retrogen)).filter(OldRange::extendsDown).map(OldRange::minY)),
				Codec.INT.optionalFieldOf(MAX_FIELD)
						.forGetter(retrogen -> Optional.ofNullable(ofRetrogen(retrogen)).filter(OldRange::extendsUp).map(OldRange::maxY)),
				Codec.INT.optionalFieldOf(ABOVE_ROOF_FIELD)
						.forGetter(retrogen -> Optional.ofNullable(ofRetrogen(retrogen)).map(OldRange::aboveRoofY).filter(y -> y != Integer.MAX_VALUE)),
				Codec.BOOL.optionalFieldOf(NOISE_BIOMES_FIELD)
						.forGetter(retrogen -> Optional.ofNullable(ofRetrogen(retrogen)).map(OldRange::noiseBiomes).filter(noiseBiomes -> noiseBiomes))
		).apply(instance, (retrogen, minY, maxY, aboveRoofY, noiseBiomes) -> {
			if (minY.isPresent() || maxY.isPresent()) {
				((Holder) retrogen).retrodepth$setOldRange(new OldRange(
						minY.orElse(Integer.MIN_VALUE), maxY.orElse(Integer.MAX_VALUE), aboveRoofY.orElse(Integer.MAX_VALUE), noiseBiomes.orElse(false)
				));
			}

			return retrogen;
		}));
	}
}
