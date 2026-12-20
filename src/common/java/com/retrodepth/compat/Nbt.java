package com.retrodepth.compat;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;

/**
 * Reads NBT in the same way on all Minecraft versions. Values that are missing or have another type are empty.
 */
public final class Nbt {
	private Nbt() {
	}

	public static Optional<Integer> getInt(CompoundTag tag, String key) {
		return tag.get(key) instanceof NumericTag number ? Optional.of(Compat.intValue(number)) : Optional.empty();
	}

	public static int getInt(CompoundTag tag, String key, int fallback) {
		return getInt(tag, key).orElse(fallback);
	}

	public static Optional<String> getString(CompoundTag tag, String key) {
		return tag.get(key) instanceof StringTag string ? Optional.of(Compat.stringValue(string)) : Optional.empty();
	}

	public static Optional<CompoundTag> getCompound(CompoundTag tag, String key) {
		return tag.get(key) instanceof CompoundTag compound ? Optional.of(compound) : Optional.empty();
	}

	/** Returns a new tag that is not part of the given one if there is none. */
	public static CompoundTag getCompoundOrEmpty(CompoundTag tag, String key) {
		return getCompound(tag, key).orElseGet(CompoundTag::new);
	}

	public static Optional<ListTag> getList(CompoundTag tag, String key) {
		return tag.get(key) instanceof ListTag list ? Optional.of(list) : Optional.empty();
	}

	/** Returns a new list that is not part of the given tag if there is none. */
	public static ListTag getListOrEmpty(CompoundTag tag, String key) {
		return getList(tag, key).orElseGet(ListTag::new);
	}

	public static Optional<int[]> getIntArray(CompoundTag tag, String key) {
		return tag.get(key) instanceof IntArrayTag array ? Optional.of(array.getAsIntArray()) : Optional.empty();
	}

	public static Optional<long[]> getLongArray(CompoundTag tag, String key) {
		return tag.get(key) instanceof LongArrayTag array ? Optional.of(array.getAsLongArray()) : Optional.empty();
	}

	public static Stream<CompoundTag> compounds(ListTag list) {
		return list.stream().filter(CompoundTag.class::isInstance).map(CompoundTag.class::cast);
	}
}
