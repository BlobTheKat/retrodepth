package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.serialization.Codec;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeChunk;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.RetroGen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the 1.18 chunk upgrade work below and above any old range instead of only below Y 0.
 */
@Mixin(RetroGen.class)
public class RetroGenMixin implements OldRange.Holder {
	@Unique
	private @Nullable OldRange retrodepth$oldRange;

	@Override
	public @Nullable OldRange retrodepth$getOldRange() {
		return this.retrodepth$oldRange;
	}

	@Override
	public void retrodepth$setOldRange(@Nullable OldRange range) {
		this.retrodepth$oldRange = range;
	}

	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;create(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"
		)
	)
	private static Codec<RetroGen> retrodepth$addOldRangeFields(Codec<RetroGen> original) {
		return OldRange.extendCodec(original);
	}

	// The old bedrock is replaced by OldBedrock instead.
	@Inject(method = "replaceOldBedrock", at = @At("HEAD"), cancellable = true)
	private static void retrodepth$keepBedrockAtZero(ProtoChunk chunk, CallbackInfo ci) {
		if (OldRange.of(chunk) != null) {
			ci.cancel();
		}
	}

	// Holes in the old bedrock are only continued downwards.
	@ModifyExpressionValue(
		method = "applyBedrockMask",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/ProtoChunk;getHeightAccessorForGeneration()Lnet/minecraft/world/level/LevelHeightAccessor;"
		)
	)
	private LevelHeightAccessor retrodepth$continueHolesBelowOldRange(LevelHeightAccessor original) {
		OldRange range = this.retrodepth$oldRange;
		if (range == null) {
			return original;
		}

		return LevelHeightAccessor.create(original.getMinY(), range.extendsDown() ? range.minY() - original.getMinY() : 0);
	}

	// Vanilla continues the biome at Y 0 downwards, except where the generator wants a cave biome. Do the same from
	// both ends of the old range. Unlike in 1.18, it can have cave biomes itself, which must not be continued.
	@ModifyReturnValue(method = "getBiomeResolver", at = @At("RETURN"))
	private static NoiseBiomeResolver retrodepth$continueOldBiomes(NoiseBiomeResolver original, NoiseBiomeResolver generator, ProtoChunk chunk) {
		OldRange range = OldRange.of(chunk);
		if (range == null) {
			return original;
		}

		NoiseBiomeChunk oldNoiseBiomes = range.noiseBiomes() ? chunk.getNoiseBiomeChunk() : null;
		NoiseBiomeResolver oldBiomes = oldNoiseBiomes != null
				? oldNoiseBiomes
				: (x, y, z) -> chunk.getBiome(QuartPos.toBlock(x), QuartPos.toBlock(y), QuartPos.toBlock(z));
		int oldMin = QuartPos.fromBlock(range.minY());
		int oldMax = QuartPos.fromBlock(range.maxY());
		return (x, y, z) -> {
			if (range.contains(QuartPos.toBlock(y))) {
				return oldBiomes.getNoiseBiome(x, y, z);
			}

			Holder<Biome> generated = generator.getNoiseBiome(x, y, z);
			if (generated.is(BiomeTags.GENERATED_IN_BELOW_ZERO_RETROGEN)) {
				return generated;
			}

			Holder<Biome> old = oldBiomes.getNoiseBiome(x, y < oldMin ? oldMin : oldMax, z);
			return old.is(BiomeTags.GENERATED_IN_BELOW_ZERO_RETROGEN) ? generated : old;
		};
	}
}
