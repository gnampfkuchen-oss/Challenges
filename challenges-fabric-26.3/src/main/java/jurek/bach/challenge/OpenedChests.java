package jurek.bach.challenge;

import com.mojang.serialization.Codec;
import jurek.bach.Challenges;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Remembers generated structure chests whose loot has already been rolled per dimension, so a
 * chest cannot be farmed by breaking and replacing it. Stored in the world save (SavedData) and
 * only used while the "All & Only Chests" challenge is enabled.
 */
public final class OpenedChests {
	private static final Map<ResourceKey<Level>, ChestData> LOADED = new HashMap<>();

	private static final Codec<ChestData> CODEC = Codec.STRING.listOf()
			.fieldOf("chests")
			.xmap(ChestData::new, data -> new ArrayList<>(data.positions))
			.codec();
	private static final SavedDataType<ChestData> TYPE = new SavedDataType<>(
			Challenges.id("opened_chests"), ChestData::new, CODEC, DataFixTypes.LEVEL);

	private OpenedChests() {
	}

	private static ChestData data(ServerLevel level) {
		return LOADED.computeIfAbsent(level.dimension(), key -> level.getDataStorage().computeIfAbsent(TYPE));
	}

	private static String key(BlockPos pos) {
		return pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	/** Marks a generated structure chest as looted; returns false if it was already looted. */
	public static boolean markLooted(ServerLevel level, BlockPos pos) {
		ChestData data = data(level);
		if (data.positions.add(key(pos))) {
			data.setDirty();
			return true;
		}
		return false;
	}

	public static void clear() {
		LOADED.clear();
	}

	private static final class ChestData extends SavedData {
		private final Set<String> positions = new HashSet<>();

		private ChestData() {
		}

		private ChestData(List<String> initial) {
			positions.addAll(initial);
		}
	}
}
