package jurek.bach.challenge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jurek.bach.Challenges;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;

/** JSON config stored in {@code config/challenges.json}. */
public final class ChallengeConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static JsonObject root = new JsonObject();
	private static Path file;

	private ChallengeConfig() {
	}

	public static void load() {
		file = FabricLoader.getInstance().getConfigDir().resolve("challenges.json");
		root = new JsonObject();
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (parsed.isJsonObject()) {
					root = parsed.getAsJsonObject();
				}
			} catch (Exception e) {
				Challenges.LOGGER.error("Could not read {}: {}", file, e.toString());
			}
		}
		JsonObject enabled = section("enabled");
		for (Challenge challenge : ChallengeRegistry.all()) {
			if (!enabled.has(challenge.id())) {
				enabled.addProperty(challenge.id(), false);
			}
		}
		save();
	}

	public static void save() {
		if (file == null) {
			return;
		}
		try {
			Path parent = file.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (Writer writer = Files.newBufferedWriter(file)) {
				GSON.toJson(root, writer);
			}
		} catch (Exception e) {
			Challenges.LOGGER.error("Could not write {}: {}", file, e.toString());
		}
	}

	public static void reload() {
		load();
	}

	private static JsonObject section(String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonObject()) {
			JsonObject created = new JsonObject();
			root.add(name, created);
			return created;
		}
		return element.getAsJsonObject();
	}

	public static boolean isEnabled(String challengeId) {
		JsonElement value = section("enabled").get(challengeId);
		return value != null && value.isJsonPrimitive() && value.getAsBoolean();
	}

	public static void setEnabled(String challengeId, boolean enabled) {
		section("enabled").addProperty(challengeId, enabled);
		save();
	}

	/** Read a challenge-specific section of the config. */
	public static <T> T read(String sectionName, Type type, T fallback) {
		JsonElement element = root.get(sectionName);
		if (element == null || element.isJsonNull()) {
			return fallback;
		}
		try {
			T value = GSON.fromJson(element, type);
			return value != null ? value : fallback;
		} catch (Exception e) {
			Challenges.LOGGER.warn("Invalid config section '{}': {}", sectionName, e.toString());
			return fallback;
		}
	}

	/** Replace a challenge-specific section of the config. */
	public static void write(String sectionName, Object value) {
		root.add(sectionName, GSON.toJsonTree(value));
		save();
	}
}
