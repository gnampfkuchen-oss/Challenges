package jurek.bach.challenges.procedures;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.level.LevelAccessor;

import jurek.bach.challenges.network.ChallengesModVariables;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber
public class TimerOnTickUpdateProcedure {
	@SubscribeEvent
	public static void onWorldTick(TickEvent.LevelTickEvent event) {
		if (event.phase == TickEvent.Phase.END) {
			execute(event, event.level);
		}
	}

	public static void execute(LevelAccessor world) {
		execute(null, world);
	}

	private static void execute(@Nullable Event event, LevelAccessor world) {
		if (ChallengesModVariables.MapVariables.get(world).timer_on) {
			ChallengesModVariables.MapVariables.get(world).timer_ticks = ChallengesModVariables.MapVariables.get(world).timer_ticks + 1;
			ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			if (ChallengesModVariables.MapVariables.get(world).timer_ticks >= 60) {
				ChallengesModVariables.MapVariables.get(world).timer_ticks = 0;
				ChallengesModVariables.MapVariables.get(world).timer_seconds = ChallengesModVariables.MapVariables.get(world).timer_seconds + 1;
				ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			}
			if (ChallengesModVariables.MapVariables.get(world).timer_seconds >= 60) {
				ChallengesModVariables.MapVariables.get(world).timer_seconds = 0;
				ChallengesModVariables.MapVariables.get(world).timer_minutes = ChallengesModVariables.MapVariables.get(world).timer_minutes + 1;
				ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			}
			if (ChallengesModVariables.MapVariables.get(world).timer_minutes >= 60) {
				ChallengesModVariables.MapVariables.get(world).timer_minutes = 0;
				ChallengesModVariables.MapVariables.get(world).timer_houres = ChallengesModVariables.MapVariables.get(world).timer_houres + 1;
				ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			}
			if (ChallengesModVariables.MapVariables.get(world).timer_houres >= 24) {
				ChallengesModVariables.MapVariables.get(world).timer_houres = 0;
				ChallengesModVariables.MapVariables.get(world).timer_days = ChallengesModVariables.MapVariables.get(world).timer_days + 1;
				ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			}
			if (ChallengesModVariables.MapVariables.get(world).timer_days >= 24) {
				ChallengesModVariables.MapVariables.get(world).timer_days = 0;
				ChallengesModVariables.MapVariables.get(world).timer_years = ChallengesModVariables.MapVariables.get(world).timer_years + 1;
				ChallengesModVariables.MapVariables.get(world).markSyncDirty();
			}
		}
	}
}