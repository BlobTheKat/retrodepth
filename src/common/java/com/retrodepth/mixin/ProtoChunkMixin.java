package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the whole height of chunks that are being extended available to world generation, except for new structures.
 */
@Mixin(ProtoChunk.class)
public class ProtoChunkMixin {
	// Vanilla would limit generation to Y -64 to -1. Use the whole chunk instead, so that everything is placed relative
	// to the real ends of the world. The old range is protected separately.
	@ModifyReturnValue(method = "getHeightAccessorForGeneration", at = @At("RETURN"))
	private LevelHeightAccessor retrodepth$generateInWholeChunk(LevelHeightAccessor original) {
		ProtoChunk self = (ProtoChunk) (Object) this;
		return OldRange.of(self) == null ? original : self;
	}

	// Like vanilla, only allow new structures that do not reach into the old range.
	@Inject(method = "setStartForStructure", at = @At("HEAD"), cancellable = true)
	private void retrodepth$preventStructuresInOldRange(Structure structure, StructureStart start, CallbackInfo ci) {
		OldRange range = OldRange.of((ProtoChunk) (Object) this);
		if (range != null && !start.getPieces().isEmpty()) {
			BoundingBox box = start.getBoundingBox();
			if (range.intersects(box.minY(), box.maxY())) {
				ci.cancel();
			}
		}
	}
}
