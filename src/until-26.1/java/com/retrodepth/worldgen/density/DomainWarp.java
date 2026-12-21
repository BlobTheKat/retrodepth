package com.retrodepth.worldgen.density;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * Backport of 26.4's {@code minecraft:domain_warp}: samples the input at the position moved by the offsets.
 * Offsets are rounded towards zero to whole blocks, as in 26.4.
 *
 * <p>Interpolation and caches inside the input are sampled directly instead, because they only know their own
 * position.
 */
public record DomainWarp(DensityFunction input, DensityFunction offsetX, DensityFunction offsetY, DensityFunction offsetZ)
		implements DensityFunction {
	public static final KeyDispatchDataCodec<DomainWarp> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
			instance -> instance.group(
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(DomainWarp::input),
					DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("offset_x", DensityFunctions.zero()).forGetter(DomainWarp::offsetX),
					DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("offset_y", DensityFunctions.zero()).forGetter(DomainWarp::offsetY),
					DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("offset_z", DensityFunctions.zero()).forGetter(DomainWarp::offsetZ)
			).apply(instance, DomainWarp::new)
	));

	@Override
	public double compute(FunctionContext context) {
		return this.input.compute(new SinglePointContext(
				context.blockX() + (int) this.offsetX.compute(context),
				context.blockY() + (int) this.offsetY.compute(context),
				context.blockZ() + (int) this.offsetZ.compute(context)
		));
	}

	@Override
	public void fillArray(double[] values, ContextProvider contextProvider) {
		contextProvider.fillAllDirectly(values, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		Visitor unwrapping = new Visitor() {
			@Override
			public DensityFunction apply(DensityFunction function) {
				DensityFunction result = visitor.apply(function);
				return result instanceof DensityFunctions.MarkerOrMarked marker ? marker.wrapped() : result;
			}

			@Override
			public NoiseHolder visitNoise(NoiseHolder noise) {
				return visitor.visitNoise(noise);
			}
		};
		return visitor.apply(new DomainWarp(
				this.input.mapAll(unwrapping), this.offsetX.mapAll(visitor), this.offsetY.mapAll(visitor), this.offsetZ.mapAll(visitor)
		));
	}

	@Override
	public double minValue() {
		return this.input.minValue();
	}

	@Override
	public double maxValue() {
		return this.input.maxValue();
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		return CODEC;
	}
}
