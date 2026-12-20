package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Avoids placing structures in the old range of chunks that are being extended.
 */
@Mixin(ChunkGenerator.class)
public class ChunkGeneratorMixin {
	// If the chunk is extended in both directions, the area includes the old range, where blocks are still protected.
	@ModifyReturnValue(method = "getWritableArea", at = @At("RETURN"))
	private static BoundingBox retrodepth$excludeOldRange(BoundingBox original, ChunkAccess chunk) {
		OldRange range = OldRange.of(chunk);
		if (range == null || range.extendsDown() && range.extendsUp()) {
			return original;
		}

		int minY = range.extendsDown() ? original.minY() : range.maxY() + 1;
		int maxY = range.extendsDown() ? range.minY() - 1 : original.maxY();
		return new BoundingBox(original.minX(), minY, original.minZ(), original.maxX(), maxY, original.maxZ());
	}
}
