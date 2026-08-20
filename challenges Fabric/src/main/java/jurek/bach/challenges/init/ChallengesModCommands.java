/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package jurek.bach.challenges.init;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import jurek.bach.challenges.command.TimerCommandsCommand;

public class ChallengesModCommands {
	public static void load() {
		CommandRegistrationCallback.EVENT.register((dispatcher, commandBuildContext, environment) -> {
			TimerCommandsCommand.register(dispatcher, commandBuildContext, environment);
		});
	}
}