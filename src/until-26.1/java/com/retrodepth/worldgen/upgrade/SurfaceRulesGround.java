package com.retrodepth.worldgen.upgrade;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;

public final class SurfaceRulesGround implements OldBedrock.Ground {
	private final SurfaceRules.Context context;
	private final SurfaceRules.SurfaceRule rule;
	private final BlockState defaultBlock;

	public SurfaceRulesGround(SurfaceRules.Context context, SurfaceRules.RuleSource rules, BlockState defaultBlock) {
		this.context = context;
		this.rule = rules.apply(context);
		this.defaultBlock = defaultBlock;
	}

	@Override
	public void startColumn(int x, int z) {
		this.context.updateXZ(x, z);
	}

	@Override
	public BlockState getBlock(int x, int y, int z) {
		this.context.updateY(OldBedrock.BURIED, OldBedrock.BURIED, Integer.MIN_VALUE, x, y, z);
		BlockState state = this.rule.tryApply(x, y, z);
		return state == null ? this.defaultBlock : state;
	}
}
