package com.retrodepth.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.retrodepth.Retrodepth;
import com.retrodepth.worldgen.density.BackportedDensityFunctions;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.LevelHeightAccessor;
import org.jspecify.annotations.Nullable;

/**
 * What differs between Minecraft versions, but means the same.
 */
public final class Compat {
	/** Where chunks store how far they are generated. */
	public static final String STATUS_TAG = "Status";
	/** Where chunks store that they are sent through world generation again. */
	public static final String RETROGEN_TAG = "below_zero_retrogen";
	/** The status of chunks that have blocks. */
	public static final String TERRAIN_STATUS = "minecraft:noise";

	private Compat() {
	}

	/** Registers the density function types that this version does not have yet. */
	public static void registerBackports() {
		BackportedDensityFunctions.register();
	}

	public static void registerDensityFunctionType(String name, KeyDispatchDataCodec<? extends DensityFunction> codec) {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, new ResourceLocation(Retrodepth.MOD_ID, name), codec.codec());
	}
	public static int minY(LevelHeightAccessor level) {
		return level.getMinBuildHeight();
	}

	/** Inclusive. */
	public static int maxY(LevelHeightAccessor level) {
		return level.getMaxBuildHeight() - 1;
	}

	public static int minSection(LevelHeightAccessor level) {
		return level.getMinSection();
	}

	/** Inclusive. */
	public static int maxSection(LevelHeightAccessor level) {
		return level.getMaxSection() - 1;
	}

	public static String id(ResourceKey<?> key) {
		return key.location().toString();
	}

	public static int intValue(NumericTag tag) {
		return tag.getAsInt();
	}

	public static double doubleValue(NumericTag tag) {
		return tag.getAsDouble();
	}

	public static String stringValue(StringTag tag) {
		return tag.getAsString();
	}

	public static Set<String> keys(CompoundTag tag) {
		return tag.getAllKeys();
	}

	public static Codec<PalettedContainer<BlockState>> blockStatesCodec(ServerLevel level) {
		return PalettedContainer.codecRW(
				Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState()
		);
	}
	/** The given codec has to be made from a map codec. */
	public static <A> MapCodec<A> toMapCodec(Codec<A> codec) {
		return ((MapCodec.MapCodecCodec<A>) codec).codec();
	}

	/** Reports invalid values instead of ignoring them. */
	public static <A> MapCodec<Optional<A>> optionalField(Codec<A> codec, String name) {
		return new MapCodec<>() {
			@Override
			public <T> DataResult<Optional<A>> decode(DynamicOps<T> ops, MapLike<T> input) {
				T value = input.get(name);
				return value == null ? DataResult.success(Optional.empty()) : codec.parse(ops, value).map(Optional::of);
			}

			@Override
			public <T> RecordBuilder<T> encode(Optional<A> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
				return input.isPresent() ? prefix.add(name, codec.encodeStart(ops, input.get())) : prefix;
			}

			@Override
			public <T> Stream<T> keys(DynamicOps<T> ops) {
				return Stream.of(ops.createString(name));
			}
		};
	}
	public static boolean isOrAfter(String status, String other) {
		return getStatus(status).isOrAfter(getStatus(other));
	}

	private static ChunkStatus getStatus(String name) {
		return BuiltInRegistries.CHUNK_STATUS.get(new ResourceLocation(name));
	}
	public static @Nullable Object getRetrogen(ChunkAccess chunk) {
		return chunk.getBelowZeroRetrogen();
	}

	public static boolean isBelowZeroRetrogen(CompoundTag retrogen) {
		return true;
	}

	public static void setStatusesToRerun(CompoundTag retrogen, String targetStatus) {
		// Everything is always generated again.
	}

	public static void upgradeNoiseBiomes(CompoundTag chunk, String targetStatus) {
		// There are no other biomes than these.
	}

	public static boolean generatesBedrock(ServerLevel level, NoiseGeneratorSettings settings) {
		return SurfaceRules.RuleSource.CODEC
				.encodeStart(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), settings.surfaceRule())
				.result()
				.map(rule -> rule.toString().contains("\"minecraft:bedrock\""))
				.orElse(true);
	}

	public static boolean isNaturalGround(BlockState state, NoiseGeneratorSettings settings) {
		return state.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES)
				|| state.is(BlockTags.NETHER_CARVER_REPLACEABLES)
				|| state.is(settings.defaultBlock().getBlock());
	}
}
