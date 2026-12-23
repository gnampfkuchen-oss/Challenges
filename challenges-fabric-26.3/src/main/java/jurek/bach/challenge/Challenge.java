package jurek.bach.challenge;

import net.minecraft.network.chat.Component;

/**
 * Contract for every challenge. Challenges are registered in {@link ChallengeRegistry},
 * their on/off state is persisted in {@link ChallengeConfig}, and hooks only act while
 * {@link #isEnabled()} is true.
 */
public interface Challenge {
	/** Stable lowercase id used in config and commands. */
	String id();

	/** Name shown in the menu and in command output. */
	Component displayName();

	/** Short explanation shown in the menu. */
	Component description();

	/** Menu category for grouping. */
	default String category() {
		return "Allgemein";
	}

	default boolean isEnabled() {
		return ChallengeConfig.isEnabled(id());
	}

	default void setEnabled(boolean enabled) {
		ChallengeConfig.setEnabled(id(), enabled);
		if (enabled) {
			onEnable();
		} else {
			onDisable();
		}
	}

	default void onEnable() {
	}

	default void onDisable() {
	}
}
