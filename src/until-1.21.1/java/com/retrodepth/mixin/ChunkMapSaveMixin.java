package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Saves the roof level that the blocks of a chunk belong to.
 */
@Mixin(ChunkMap.class)
public class ChunkMapSaveMixin {
	@Shadow
	@Final
	ServerLevel level;

	@ModifyExpressionValue(
		method = "save",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/storage/ChunkSerializer;write(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;)Lnet/minecraft/nbt/CompoundTag;"
		)
	)
	private CompoundTag retrodepth$storeRoofLevel(CompoundTag chunk) {
		return RoofLevel.store(this.level, chunk);
	}
}
