package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.upgrade.OldRange;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Protects the old range of chunks that are being extended from features and structures, also from those that reach into
 * it from a neighbor.
 */
@Mixin(WorldGenRegion.class)
public class WorldGenRegionMixin {
	@Shadow
	@Final
	private ChunkAccess center;

	// Features at the old height of the generating chunk are refused in its neighbors too. Otherwise, only the parts that
	// reach into them would be placed.
	@ModifyReturnValue(method = "ensureCanWrite", at = @At("RETURN"))
	private boolean retrodepth$protectOldBlocks(boolean original, BlockPos pos) {
		return original && !OldRange.isProtected(this.center, pos) && !this.retrodepth$isProtected(pos);
	}

	// Features fill chests and spawners through their block entity, even if placing the block was refused.
	@Inject(method = "getBlockEntity", at = @At("HEAD"), cancellable = true)
	private void retrodepth$protectOldBlockEntities(BlockPos pos, CallbackInfoReturnable<BlockEntity> cir) {
		if (this.retrodepth$isProtected(pos)) {
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
	private void retrodepth$preventEntitiesInOldRange(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		BlockPos pos = entity.blockPosition();
		if (OldRange.isProtected(this.center, pos) || this.retrodepth$isProtected(pos)) {
			cir.setReturnValue(false);
		}
	}

	@Unique
	private boolean retrodepth$isProtected(BlockPos pos) {
		return OldRange.isProtected(((WorldGenRegion) (Object) this).getChunk(pos), pos);
	}
}
