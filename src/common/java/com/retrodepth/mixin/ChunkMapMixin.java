package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.upgrade.ChunkHeightUpgrader;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adapts chunks to a changed height of the world, right after vanilla's own data fixes.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
	@Shadow
	@Final
	ServerLevel level;

	// Chunks are read on multiple threads. It does not matter if this is created more than once.
	@Unique
	private volatile @Nullable ChunkHeightUpgrader retrodepth$heightUpgrader;

	@Shadow
	protected abstract ChunkGenerator generator();

	@ModifyReturnValue(
		method = "upgradeChunkTag(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",
		at = @At("RETURN")
	)
	private CompoundTag retrodepth$upgradeHeight(CompoundTag chunk) {
		if (!(this.generator() instanceof NoiseBasedChunkGenerator generator)) {
			return chunk;
		}

		ChunkHeightUpgrader upgrader = this.retrodepth$heightUpgrader;
		if (upgrader == null) {
			upgrader = new ChunkHeightUpgrader(this.level, generator);
			this.retrodepth$heightUpgrader = upgrader;
		}

		return upgrader.upgrade(LegacyTags.rename(chunk));
	}
}
