package com.retrodepth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.serialization.Codec;
import com.retrodepth.compat.Compat;
import com.retrodepth.worldgen.FortressHeightSettings;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Adds the optional height range field to nether fortresses.
 */
@Mixin(NetherFortressStructure.class)
public class NetherFortressStructureMixin implements FortressHeightSettings {
	// Null for instances that were not created by the codec.
	@Unique
	private HeightRange retrodepth$heightRange;

	@Override
	public Optional<HeightRange> retrodepth$getHeightRange() {
		return Optional.ofNullable(this.retrodepth$heightRange);
	}

	@Override
	public void retrodepth$setHeightRange(Optional<HeightRange> heightRange) {
		this.retrodepth$heightRange = heightRange.orElse(null);
	}

	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/structure/structures/NetherFortressStructure;simpleCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"
		)
	)
	private static Codec<NetherFortressStructure> retrodepth$addHeightRangeField(Codec<NetherFortressStructure> original) {
		return FortressHeightSettings.extendCodec(Compat.toMapCodec(original)).codec();
	}

	@ModifyReturnValue(method = "findGenerationPoint", at = @At("RETURN"))
	private Optional<Structure.GenerationStub> retrodepth$moveIntoHeightRange(
			Optional<Structure.GenerationStub> original, Structure.GenerationContext context
	) {
		HeightRange range = this.retrodepth$heightRange;
		if (range == null) {
			return original;
		}

		return original.map(stub -> new Structure.GenerationStub(stub.position().atY(range.minY()), pieces -> {
			stub.generator().ifLeft(generator -> generator.accept(pieces));
			pieces.moveInsideHeights(context.random(), range.minY(), range.maxY());
		}));
	}
}
