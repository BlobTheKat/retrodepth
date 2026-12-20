package com.retrodepth.mixin;

import com.retrodepth.worldgen.upgrade.MaterialRulesGround;
import com.retrodepth.worldgen.upgrade.OldBedrock;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extends the terrain of old chunks below and above their old range.
 */
@Mixin(ChunkTerrainBuilder.class)
public class ChunkTerrainBuilderMixin {
	@Shadow
	@Final
	private MaterialRuleContext ruleContext;

	@Shadow
	@Final
	private RuleEvaluator ruleEvaluator;

	@Inject(method = "setBlock", at = @At("HEAD"), cancellable = true)
	private static void retrodepth$protectOldBlocks(ChunkAccess chunk, int x, int blockY, int z, BlockState block, CallbackInfo ci) {
		OldRange oldRange = OldRange.of(chunk);
		if (oldRange != null && oldRange.contains(blockY)) {
			ci.cancel();
		}
	}

	@Inject(method = "fillChunk", at = @At("TAIL"))
	private void retrodepth$replaceOldBedrock(ChunkAccess chunk, NoiseChunk noiseChunk, CarvingMask carvingMask, CallbackInfo ci) {
		OldRange oldRange = OldRange.of(chunk);
		if (oldRange != null) {
			OldBedrock.replace(chunk, oldRange, () -> new MaterialRulesGround(this.ruleContext, this.ruleEvaluator));
		}
	}
}
