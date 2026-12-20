package com.retrodepth.mixin;

import com.retrodepth.worldgen.upgrade.RoofLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Saves the roof levels that the positions of a player belong to.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
	@Shadow
	@Final
	public MinecraftServer server;

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void retrodepth$storeRoofLevels(CompoundTag player, CallbackInfo ci) {
		player.put(RoofLevel.PLAYER_TAG, RoofLevel.getPlayerTag(this.server));
	}
}
