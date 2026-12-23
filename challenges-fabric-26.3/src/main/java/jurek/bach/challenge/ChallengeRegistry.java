package jurek.bach.challenge;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registry of all challenges, keeping insertion order for menus and command output. */
public final class ChallengeRegistry {
	private static final Map<String, Challenge> CHALLENGES = new LinkedHashMap<>();

	private ChallengeRegistry() {
	}

	public static void register(Challenge challenge) {
		Challenge previous = CHALLENGES.putIfAbsent(challenge.id(), challenge);
		if (previous != null) {
			throw new IllegalStateException("Duplicate challenge id: " + challenge.id());
		}
	}

	public static Collection<Challenge> all() {
		return Collections.unmodifiableCollection(CHALLENGES.values());
	}

	public static Optional<Challenge> get(String id) {
		return Optional.ofNullable(CHALLENGES.get(id));
	}

	public static boolean isEnabled(String id) {
		Challenge challenge = CHALLENGES.get(id);
		return challenge != null && challenge.isEnabled();
	}
}
