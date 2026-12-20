package com.retrodepth.worldgen.upgrade;

import com.retrodepth.compat.Compat;
import com.retrodepth.compat.Nbt;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * Reads worlds that were saved when this mod was still called Retrogen. Its tags are saved again under their new names.
 */
public final class LegacyTags {
	private static final String OLD_PREFIX = "retrogen:";
	private static final String NEW_PREFIX = "retrodepth:";

	private LegacyTags() {
	}

	/** Returns the given chunk or player with the current tag names. The given data is not modified. */
	public static CompoundTag rename(CompoundTag tag) {
		boolean inTag = hasOldNames(tag);
		boolean inRetrogen = hasOldNames(Nbt.getCompoundOrEmpty(tag, Compat.RETROGEN_TAG));
		if (!inTag && !inRetrogen) {
			return tag;
		}

		CompoundTag renamed = tag.copy();
		renameIn(renamed);
		Nbt.getCompound(renamed, Compat.RETROGEN_TAG).ifPresent(LegacyTags::renameIn);
		return renamed;
	}

	private static boolean hasOldNames(CompoundTag tag) {
		return Compat.keys(tag).stream().anyMatch(key -> key.startsWith(OLD_PREFIX));
	}

	private static void renameIn(CompoundTag tag) {
		for (String key : List.copyOf(Compat.keys(tag))) {
			if (key.startsWith(OLD_PREFIX)) {
				tag.put(NEW_PREFIX + key.substring(OLD_PREFIX.length()), tag.get(key));
				tag.remove(key);
			}
		}
	}
}
