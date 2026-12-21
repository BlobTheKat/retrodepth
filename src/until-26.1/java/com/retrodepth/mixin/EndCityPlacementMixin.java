package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.retrodepth.worldgen.EndCityHeightSettings;
import com.retrodepth.worldgen.FortressHeightSettings.HeightRange;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Places end cities within their height range, if they have one.
 */
@Mixin(EndCityStructure.class)
public class EndCityPlacementMixin {
	@ModifyExpressionValue(
		method = "findGenerationPoint",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/structure/structures/EndCityStructure;getLowestYIn5by5BoxOffset7Blocks(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/core/BlockPos;"
		)
	)
	private BlockPos retrodepth$startInRange(
			BlockPos original, Structure.GenerationContext context, @Local Rotation rotation
	) {
		HeightRange range = this.retrodepth$heightRange();
		return range == null ? original : EndCityHeightSettings.startInRange(original, rotation, context, range);
	}

	@ModifyConstant(method = "findGenerationPoint", constant = @Constant(intValue = 60))
	private int retrodepth$minY(int original) {
		HeightRange range = this.retrodepth$heightRange();
		return range == null ? original : range.minY();
	}

	@Unique
	private HeightRange retrodepth$heightRange() {
		return EndCityHeightSettings.of((EndCityStructure) (Object) this).retrodepth$getHeightRange().orElse(null);
	}
}
