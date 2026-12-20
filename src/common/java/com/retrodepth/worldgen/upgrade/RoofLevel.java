package com.retrodepth.worldgen.upgrade;

import com.retrodepth.compat.Compat;
import com.retrodepth.compat.Nbt;
import com.retrodepth.worldgen.RoofLevelSettings;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/**
 * Keeps saved data above the roof of a dimension in place relative to the roof when its level changes. All data that has
 * a Y stores the roof level that it was saved with. Blocks are moved by {@link ChunkHeightUpgrader}.
 */
public final class RoofLevel {
	/** Where data saves the roof level that it belongs to. */
	public static final String TAG = "retrodepth:roof_level";
	/** Players can be in any dimension, so they save the roof levels of all dimensions that have one. */
	public static final String PLAYER_TAG = "retrodepth:roof_levels";
	/** The level that data without a saved one belongs to. */
	public static final int LEGACY = 128;

	private RoofLevel() {
	}

	/** The roof level of a dimension, or empty if its noise settings do not define a usable one. */
	public static Optional<Integer> of(LevelHeightAccessor level) {
		return getConfigured(level).filter(roof -> roof > Compat.minY(level) && roof <= Compat.maxY(level) + 1);
	}

	static Optional<Integer> getConfigured(LevelHeightAccessor level) {
		return level instanceof ServerLevel serverLevel && serverLevel.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator
				? RoofLevelSettings.of(generator.generatorSettings().value()).retrodepth$getRoofLevel()
				: Optional.empty();
	}

	/** Saves the current roof level to the given data. */
	public static CompoundTag store(LevelHeightAccessor level, CompoundTag tag) {
		of(level).ifPresent(roof -> tag.putInt(TAG, roof));
		return tag;
	}

	/** Moves the entities of a chunk. The given data is not modified. */
	public static CompoundTag upgradeEntities(LevelHeightAccessor level, CompoundTag chunk) {
		int oldRoof = Nbt.getInt(chunk, TAG, LEGACY);
		int newRoof = of(level).orElse(oldRoof);
		if (newRoof == oldRoof) {
			return chunk;
		}

		CompoundTag upgraded = chunk.copy();
		moveEntities(Nbt.getListOrEmpty(upgraded, "Entities"), oldRoof, newRoof - oldRoof);
		upgraded.putInt(TAG, newRoof);
		return upgraded;
	}

	/**
	 * Removes points of interest above the old roof. Minecraft finds them again at their new place when the chunk is loaded.
	 * The given data is not modified.
	 */
	public static CompoundTag upgradePoi(LevelHeightAccessor level, CompoundTag chunk) {
		int oldRoof = Nbt.getInt(chunk, TAG, LEGACY);
		if (of(level).orElse(oldRoof) == oldRoof) {
			return chunk;
		}

		CompoundTag upgraded = chunk.copy();
		CompoundTag sections = Nbt.getCompoundOrEmpty(upgraded, "Sections");
		for (String y : List.copyOf(Compat.keys(sections))) {
			if (Integer.parseInt(y) >= SectionPos.blockToSectionCoord(oldRoof)) {
				sections.remove(y);
			}
		}

		return upgraded;
	}

	/** Moves a player and the positions that they remember. The given data is not modified. */
	public static CompoundTag upgradePlayer(MinecraftServer server, CompoundTag player) {
		CompoundTag upgraded = player.copy();
		CompoundTag oldRoofs = Nbt.getCompoundOrEmpty(player, PLAYER_TAG);
		for (ServerLevel level : server.getAllLevels()) {
			String dimension = Compat.id(level.dimension());
			int oldRoof = Nbt.getInt(oldRoofs, dimension, LEGACY);
			int offset = of(level).orElse(oldRoof) - oldRoof;
			if (offset == 0) {
				continue;
			}

			if (isIn(player, "Dimension", dimension)) {
				moveEntity(upgraded, oldRoof, offset);
				Nbt.getCompound(upgraded, "RootVehicle").flatMap(vehicle -> Nbt.getCompound(vehicle, "Entity"))
						.ifPresent(vehicle -> moveEntity(vehicle, oldRoof, offset));
			}

			for (String key : List.of("respawn", "LastDeathLocation")) {
				CompoundTag position = Nbt.getCompoundOrEmpty(upgraded, key);
				if (isIn(position, "dimension", dimension)) {
					moveBlockPos(position, "pos", oldRoof, offset);
				}
			}

			// The format of the respawn point before 1.21.5.
			if (isIn(upgraded, "SpawnDimension", dimension)) {
				moveInt(upgraded, "SpawnY", oldRoof, offset);
			}

			Nbt.compounds(Nbt.getListOrEmpty(upgraded, "ender_pearls"))
					.filter(pearl -> isIn(pearl, "ender_pearl_dimension", dimension))
					.forEach(pearl -> moveEntity(pearl, oldRoof, offset));
		}

		return upgraded;
	}

	/** Saves the current roof levels of all dimensions for a player. */
	public static CompoundTag getPlayerTag(MinecraftServer server) {
		CompoundTag roofs = new CompoundTag();
		for (ServerLevel level : server.getAllLevels()) {
			of(level).ifPresent(roof -> roofs.putInt(Compat.id(level.dimension()), roof));
		}

		return roofs;
	}

	static void moveEntities(ListTag entities, int oldRoof, int offset) {
		Nbt.compounds(entities).forEach(entity -> moveEntity(entity, oldRoof, offset));
	}

	private static void moveEntity(CompoundTag entity, int oldRoof, int offset) {
		Nbt.getList(entity, "Pos").ifPresent(pos -> {
			if (pos.size() == 3 && pos.get(1) instanceof NumericTag y && Compat.doubleValue(y) >= oldRoof) {
				pos.set(1, DoubleTag.valueOf(Compat.doubleValue(y) + offset));
			}
		});
		// Item frames, paintings and leash knots, in the current and the previous format.
		moveBlockPos(entity, "block_pos", oldRoof, offset);
		moveInt(entity, "TileY", oldRoof, offset);
		// The fence that an animal is leashed to, also in both formats. Other leashes are not stored as a position.
		moveBlockPos(entity, "leash", oldRoof, offset);
		Nbt.getCompound(entity, "Leash").ifPresent(leash -> moveInt(leash, "Y", oldRoof, offset));
		moveEntities(Nbt.getListOrEmpty(entity, "Passengers"), oldRoof, offset);
	}

	private static boolean isIn(CompoundTag tag, String key, String dimension) {
		return Nbt.getString(tag, key).filter(dimension::equals).isPresent();
	}

	private static void moveInt(CompoundTag tag, String key, int oldRoof, int offset) {
		Nbt.getInt(tag, key).filter(y -> y >= oldRoof).ifPresent(y -> tag.putInt(key, y + offset));
	}

	private static void moveBlockPos(CompoundTag tag, String key, int oldRoof, int offset) {
		Nbt.getIntArray(tag, key).filter(pos -> pos.length == 3 && pos[1] >= oldRoof).ifPresent(pos -> {
			int[] moved = pos.clone();
			moved[1] += offset;
			tag.putIntArray(key, moved);
		});
	}
}
