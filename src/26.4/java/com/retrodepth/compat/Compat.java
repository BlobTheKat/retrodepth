package com.retrodepth.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.LevelHeightAccessor;
import org.jspecify.annotations.Nullable;

/**
 * What differs between Minecraft versions, but means the same.
 */
public final class Compat {
	/** Where chunks store how far they are generated. */
	public static final String STATUS_TAG = "status";
	/** Where chunks store that they are sent through world generation again. */
	public static final String RETROGEN_TAG = "retrogen";
	/** The status of chunks that have blocks. */
	public static final String TERRAIN_STATUS = "minecraft:terrain";

	private Compat() {
	}

	/** Registers the density function types that this version does not have yet: it has them all. */
	public static void registerBackports() {
	}
	public static int minY(LevelHeightAccessor level) {
		return level.getMinY();
	}

	/** Inclusive. */
	public static int maxY(LevelHeightAccessor level) {
		return level.getMaxY();
	}

	public static int minSection(LevelHeightAccessor level) {
		return level.getMinSectionY();
	}

	/** Inclusive. */
	public static int maxSection(LevelHeightAccessor level) {
		return level.getMaxSectionY();
	}

	public static String id(ResourceKey<?> key) {
		return key.identifier().toString();
	}

	public static int intValue(NumericTag tag) {
		return tag.intValue();
	}

	public static double doubleValue(NumericTag tag) {
		return tag.doubleValue();
	}

	public static String stringValue(StringTag tag) {
		return tag.value();
	}

	public static Set<String> keys(CompoundTag tag) {
		return tag.keySet();
	}

	public static Codec<PalettedContainer<BlockState>> blockStatesCodec(ServerLevel level) {
		return level.palettedContainerFactory().blockStatesContainerCodec();
	}
	/** The given codec has to be made from a map codec. */
	public static <A> MapCodec<A> toMapCodec(Codec<A> codec) {
		return MapCodec.assumeMapUnsafe(codec);
	}

	/** Reports invalid values instead of ignoring them. */
	public static <A> MapCodec<Optional<A>> optionalField(Codec<A> codec, String name) {
		return codec.optionalFieldOf(name);
	}
	public static boolean isOrAfter(String status, String other) {
		return getStatus(status).isOrAfter(getStatus(other));
	}

	private static ChunkStatus getStatus(String name) {
		return BuiltInRegistries.CHUNK_STATUS.getValue(Identifier.parse(name));
	}
	public static @Nullable Object getRetrogen(ChunkAccess chunk) {
		return chunk.getRetroGen();
	}

	/** Whether vanilla sends the chunk through world generation again because of the 1.18 height change. */
	public static boolean isBelowZeroRetrogen(CompoundTag retrogen) {
		return Nbt.getInt(retrogen, "has_below_zero_retrogen", 0) != 0;
	}

	public static void setStatusesToRerun(CompoundTag retrogen, String targetStatus) {
		ListTag statuses = new ListTag();
		ChunkStatus target = getStatus(targetStatus);
		for (ChunkStatus status : ChunkStatus.getStatusList()) {
			if (status != ChunkStatus.EMPTY && !status.isAfter(target)) {
				statuses.add(StringTag.valueOf(BuiltInRegistries.CHUNK_STATUS.getKey(status).toString()));
			}
		}

		retrogen.put("statuses_to_rerun", statuses);
	}

	/** Makes the biomes of a chunk from its noise biomes, like vanilla does for chunks from before 26.4. */
	public static void upgradeNoiseBiomes(CompoundTag chunk, String targetStatus) {
		ListTag statuses = new ListTag();
		statuses.add(StringTag.valueOf("minecraft:biomes"));
		CompoundTag retrogen = new CompoundTag();
		retrogen.putString("target_status", targetStatus);
		retrogen.put("statuses_to_rerun", statuses);
		chunk.put(RETROGEN_TAG, retrogen);
		chunk.putString(STATUS_TAG, "minecraft:noise_biomes");
	}

	public static boolean generatesBedrock(ServerLevel level, NoiseGeneratorSettings settings) {
		Registry<MaterialRule> rules = level.registryAccess().lookupOrThrow(Registries.MATERIAL_RULE);
		DynamicOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		return generatesBedrock(settings.materialRule().value(), rules, ops, new HashSet<>());
	}

	private static boolean generatesBedrock(MaterialRule rule, Registry<MaterialRule> rules, DynamicOps<JsonElement> ops, Set<MaterialRule> visited) {
		return visited.add(rule) && MaterialRule.DIRECT_CODEC.encodeStart(ops, rule)
				.result()
				.map(json -> generatesBedrock(json, rules, ops, visited))
				.orElse(true);
	}

	private static boolean generatesBedrock(JsonElement json, Registry<MaterialRule> rules, DynamicOps<JsonElement> ops, Set<MaterialRule> visited) {
		List<JsonElement> children = List.of();
		if (json instanceof JsonObject object) {
			children = List.copyOf(object.asMap().values());
		} else if (json instanceof JsonArray array) {
			children = array.asList();
		} else if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
			if (json.getAsString().equals("minecraft:bedrock")) {
				return true;
			}

			// Rules can refer to other ones by their name.
			Identifier id = Identifier.tryParse(json.getAsString());
			MaterialRule referenced = id == null ? null : rules.getValue(id);
			return referenced != null && generatesBedrock(referenced, rules, ops, visited);
		}

		return children.stream().anyMatch(child -> generatesBedrock(child, rules, ops, visited));
	}

	public static boolean isNaturalGround(BlockState state, NoiseGeneratorSettings settings) {
		return state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(BlockTags.BASE_STONE_NETHER)
				|| state.is(BlockTags.SUBSTRATE_OVERWORLD)
				|| state.is(BlockTags.SAND)
				|| state.is(BlockTags.TERRACOTTA)
				|| state.is(BlockTags.SOUL_FIRE_BASE_BLOCKS)
				|| state.is(Blocks.GRAVEL)
				|| state.is(Blocks.END_STONE);
	}
}
