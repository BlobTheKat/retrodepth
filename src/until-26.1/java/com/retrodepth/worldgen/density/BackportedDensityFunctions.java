package com.retrodepth.worldgen.density;

import com.retrodepth.compat.Compat;

/**
 * Density function types that Minecraft only has from 26.4 on, registered in the {@code retrodepth} namespace so that
 * datapacks for older versions can use them. They read and work like the vanilla ones.
 */
public final class BackportedDensityFunctions {
	private BackportedDensityFunctions() {
	}

	public static void register() {
		Compat.registerDensityFunctionType("domain_warp", DomainWarp.CODEC);
		Compat.registerDensityFunctionType("slice", Slice.CODEC);
		Compat.registerDensityFunctionType("distance_to_point", DistanceToPoint.CODEC);
		Compat.registerDensityFunctionType("end_outer_islands", EndOuterIslands.CODEC);
	}
}
