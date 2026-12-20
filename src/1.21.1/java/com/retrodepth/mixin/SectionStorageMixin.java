package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Forgets points of interest (such as nether portals) above the old roof when it moves.
 */
@Mixin(SectionStorage.class)
public class SectionStorageMixin {
	@Shadow
	@Final
	protected LevelHeightAccessor levelHeightAccessor;

	@ModifyExpressionValue(
		method = "tryRead",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/storage/SimpleRegionStorage;read(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Optional<CompoundTag>> retrodepth$forgetMovedSections(CompletableFuture<Optional<CompoundTag>> original) {
		return original.thenApply(chunk -> chunk.map(tag -> RoofLevel.upgradePoi(this.levelHeightAccessor, LegacyTags.rename(tag))));
	}

	@ModifyExpressionValue(
		method = "writeColumn(Lnet/minecraft/world/level/ChunkPos;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Dynamic;getValue()Ljava/lang/Object;", remap = false)
	)
	private Object retrodepth$storeRoofLevel(Object chunk) {
		return chunk instanceof CompoundTag tag ? RoofLevel.store(this.levelHeightAccessor, tag) : chunk;
	}
}
