package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import com.retrodepth.compat.Compat;
import com.retrodepth.worldgen.EndCityHeightSettings;
import com.retrodepth.worldgen.FortressHeightSettings.HeightRange;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adds the optional height range field to end cities. {@link EndCityPlacementMixin} uses it.
 */
@Mixin(EndCityStructure.class)
public class EndCityStructureMixin implements EndCityHeightSettings {
	// Null for instances that were not created by the codec.
	@Unique
	private HeightRange retrodepth$heightRange;

	@Override
	public Optional<HeightRange> retrodepth$getHeightRange() {
		return Optional.ofNullable(this.retrodepth$heightRange);
	}

	@Override
	public void retrodepth$setHeightRange(Optional<HeightRange> heightRange) {
		this.retrodepth$heightRange = heightRange.orElse(null);
	}

	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/structure/structures/EndCityStructure;simpleCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"
		)
	)
	private static Codec<EndCityStructure> retrodepth$addHeightRangeField(Codec<EndCityStructure> original) {
		return EndCityHeightSettings.extendCodec(Compat.toMapCodec(original)).codec();
	}
}
