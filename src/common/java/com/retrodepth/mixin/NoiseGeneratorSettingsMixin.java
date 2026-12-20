package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import com.retrodepth.worldgen.LavaLevelSettings;
import com.retrodepth.worldgen.RoofLevelSettings;
import java.util.Optional;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adds the optional lava level and roof level fields to noise settings.
 */
@Mixin(NoiseGeneratorSettings.class)
public class NoiseGeneratorSettingsMixin implements LavaLevelSettings, RoofLevelSettings {
	// Null for instances that were not created by the codec.
	@Unique
	private Integer retrodepth$lavaLevel;

	@Unique
	private Integer retrodepth$roofLevel;

	@Override
	public Optional<Integer> retrodepth$getLavaLevel() {
		return Optional.ofNullable(this.retrodepth$lavaLevel);
	}

	@Override
	public void retrodepth$setLavaLevel(Optional<Integer> lavaLevel) {
		this.retrodepth$lavaLevel = lavaLevel.orElse(null);
	}

	@Override
	public Optional<Integer> retrodepth$getRoofLevel() {
		return Optional.ofNullable(this.retrodepth$roofLevel);
	}

	@Override
	public void retrodepth$setRoofLevel(Optional<Integer> roofLevel) {
		this.retrodepth$roofLevel = roofLevel.orElse(null);
	}

	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;create(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;",
			remap = false
		)
	)
	private static Codec<NoiseGeneratorSettings> retrodepth$addLevelFields(Codec<NoiseGeneratorSettings> original) {
		return RoofLevelSettings.extendCodec(LavaLevelSettings.extendCodec(original));
	}
}
