package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.retrodepth.worldgen.upgrade.LegacyTags;
import com.retrodepth.worldgen.upgrade.RoofLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Moves players above the roof along with it.
 */
@Mixin(PlayerDataStorage.class)
public class PlayerDataStorageMixin {
	@ModifyExpressionValue(
		method = "load(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;)Ljava/util/Optional;",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;readCompressed(Ljava/nio/file/Path;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/CompoundTag;")
	)
	private CompoundTag retrodepth$movePlayer(CompoundTag original, @Local(argsOnly = true) Player player) {
		MinecraftServer server = player.getServer();
		return server == null ? original : RoofLevel.upgradePlayer(server, LegacyTags.rename(original));
	}
}
