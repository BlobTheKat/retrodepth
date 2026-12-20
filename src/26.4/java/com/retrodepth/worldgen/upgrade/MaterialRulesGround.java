package com.retrodepth.worldgen.upgrade;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;

public record MaterialRulesGround(MaterialRuleContext context, RuleEvaluator rule) implements OldBedrock.Ground {
	@Override
	public void startColumn(int x, int z) {
		this.context.updateXZ(x, z, 0, 0);
	}

	@Override
	public BlockState getBlock(int x, int y, int z) {
		this.context.updateY(OldBedrock.BURIED, OldBedrock.BURIED, Integer.MIN_VALUE, y);
		BlockState state = this.rule.tryApply(x, y, z);
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
