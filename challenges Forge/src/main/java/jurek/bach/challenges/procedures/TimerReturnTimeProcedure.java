package jurek.bach.challenges.procedures;

import net.minecraft.world.level.LevelAccessor;

import jurek.bach.challenges.network.ChallengesModVariables;

public class TimerReturnTimeProcedure {
	public static String execute(LevelAccessor world) {
		if (ChallengesModVariables.MapVariables.get(world).timer_years > 0) {
			return "Years: " + ChallengesModVariables.MapVariables.get(world).timer_years + " Days: " + ChallengesModVariables.MapVariables.get(world).timer_days + " Houres: " + ChallengesModVariables.MapVariables.get(world).timer_houres
					+ " Minutes: " + ChallengesModVariables.MapVariables.get(world).timer_minutes + " Seconds: " + ChallengesModVariables.MapVariables.get(world).timer_seconds;
		} else if (ChallengesModVariables.MapVariables.get(world).timer_days > 0) {
			return " Days: " + ChallengesModVariables.MapVariables.get(world).timer_days + " Houres: " + ChallengesModVariables.MapVariables.get(world).timer_houres + " Minutes: " + ChallengesModVariables.MapVariables.get(world).timer_minutes
					+ " Seconds: " + ChallengesModVariables.MapVariables.get(world).timer_seconds;
		} else if (ChallengesModVariables.MapVariables.get(world).timer_houres > 0) {
			return " Houres: " + ChallengesModVariables.MapVariables.get(world).timer_houres + " Minutes: " + ChallengesModVariables.MapVariables.get(world).timer_minutes + " Seconds: " + ChallengesModVariables.MapVariables.get(world).timer_seconds;
		} else if (ChallengesModVariables.MapVariables.get(world).timer_minutes > 0) {
			return " Minutes: " + ChallengesModVariables.MapVariables.get(world).timer_minutes + " Seconds: " + ChallengesModVariables.MapVariables.get(world).timer_seconds;
		}
		return " Seconds: " + ChallengesModVariables.MapVariables.get(world).timer_seconds;
	}
}