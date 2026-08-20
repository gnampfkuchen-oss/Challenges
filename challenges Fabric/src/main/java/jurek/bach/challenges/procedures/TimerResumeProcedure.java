package jurek.bach.challenges.procedures;

import net.minecraft.world.level.LevelAccessor;

import jurek.bach.challenges.network.ChallengesModVariables;

public class TimerResumeProcedure {
	public static void execute(LevelAccessor world) {
		ChallengesModVariables.MapVariables.get(world).timer_on = true;
		ChallengesModVariables.MapVariables.get(world).markSyncDirty();
	}
}