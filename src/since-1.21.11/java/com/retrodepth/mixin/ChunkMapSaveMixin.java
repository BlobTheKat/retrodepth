package com.retrodepth.mixin;

import com.retrodepth.worldgen.upgrade.RoofLevel;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Saves the roof level that the blocks of a chunk belong to.
 */
@Mixin(ChunkMap.class)
public class ChunkMapSaveMixin {
	@Shadow
	@Final
	ServerLevel level;

	@ModifyArg(
		method = "save",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/server/level/ChunkMap;write(Lnet/minecraft/world/level/ChunkPos;Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private Supplier<CompoundTag> retrodepth$storeRoofLevel(Supplier<CompoundTag> chunk) {
		return () -> RoofLevel.store(this.level, chunk.get());
	}
}
