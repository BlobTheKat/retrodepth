package com.retrodepth.mixin;

import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Protects the old range of chunks that are being extended from world generation.
 */
@Mixin(ProtoChunk.class)
public class ProtoChunkBlocksMixin {
	@Inject(
		method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
		at = @At("HEAD"),
		cancellable = true
	)
	private void retrodepth$protectOldBlocks(BlockPos pos, BlockState state, boolean moved, CallbackInfoReturnable<BlockState> cir) {
		if (OldRange.isProtected((ProtoChunk) (Object) this, pos)) {
			cir.setReturnValue(null);
		}
	}

	// Post-processing would update the shape of old blocks and make old fluids flow.
	@Inject(method = "markPosForPostprocessing", at = @At("HEAD"), cancellable = true)
	private void retrodepth$protectFromPostProcessing(BlockPos pos, CallbackInfo ci) {
		if (OldRange.isProtected((ProtoChunk) (Object) this, pos)) {
			ci.cancel();
		}
	}
}
