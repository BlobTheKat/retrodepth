package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.serialization.Codec;
import com.retrodepth.compat.Compat;
import com.retrodepth.worldgen.upgrade.OldRange;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.BelowZeroRetrogen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Makes the 1.18 chunk upgrade work below and above any old range instead of only below Y 0.
 */
@Mixin(BelowZeroRetrogen.class)
public class BelowZeroRetrogenMixin implements OldRange.Holder {
	@Shadow
	@Final
	private static Set<ResourceKey<Biome>> RETAINED_RETROGEN_BIOMES;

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
			target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;create(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;",
			remap = false
		)
	)
	private static Codec<BelowZeroRetrogen> retrodepth$addOldRangeFields(Codec<BelowZeroRetrogen> original) {
		return OldRange.extendCodec(original);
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

		return LevelHeightAccessor.create(Compat.minY(original), range.extendsDown() ? range.minY() - Compat.minY(original) : 0);
	}

	// Vanilla continues the biome at Y 0 downwards, except where the generator wants a cave biome. Do the same from
	// both ends of the old range. Unlike in 1.18, it can have cave biomes itself, which must not be continued.
	@ModifyReturnValue(method = "getBiomeResolver", at = @At("RETURN"))
	private static BiomeResolver retrodepth$continueOldBiomes(BiomeResolver original, BiomeResolver generator, ChunkAccess chunk) {
		OldRange range = OldRange.of(chunk);
		if (range == null) {
			return original;
		}

		int oldMin = QuartPos.fromBlock(range.minY());
		int oldMax = QuartPos.fromBlock(range.maxY());
		return (x, y, z, sampler) -> {
			Holder<Biome> generated = generator.getNoiseBiome(x, y, z, sampler);
			if (generated.is(RETAINED_RETROGEN_BIOMES::contains)) {
				return generated;
			}

			Holder<Biome> old = chunk.getNoiseBiome(x, y < oldMin ? oldMin : oldMax, z);
			return old.is(RETAINED_RETROGEN_BIOMES::contains) ? generated : old;
		};
	}
}
