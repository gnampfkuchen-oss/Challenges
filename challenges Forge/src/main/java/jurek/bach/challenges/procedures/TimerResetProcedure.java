package jurek.bach.challenges.procedures;

import net.minecraft.world.level.LevelAccessor;

import jurek.bach.challenges.network.ChallengesModVariables;

public class TimerResetProcedure {
	public static void execute(LevelAccessor world) {
		ChallengesModVariables.MapVariables.get(world).timer_ticks = 0;
		ChallengesModVariables.MapVariables.get(world).timer_seconds = 0;
		ChallengesModVariables.MapVariables.get(world).timer_minutes = 0;
		ChallengesModVariables.MapVariables.get(world).timer_houres = 0;
		ChallengesModVariables.MapVariables.get(world).timer_days = 0;
		ChallengesModVariables.MapVariables.get(world).timer_years = 0;
		ChallengesModVariables.MapVariables.get(world).markSyncDirty();
	}
}