package com.retrodepth.worldgen.upgrade;

import com.mojang.serialization.Codec;
import com.retrodepth.Retrodepth;
import com.retrodepth.compat.Compat;
import com.retrodepth.compat.Nbt;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/**
 * Adapts saved chunks of a dimension to a changed bottom or top of the world. Data that is relative to the bottom is
 * shifted, and then for each end:
 * <ul>
 * <li>If the world was extended, the chunk is sent through world generation again with a {@code below_zero_retrogen}
 * tag, which fills in what is missing. This is the counterpart of vanilla's {@code ChunkHeightAndBiomeFix}, which does
 * the same for the 1.18 height change.</li>
 * <li>If the world was cut off, the intact bedrock of the old end is moved to the new one.</li>
 * </ul>
 *
 * <p>If the noise settings define a {@link RoofLevel}, the terrain ends there instead of at the top of the world, and
 * everything above it moves along when it changes. Without one, the top of the nether and of other dimensions with a
 * ceiling is left alone: the ceiling can be far below the top of the world, and the space above it is not part of the
 * terrain.
 *
 * <p>Dimension types only allow multiples of 16 for their height, so both ends are always at a section border.
 */
public final class ChunkHeightUpgrader {
	private static final int CARVING_MASK_BITS_PER_SECTION = 16 * 16 * 16;
	private static final int NO_ROOF = Integer.MAX_VALUE;
	private static final int REMOVED = Integer.MIN_VALUE;
	private static final String EMPTY = "minecraft:empty";
	private static final List<String> BIOME_TAGS = List.of("biomes", "noise_biomes");

	private final boolean overworld;
	private final boolean ignoreTop;
	private final int newMin;
	private final int newMax;
	/** The first section above the roof. */
	private final int newRoof;
	private final int newTerrainMax;
	private final int generatorMinY;
	private final int generatorMaxY;
	private final NoiseGeneratorSettings settings;
	private final boolean generatesBedrock;
	private final Codec<PalettedContainer<BlockState>> blockStatesCodec;

	public ChunkHeightUpgrader(ServerLevel level, NoiseBasedChunkGenerator generator) {
		this.settings = generator.generatorSettings().value();
		this.overworld = level.dimension() == Level.OVERWORLD;
		this.newMin = Compat.minSection(level);
		this.newMax = Compat.maxSection(level);
		this.newRoof = RoofLevel.of(level).map(SectionPos::blockToSectionCoord).orElse(NO_ROOF);
		this.newTerrainMax = Math.min(this.newMax, this.newRoof - 1);
		// Data packs can remove the ceiling flag, but the roof is still there.
		this.ignoreTop = this.newRoof == NO_ROOF && (level.dimensionType().hasCeiling() || level.dimension() == Level.NETHER);
		RoofLevel.getConfigured(level).filter(roof -> this.newRoof == NO_ROOF).ifPresent(roof -> Retrodepth.LOGGER.error(
				"Ignoring the roof_level {} of {} because it is outside of the dimension (Y {} to {})",
				roof, Compat.id(level.dimension()), Compat.minY(level), Compat.maxY(level)
		));
		this.generatorMinY = generator.getMinY();
		this.generatorMaxY = generator.getMinY() + generator.getGenDepth() - 1;
		this.generatesBedrock = Compat.generatesBedrock(level, this.settings);
		this.blockStatesCodec = Compat.blockStatesCodec(level);
	}

	/**
	 * @param chunk the saved chunk, already updated to the current data version; not modified
	 * @return the adapted chunk, or the given one if there is nothing to do
	 */
	public CompoundTag upgrade(CompoundTag chunk) {
		Sections saved = this.findSavedSections(chunk);
		int oldRoof = this.findOldRoof(chunk);
		int terrainMin = this.findTerrainMin(chunk, saved);
		if (terrainMin == this.newMin && saved.min == this.newMin && saved.max == this.newMax && oldRoof == this.newRoof && !isUpgradeFromBefore26_4(chunk)) {
			return chunk;
		}

		try {
			CompoundTag upgraded = chunk.copy();
			return this.upgrade(upgraded, saved, terrainMin, oldRoof) ? upgraded : chunk;
		} catch (RuntimeException e) {
			// Minecraft replaces chunks that fail to load with new ones, so never let this be the reason for it.
			Retrodepth.LOGGER.error("Failed to adapt chunk [{}, {}] to the new world height, loading it as it is",
					Nbt.getInt(chunk, "xPos", 0), Nbt.getInt(chunk, "zPos", 0), e);
			return chunk;
		}
	}

	/** Whether the chunk was saved in the middle of an upgrade, and then updated to a version that stores biomes differently. */
	private static boolean isUpgradeFromBefore26_4(CompoundTag chunk) {
		CompoundTag retrogen = Nbt.getCompoundOrEmpty(chunk, Compat.RETROGEN_TAG);
		return (retrogen.contains(OldRange.MIN_FIELD) || retrogen.contains(OldRange.MAX_FIELD))
				&& !retrogen.contains(OldRange.NOISE_BIOMES_FIELD)
				&& hasOnlyNoiseBiomes(chunk);
	}

	/**
	 * Since 26.4, chunks store the biome of every block. Vanilla makes them from the noise biomes, which are the only ones
	 * that chunks from older versions have.
	 */
	private static boolean hasOnlyNoiseBiomes(CompoundTag chunk) {
		ListTag sections = Nbt.getListOrEmpty(chunk, "sections");
		return Nbt.compounds(sections).anyMatch(section -> section.contains("noise_biomes"))
				&& Nbt.compounds(sections).noneMatch(section -> section.contains("biomes"));
	}

	/** The first section above the roof when the chunk was saved. */
	private int findOldRoof(CompoundTag chunk) {
		if (this.newRoof == NO_ROOF) {
			return NO_ROOF;
		}

		return Nbt.getInt(chunk, RoofLevel.TAG).map(SectionPos::blockToSectionCoord).orElseGet(() -> {
			// Chunks that were saved without this mod lost the level, but must not be moved a second time.
			return this.findBedrock(chunk, this.newRoof - 1, true).cardinality() >= 128
					? this.newRoof
					: SectionPos.blockToSectionCoord(RoofLevel.LEGACY);
		});
	}

	/**
	 * The lowest section that the terrain reached when the chunk was saved. Usually that is the bottom of the world, but
	 * the world can also have been deeper than the terrain. The void below the bedrock is then filled like a world that
	 * became deeper.
	 */
	private int findTerrainMin(CompoundTag chunk, Sections saved) {
		if (!this.generatesBedrock || chunk.contains(Compat.RETROGEN_TAG)) {
			return saved.min;
		}

		return this.findFloorAboveVoid(chunk, saved)
				.filter(floor -> this.generatorMinY < SectionPos.sectionToBlockCoord(floor))
				.orElse(saved.min);
	}

	/** Finds the section that starts with a bedrock floor and only has empty sections below it, if there are any. */
	private Optional<Integer> findFloorAboveVoid(CompoundTag chunk, Sections sections) {
		int y = sections.min;
		while (y <= sections.max && isEmpty(findSection(chunk, y))) {
			y++;
		}

		if (y == sections.min || y > sections.max) {
			return Optional.empty();
		}

		// Players may have broken some of it, but single blocks of bedrock are no floor.
		return findInLowestLayer(this.readStates(findSection(chunk, y)), Blocks.BEDROCK).cardinality() >= 128 ? Optional.of(y) : Optional.empty();
	}

	private static boolean isEmpty(CompoundTag section) {
		ListTag palette = Nbt.getListOrEmpty(Nbt.getCompoundOrEmpty(section, "block_states"), "palette");
		return palette.size() == 1 && getBlockName(palette.get(0)).equals("minecraft:air");
	}

	/** The name of the block in a palette entry. Since 26.3, entries can also be just a name. */
	private static String getBlockName(Tag entry) {
		if (entry instanceof StringTag name) {
			return Compat.stringValue(name);
		}

		return entry instanceof CompoundTag state ? Nbt.getString(state, "Name").orElse("") : "";
	}

	/** The height of the world when the chunk was saved. */
	private Sections findSavedSections(CompoundTag chunk) {
		Optional<Integer> savedMin = Nbt.getInt(chunk, "yPos");
		if (savedMin.isEmpty()) {
			// Only chunks that vanilla just updated from before 1.18 do not store this.
			return this.overworld ? new Sections(-4, 19) : new Sections(0, 15);
		}

		// The top is not stored, but vanilla saves the blocks of all sections, even if they are empty. There are also
		// sections outside of the world, but those only have light.
		int max = Nbt.compounds(Nbt.getListOrEmpty(chunk, "sections"))
				.filter(section -> section.contains("block_states"))
				.mapToInt(ChunkHeightUpgrader::getSectionY)
				.max()
				.orElse(this.newMax);
		return new Sections(savedMin.get(), Math.max(max, savedMin.get()));
	}

	private boolean upgrade(CompoundTag chunk, Sections savedWorld, int terrainMin, int oldRoof) {
		Sections saved = new Sections(terrainMin, Math.min(savedWorld.max, oldRoof - 1));
		// The chunk may have been saved in the middle of an earlier upgrade. In that case, go back to the part that it
		// started with and the status that it had before.
		Optional<CompoundTag> oldRetrogen = Nbt.getCompound(chunk, Compat.RETROGEN_TAG);
		Sections old = oldRetrogen.map(tag -> getOldSections(tag, saved)).orElse(saved);
		String status = oldRetrogen
				.flatMap(tag -> Nbt.getString(tag, "target_status"))
				.or(() -> Nbt.getString(chunk, Compat.STATUS_TAG))
				.orElse(EMPTY);
		boolean noiseBiomes = hasOnlyNoiseBiomes(chunk);
		Sections kept = new Sections(Math.max(old.min, this.newMin), Math.min(old.max, this.newTerrainMax));
		if (kept.min > kept.max) {
			return false;
		}

		Moves moves = new Moves(kept, oldRoof, this.newRoof, this.newMax);
		// An unfinished upgrade has bedrock at either its old or its new end, depending on how far it got.
		BitSet floorBedrock = new BitSet();
		if (saved.min < this.newMin && old.min <= this.newMin) {
			floorBedrock.or(this.findBedrock(chunk, saved.min, false));
			floorBedrock.or(this.findBedrock(chunk, old.min, false));
		}

		BitSet roofBedrock = new BitSet();
		if (!this.ignoreTop && saved.max > this.newTerrainMax && old.max >= this.newTerrainMax) {
			roofBedrock.or(this.findBedrock(chunk, saved.max, true));
			roofBedrock.or(this.findBedrock(chunk, old.max, true));
		}

		this.shiftPostProcessing(chunk, savedWorld, moves);
		this.shiftUpgradeData(chunk, savedWorld, moves);
		this.shiftCarvingMask(chunk, "carving_mask", savedWorld, kept);
		// Before 1.21.2, there were separate ones for caves in air and in water.
		Nbt.getCompound(chunk, "CarvingMasks").ifPresent(masks -> {
			for (String key : List.copyOf(Compat.keys(masks))) {
				this.shiftCarvingMask(masks, key, savedWorld, kept);
			}
		});
		moveBlocks(chunk, "block_entities", moves);
		moveBlocks(chunk, "block_ticks", moves);
		moveBlocks(chunk, "fluid_ticks", moves);
		if (this.newRoof != NO_ROOF) {
			// Only present in chunks from before 1.17 and unfinished ones.
			RoofLevel.moveEntities(
					Nbt.getListOrEmpty(chunk, "entities"), SectionPos.sectionToBlockCoord(oldRoof), SectionPos.sectionToBlockCoord(this.newRoof - oldRoof)
			);
			chunk.putInt(RoofLevel.TAG, SectionPos.sectionToBlockCoord(this.newRoof));
		}

		// Both are calculated again when they are missing.
		chunk.remove("Heightmaps");
		chunk.remove("isLightOn");
		this.rebuildSections(chunk, kept, moves);
		this.placeBedrock(chunk, kept.min, false, floorBedrock);
		this.placeBedrock(chunk, kept.max, true, roofBedrock);
		chunk.remove(Compat.RETROGEN_TAG);
		chunk.putString(Compat.STATUS_TAG, status);
		chunk.putInt("yPos", this.newMin);

		boolean extendDown = kept.min > this.newMin && this.generatorMinY < kept.minY();
		boolean extendUp = !this.ignoreTop && kept.max < this.newTerrainMax && this.generatorMaxY > kept.maxY();
		if (!Compat.isOrAfter(status, "minecraft:biomes")) {
			return true;
		}

		if (!extendDown && !extendUp) {
			if (noiseBiomes) {
				Compat.upgradeNoiseBiomes(chunk, status);
			}

			return true;
		}

		BitSet holes = new BitSet(256);
		if (Compat.isOrAfter(status, Compat.TERRAIN_STATUS)) {
			Optional<PalettedContainer<BlockState>> floor = this.readStates(findSection(chunk, kept.min));
			BitSet air = findInLowestLayer(floor, Blocks.AIR);
			if (this.generatesBedrock && air.cardinality() == 256 && this.findFloorAboveVoid(chunk, kept).isEmpty()) {
				// Like vanilla, leave chunks alone that are open to the void everywhere.
				if (noiseBiomes) {
					Compat.upgradeNoiseBiomes(chunk, status);
				}

				return true;
			}

			// Without any bedrock, gaps in the lowest layer are caves instead of holes to the void.
			if (extendDown && oldRetrogen.isPresent()) {
				holes = BitSet.valueOf(Nbt.getLongArray(oldRetrogen.get(), "missing_bedrock").orElse(new long[0]));
			} else if (extendDown && !findInLowestLayer(floor, Blocks.BEDROCK).isEmpty()) {
				holes = air;
			}
		}

		CompoundTag retrogen = new CompoundTag();
		retrogen.putString("target_status", status);
		retrogen.putLongArray("missing_bedrock", holes.toLongArray());
		if (extendDown) {
			retrogen.putInt(OldRange.MIN_FIELD, kept.minY());
		}

		if (extendUp) {
			retrogen.putInt(OldRange.MAX_FIELD, kept.maxY());
		}

		if (this.newRoof != NO_ROOF) {
			retrogen.putInt(OldRange.ABOVE_ROOF_FIELD, SectionPos.sectionToBlockCoord(this.newRoof));
		}

		if (noiseBiomes) {
			retrogen.putBoolean(OldRange.NOISE_BIOMES_FIELD, true);
		}

		Compat.setStatusesToRerun(retrogen, status);
		chunk.put(Compat.RETROGEN_TAG, retrogen);
		chunk.putString(Compat.STATUS_TAG, EMPTY);
		return true;
	}

	private static Sections getOldSections(CompoundTag retrogen, Sections saved) {
		Optional<Integer> minY = Nbt.getInt(retrogen, OldRange.MIN_FIELD);
		Optional<Integer> maxY = Nbt.getInt(retrogen, OldRange.MAX_FIELD);
		if (minY.isEmpty() && maxY.isEmpty()) {
			// Vanilla's own upgrade always starts at Y 0. Since 26.4, the tag is also used for other changes.
			return Compat.isBelowZeroRetrogen(retrogen) ? new Sections(Math.max(saved.min, 0), saved.max) : saved;
		}

		return new Sections(
				minY.map(SectionPos::blockToSectionCoord).orElse(saved.min),
				maxY.map(SectionPos::blockToSectionCoord).orElse(saved.max)
		);
	}

	private static int getSectionY(CompoundTag section) {
		return Nbt.getInt(section, "Y", 0);
	}

	private static CompoundTag findSection(CompoundTag chunk, int sectionY) {
		return Nbt.compounds(Nbt.getListOrEmpty(chunk, "sections"))
				.filter(section -> getSectionY(section) == sectionY)
				.findFirst()
				.orElseGet(CompoundTag::new);
	}

	/** Moves sections and removes their light, then continues the biomes of the kept part downwards and upwards. */
	private void rebuildSections(CompoundTag chunk, Sections kept, Moves moves) {
		CompoundTag lowest = findSection(chunk, kept.min);
		CompoundTag highest = findSection(chunk, kept.max);
		ListTag sections = new ListTag();
		Set<Integer> present = new HashSet<>();
		for (CompoundTag section : Nbt.compounds(Nbt.getListOrEmpty(chunk, "sections")).toList()) {
			int oldY = getSectionY(section);
			int y = moves.apply(oldY);
			if (y != REMOVED) {
				section.remove("BlockLight");
				section.remove("SkyLight");
				section.putByte("Y", (byte) y);
				sections.add(section);
				present.add(y);
			} else if (moves.isAboveRoof(oldY) && this.readStates(section).filter(states -> states.maybeHas(state -> !state.isAir())).isPresent()) {
				Retrodepth.LOGGER.warn("Removing blocks from Y {} in chunk [{}, {}]: there is no space for them above the new roof",
						SectionPos.sectionToBlockCoord(oldY), Nbt.getInt(chunk, "xPos", 0), Nbt.getInt(chunk, "zPos", 0));
			}
		}

		for (int y = this.newMin; y <= this.newMax; y++) {
			if (present.contains(y)) {
				continue;
			}

			CompoundTag section = new CompoundTag();
			for (String key : BIOME_TAGS) {
				Tag biomes = (y < kept.min ? lowest : highest).get(key);
				if (biomes != null) {
					section.put(key, biomes.copy());
				}
			}

			if (!section.isEmpty()) {
				section.putByte("Y", (byte) y);
				sections.add(section);
			}
		}

		chunk.put("sections", sections);
	}

	/**
	 * Finds the bedrock in the lowest or highest layers of a section, as {@code (layer * 16 + z) * 16 + x}, where layer 0
	 * is the outermost one.
	 */
	private BitSet findBedrock(CompoundTag chunk, int sectionY, boolean roof) {
		BitSet bedrock = new BitSet();
		this.readStates(findSection(chunk, sectionY)).ifPresent(states -> {
			for (int i = 0; i < OldBedrock.LAYERS * 256; i++) {
				if (states.get(i & 15, getLocalY(i >> 8, roof), i >> 4 & 15).is(Blocks.BEDROCK)) {
					bedrock.set(i);
				}
			}
		});

		return roof && !OldBedrock.isRoof(bedrock.get(0, 256).cardinality()) ? new BitSet() : bedrock;
	}

	/**
	 * Places bedrock found by {@link #findBedrock} in the section at the new end. The outermost layer replaces
	 * everything, so that it is closed. The other layers only replace natural ground, not caves or buildings.
	 */
	private void placeBedrock(CompoundTag chunk, int sectionY, boolean roof, BitSet bedrock) {
		if (bedrock.isEmpty()) {
			return;
		}

		CompoundTag section = findSection(chunk, sectionY);
		this.readStates(section).ifPresent(states -> {
			bedrock.stream().forEach(i -> {
				int x = i & 15;
				int y = getLocalY(i >> 8, roof);
				int z = i >> 4 & 15;
				if (i < 256 || this.isNaturalGround(states.get(x, y, z))) {
					states.set(x, y, z, Blocks.BEDROCK.defaultBlockState());
				}
			});
			section.put("block_states", this.blockStatesCodec.encodeStart(NbtOps.INSTANCE, states).result().orElseThrow());

			int outermostY = SectionPos.sectionToBlockCoord(sectionY, getLocalY(0, roof));
			Nbt.getList(chunk, "block_entities").ifPresent(list -> list.removeIf(tag -> tag instanceof CompoundTag entity
					&& Nbt.getInt(entity, "y", 0) == outermostY
					&& bedrock.get((Nbt.getInt(entity, "z", 0) & 15) << 4 | Nbt.getInt(entity, "x", 0) & 15)));
		});
	}

	private static int getLocalY(int layer, boolean roof) {
		return roof ? 15 - layer : layer;
	}

	private boolean isNaturalGround(BlockState state) {
		return Compat.isNaturalGround(state, this.settings);
	}

	private Optional<PalettedContainer<BlockState>> readStates(CompoundTag section) {
		// Broken sections are reported when the chunk itself is read.
		return Optional.ofNullable(section.get("block_states"))
				.flatMap(tag -> this.blockStatesCodec.parse(NbtOps.INSTANCE, tag).resultOrPartial(error -> { }));
	}

	/** Finds the columns that have the given block in the lowest layer, as {@code z * 16 + x}. */
	private static BitSet findInLowestLayer(Optional<PalettedContainer<BlockState>> section, Block block) {
		BitSet columns = new BitSet(256);
		section.ifPresent(states -> {
			for (int i = 0; i < 256; i++) {
				if (states.get(i & 15, 0, i >> 4).is(block)) {
					columns.set(i);
				}
			}
		});
		return columns;
	}

	private static void moveBlocks(CompoundTag chunk, String key, Moves moves) {
		Nbt.getList(chunk, key).ifPresent(list -> list.removeIf(tag -> {
			if (tag instanceof CompoundTag block) {
				int y = Nbt.getInt(block, "y", 0);
				int sectionY = moves.apply(SectionPos.blockToSectionCoord(y));
				if (sectionY == REMOVED) {
					return true;
				}

				block.putInt("y", SectionPos.sectionToBlockCoord(sectionY, SectionPos.sectionRelative(y)));
			}

			return false;
		}));
	}

	private void shiftPostProcessing(CompoundTag chunk, Sections saved, Moves moves) {
		Nbt.getList(chunk, "PostProcessing").ifPresent(old -> {
			ListTag shifted = new ListTag();
			for (int y = this.newMin; y <= this.newMax; y++) {
				shifted.add(new ListTag());
			}

			for (int i = 0; i < old.size(); i++) {
				int y = moves.apply(i + saved.min);
				if (y != REMOVED) {
					shifted.set(y - this.newMin, old.get(i));
				}
			}

			chunk.put("PostProcessing", shifted);
		});
	}

	private void shiftUpgradeData(CompoundTag chunk, Sections saved, Moves moves) {
		Nbt.getCompound(chunk, "UpgradeData").flatMap(tag -> Nbt.getCompound(tag, "Indices")).ifPresent(old -> {
			CompoundTag shifted = new CompoundTag();
			for (String key : Compat.keys(old)) {
				try {
					int y = moves.apply(Integer.parseInt(key) + saved.min);
					if (y != REMOVED) {
						shifted.put(Integer.toString(y - this.newMin), old.get(key));
					}
				} catch (NumberFormatException ignored) {
					// Vanilla does not read these either.
				}
			}

			Nbt.getCompoundOrEmpty(chunk, "UpgradeData").put("Indices", shifted);
		});
	}

	private void shiftCarvingMask(CompoundTag tag, String key, Sections saved, Sections kept) {
		Nbt.getLongArray(tag, key).ifPresent(old -> {
			// Saved masks are cut off after the last carved block, but a BitSet can be read beyond its end.
			BitSet mask = BitSet.valueOf(old).get(
					(kept.min - saved.min) * CARVING_MASK_BITS_PER_SECTION,
					(kept.max + 1 - saved.min) * CARVING_MASK_BITS_PER_SECTION
			);
			int offset = (kept.min - this.newMin) * CARVING_MASK_BITS_PER_SECTION;
			BitSet shifted = new BitSet();
			mask.stream().forEach(i -> shifted.set(i + offset));
			tag.putLongArray(key, shifted.toLongArray());
		});
	}

	/** Where old sections go: the kept part of the terrain stays, and everything above the roof moves along with it. */
	private record Moves(Sections kept, int oldRoof, int newRoof, int newMax) {
		/** Returns the new section Y, or {@link #REMOVED}. */
		int apply(int sectionY) {
			if (this.kept.contains(sectionY)) {
				return sectionY;
			}

			return this.isAboveRoof(sectionY) && sectionY - this.oldRoof + this.newRoof <= this.newMax
					? sectionY - this.oldRoof + this.newRoof
					: REMOVED;
		}

		boolean isAboveRoof(int sectionY) {
			return sectionY >= this.oldRoof;
		}
	}

	/** An inclusive range of section coordinates. */
	private record Sections(int min, int max) {
		boolean contains(int sectionY) {
			return sectionY >= this.min && sectionY <= this.max;
		}

		int minY() {
			return SectionPos.sectionToBlockCoord(this.min);
		}

		int maxY() {
			return SectionPos.sectionToBlockCoord(this.max, 15);
		}
	}
}
