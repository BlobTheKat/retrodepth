package com.retrodepth.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Backport of 26.4's {@code minecraft:distance_to_point}: the distance from the block to a point.
 */
public record DistanceToPoint(Vec3i point, Metric metric) implements DensityFunction.SimpleFunction {
	public static final KeyDispatchDataCodec<DistanceToPoint> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
			instance -> instance.group(
					Vec3i.CODEC.fieldOf("point").forGetter(DistanceToPoint::point),
					Metric.CODEC.fieldOf("metric").forGetter(DistanceToPoint::metric)
			).apply(instance, DistanceToPoint::new)
	));

	@Override
	public double compute(FunctionContext context) {
		return this.metric.compute(
				this.point.getX() - context.blockX(), this.point.getY() - context.blockY(), this.point.getZ() - context.blockZ()
		);
	}

	@Override
	public double minValue() {
		return 0.0;
	}

	@Override
	public double maxValue() {
		return Double.POSITIVE_INFINITY;
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		return CODEC;
	}

	public enum Metric implements StringRepresentable {
		EUCLIDEAN("euclidean"),
		EUCLIDEAN_SQUARED("euclidean_squared"),
		MANHATTAN("manhattan"),
		CHEBYSHEV("chebyshev");

		public static final Codec<Metric> CODEC = StringRepresentable.fromEnum(Metric::values);

		private final String name;

		Metric(String name) {
			this.name = name;
		}

		double compute(double dx, double dy, double dz) {
			return switch (this) {
				case EUCLIDEAN -> Math.sqrt(dx * dx + dy * dy + dz * dz);
				case EUCLIDEAN_SQUARED -> dx * dx + dy * dy + dz * dz;
				case MANHATTAN -> Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
				case CHEBYSHEV -> Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.abs(dz));
			};
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}
}
