package jurek.bach.challenge.chests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import jurek.bach.Challenges;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-world state of the "All & Only Chests" challenge: on/off flag, active chest loot table,
 * collected items and completed loot tables. Stored in the world save (never shared between
 * worlds), in contrast to the global {@code config/challenges.json}.
 */
public final class ChestChallengeData extends SavedData {
	public static final SavedDataType<ChestChallengeData> TYPE = new SavedDataType<>(
			Challenges.id("chest_challenge"), ChestChallengeData::new, CODEC(), DataFixTypes.LEVEL);

	public boolean enabled;
	public String targetTable;
	public List<String> collected = new ArrayList<>();
	public List<String> completed = new ArrayList<>();

	public ChestChallengeData() {
	}

	private ChestChallengeData(boolean enabled, String targetTable, List<String> collected, List<String> completed) {
		this.enabled = enabled;
		this.targetTable = targetTable;
		this.collected = new ArrayList<>(collected);
		this.completed = new ArrayList<>(completed);
	}

	/** World-level SavedData: separate for every world save, shared by all its dimensions. */
	public static ChestChallengeData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	private static Codec<ChestChallengeData> CODEC() {
		return RecordCodecBuilder.create(instance -> instance.group(
				Codec.BOOL.optionalFieldOf("enabled", false).forGetter(data -> data.enabled),
				Codec.STRING.optionalFieldOf("targetTable", "").forGetter(
						data -> data.targetTable == null ? "" : data.targetTable),
				Codec.STRING.listOf().optionalFieldOf("collected", List.of()).forGetter(data -> data.collected),
				Codec.STRING.listOf().optionalFieldOf("completed", List.of()).forGetter(data -> data.completed)
		).apply(instance, ChestChallengeData::new));
	}
}
