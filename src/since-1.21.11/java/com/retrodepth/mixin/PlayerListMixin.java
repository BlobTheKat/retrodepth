package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Moves players above the roof along with it.
 */
@Mixin(PlayerList.class)
public class PlayerListMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@ModifyReturnValue(method = "loadPlayerData", at = @At("RETURN"))
	private Optional<CompoundTag> retrodepth$movePlayer(Optional<CompoundTag> original) {
		return original.map(player -> RoofLevel.upgradePlayer(this.server, LegacyTags.rename(player)));
	}
}
