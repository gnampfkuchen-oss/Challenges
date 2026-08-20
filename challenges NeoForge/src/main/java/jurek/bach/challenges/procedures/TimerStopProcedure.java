package jurek.bach.challenges.procedures;

import net.minecraft.world.level.LevelAccessor;

import jurek.bach.challenges.network.ChallengesModVariables;

public class TimerStopProcedure {
	public static void execute(LevelAccessor world) {
		ChallengesModVariables.MapVariables.get(world).timer_on = false;
		ChallengesModVariables.MapVariables.get(world).markSyncDirty();
	}
}