package jurek.bach.challenge;

import com.mojang.serialization.Codec;
import jurek.bach.Challenges;
import jurek.bach.challenge.chests.AllAndOnlyChestsChallenge;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Remembers blocks placed by players per dimension so they can drop exactly once when broken.
 * The data lives in the world save (SavedData) and is only used while the challenge is enabled.
 */
public final class PlacedBlocks {
	private static final Map<ResourceKey<Level>, PlacedData> LOADED = new HashMap<>();
	/** Stack of decisions for nested Block.dropResources calls; empty when outside such a call. */
	private static final ThreadLocal<Deque<Boolean>> BLOCK_DROP_ALLOWED = new ThreadLocal<>();

	private static final Codec<PlacedData> CODEC = Codec.STRING.listOf()
			.fieldOf("blocks")
			.xmap(PlacedData::new, data -> new ArrayList<>(data.positions))
			.codec();
	private static final SavedDataType<PlacedData> TYPE = new SavedDataType<>(
			Challenges.id("placed_blocks"), PlacedData::new, CODEC, DataFixTypes.LEVEL);

	private PlacedBlocks() {
	}

	private static PlacedData data(ServerLevel level) {
		return LOADED.computeIfAbsent(level.dimension(), key -> level.getDataStorage().computeIfAbsent(TYPE));
	}

	private static String key(BlockPos pos) {
		return pos.getX() + "," + pos.getY() + "," + pos.getZ();
	}

	/** Called by the placement mixin when a player successfully places a block. */
	public static void markPlaced(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		PlacedData data = data(serverLevel);
		if (data.positions.add(key(pos))) {
			data.setDirty();
		}
	}

	/**
	 * Called at the start of Block.dropResources: consumes the placed-block entry for this position
	 * so the block drops exactly once and stores the decision for nested loot/popResource calls.
	 */
	public static void beginBlockDrops(Level level, BlockPos pos) {
		boolean allowed;
		if (AllAndOnlyChestsChallenge.INSTANCE.isEnabled()) {
			allowed = false;
		} else if (!AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled()) {
			allowed = true;
		} else {
			allowed = level instanceof ServerLevel serverLevel && consumePlaced(serverLevel, pos);
		}
		Deque<Boolean> scope = BLOCK_DROP_ALLOWED.get();
		if (scope == null) {
			scope = new ArrayDeque<>();
			BLOCK_DROP_ALLOWED.set(scope);
		}
		scope.push(allowed);
	}

	private static boolean consumePlaced(ServerLevel level, BlockPos pos) {
		PlacedData data = data(level);
		if (data.positions.remove(key(pos))) {
			data.setDirty();
			return true;
		}
		return false;
	}

	/** Whether block loot rolls inside the current dropResources call may produce items. */
	public static boolean isBlockDropAllowed() {
		if (AllAndOnlyChestsChallenge.INSTANCE.isEnabled()) {
			return false;
		}
		if (!AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled()) {
			return true;
		}
		Deque<Boolean> scope = BLOCK_DROP_ALLOWED.get();
		return scope != null && !scope.isEmpty() && Boolean.TRUE.equals(scope.peek());
	}

	/**
	 * Used for direct Block.popResource calls outside of dropResources: one-shot check of the
	 * placed-block set for that position.
	 */
	public static boolean canPopResource(Level level, BlockPos pos) {
		if (AllAndOnlyChestsChallenge.INSTANCE.isEnabled()) {
			return false;
		}
		if (!AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled()) {
			return true;
		}
		Deque<Boolean> scope = BLOCK_DROP_ALLOWED.get();
		if (scope != null && !scope.isEmpty()) {
			return Boolean.TRUE.equals(scope.peek());
		}
		return level instanceof ServerLevel serverLevel && consumePlaced(serverLevel, pos);
	}

	public static void endBlockDrops() {
		Deque<Boolean> scope = BLOCK_DROP_ALLOWED.get();
		if (scope != null) {
			if (!scope.isEmpty()) {
				scope.pop();
			}
			if (scope.isEmpty()) {
				BLOCK_DROP_ALLOWED.remove();
			}
		}
	}

	public static void clear() {
		LOADED.clear();
		BLOCK_DROP_ALLOWED.remove();
	}

	public static int count(ServerLevel level) {
		return data(level).positions.size();
	}

	private static final class PlacedData extends SavedData {
		private final Set<String> positions = new HashSet<>();

		private PlacedData() {
		}

		private PlacedData(List<String> initial) {
			positions.addAll(initial);
		}
	}
}
