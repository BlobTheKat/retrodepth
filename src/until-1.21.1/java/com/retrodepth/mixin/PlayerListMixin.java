package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Moves the player of a singleplayer world along with the roof. They are stored in the world itself.
 */
@Mixin(PlayerList.class)
public class PlayerListMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@ModifyExpressionValue(
		method = "load",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/WorldData;getLoadedPlayerTag()Lnet/minecraft/nbt/CompoundTag;"
		)
	)
	private @Nullable CompoundTag retrodepth$movePlayer(@Nullable CompoundTag original) {
		return original == null ? null : RoofLevel.upgradePlayer(this.server, LegacyTags.rename(original));
	}
}
