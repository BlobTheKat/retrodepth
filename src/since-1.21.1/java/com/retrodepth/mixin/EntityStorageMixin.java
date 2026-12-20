package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Moves entities above the roof along with it.
 */
@Mixin(EntityStorage.class)
public class EntityStorageMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@ModifyExpressionValue(
		method = "loadEntities",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/storage/SimpleRegionStorage;read(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Optional<CompoundTag>> retrodepth$moveEntities(CompletableFuture<Optional<CompoundTag>> original) {
		return original.thenApply(chunk -> chunk.map(tag -> RoofLevel.upgradeEntities(this.level, LegacyTags.rename(tag))));
	}

	@ModifyExpressionValue(
		method = "storeEntities",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/nbt/NbtUtils;addCurrentDataVersion(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"
		)
	)
	private CompoundTag retrodepth$storeRoofLevel(CompoundTag chunk) {
		return RoofLevel.store(this.level, chunk);
	}
}
