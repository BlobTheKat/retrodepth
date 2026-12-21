package com.retrodepth.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Backport of 26.4's {@code minecraft:slice}: samples the input with one coordinate fixed.
 */
public record Slice(Direction.Axis axis, int coordinate, DensityFunction input) implements DensityFunction {
	public static final KeyDispatchDataCodec<Slice> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
			instance -> instance.group(
					Direction.Axis.CODEC.fieldOf("axis").forGetter(Slice::axis),
					Codec.INT.fieldOf("coordinate").forGetter(Slice::coordinate),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(Slice::input)
			).apply(instance, Slice::new)
	));

	@Override
	public double compute(FunctionContext context) {
		return this.input.compute(new SinglePointContext(
				this.axis == Direction.Axis.X ? this.coordinate : context.blockX(),
				this.axis == Direction.Axis.Y ? this.coordinate : context.blockY(),
				this.axis == Direction.Axis.Z ? this.coordinate : context.blockZ()
		));
	}

	@Override
	public void fillArray(double[] values, ContextProvider contextProvider) {
		contextProvider.fillAllDirectly(values, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		return visitor.apply(new Slice(this.axis, this.coordinate, this.input.mapAll(visitor)));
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
