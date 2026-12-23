package jurek.bach.challenge;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import jurek.bach.network.ChallengeMenuPayload;
import jurek.bach.network.ChallengeNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** All commands under {@code /challenges}. Requires operator level 2 (gamemaster). */
public final class ChallengesCommand {
	private static final SuggestionProvider<CommandSourceStack> CHALLENGE_IDS = (context, builder) ->
			SharedSuggestionProvider.suggest(ChallengeRegistry.all().stream().map(Challenge::id), builder);
	private static final SuggestionProvider<CommandSourceStack> MOB_IDS = (context, builder) ->
			SharedSuggestionProvider.suggest(AllAndOnlyMobDropsChallenge.INSTANCE.mobDrops().keySet(), builder);

	private ChallengesCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
			net.minecraft.commands.CommandBuildContext context, Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal("challenges")
				.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
				.executes(cmd -> {
					CommandSourceStack source = cmd.getSource();
					printList(source);
					if (source.isPlayer()) {
						ServerPlayer player = source.getPlayerOrException();
						ServerPlayNetworking.send(player, ChallengeMenuPayload.snapshot(true));
					}
					return 1;
				})
				.then(Commands.literal("list")
						.executes(cmd -> {
							printList(cmd.getSource());
							return 1;
						}))
				.then(Commands.literal("toggle")
						.then(Commands.argument("id", StringArgumentType.word())
								.suggests(CHALLENGE_IDS)
								.executes(cmd -> {
									CommandSourceStack source = cmd.getSource();
									String id = StringArgumentType.getString(cmd, "id");
									return toggle(source, id, !ChallengeRegistry.isEnabled(id));
								})
								.then(Commands.literal("on")
										.executes(cmd -> toggle(cmd.getSource(),
												StringArgumentType.getString(cmd, "id"), true)))
								.then(Commands.literal("off")
										.executes(cmd -> toggle(cmd.getSource(),
												StringArgumentType.getString(cmd, "id"), false)))
								.then(Commands.argument("state", BoolArgumentType.bool())
										.executes(cmd -> {
											String id = StringArgumentType.getString(cmd, "id");
											return toggle(cmd.getSource(), id, BoolArgumentType.getBool(cmd, "state"));
										}))))
				.then(Commands.literal("status")
						.executes(cmd -> {
							cmd.getSource().sendSuccess(
									() -> AllAndOnlyMobDropsChallenge.INSTANCE.statusComponent(), false);
							return 1;
						}))
				.then(Commands.literal("mob")
						.then(Commands.literal("select")
								.then(Commands.argument("mob", StringArgumentType.greedyString())
										.suggests(MOB_IDS)
										.executes(cmd -> {
											CommandSourceStack source = cmd.getSource();
											String input = StringArgumentType.getString(cmd, "mob").trim();
											String mob = input.contains(":") ? input : "minecraft:" + input;
											if (!AllAndOnlyMobDropsChallenge.INSTANCE.isKnownMob(mob)) {
												source.sendFailure(Component.literal("Unbekannter Mob: " + input));
												return 0;
											}
											AllAndOnlyMobDropsChallenge.INSTANCE.selectMob(mob);
											source.sendSuccess(() -> AllAndOnlyMobDropsChallenge.INSTANCE.statusComponent(), false);
											return 1;
										})))
						.then(Commands.literal("skip")
								.executes(cmd -> {
									AllAndOnlyMobDropsChallenge.INSTANCE.skipMob();
									cmd.getSource().sendSuccess(
											() -> AllAndOnlyMobDropsChallenge.INSTANCE.statusComponent(), false);
									return 1;
								}))
						.then(Commands.literal("reset")
								.executes(cmd -> {
									AllAndOnlyMobDropsChallenge.INSTANCE.resetProgress();
									cmd.getSource().sendSuccess(
											() -> Component.literal("Challenge-Fortschritt zurückgesetzt."), false);
									return 1;
								})))
				.then(Commands.literal("reload")
						.executes(cmd -> {
							ChallengeConfig.reload();
							AllAndOnlyMobDropsChallenge.INSTANCE.init(cmd.getSource().getServer());
							ChallengeNetworking.sendState(cmd.getSource().getServer());
							cmd.getSource().sendSuccess(() -> Component.literal("Challenges-Config neu geladen."), false);
							return 1;
						})));
	}

	private static int toggle(CommandSourceStack source, String id, boolean enabled) {
		var optional = ChallengeRegistry.get(id);
		if (optional.isEmpty()) {
			source.sendFailure(Component.literal("Unbekannte Challenge: " + id));
			return 0;
		}
		Challenge challenge = optional.get();
		challenge.setEnabled(enabled);
		ChallengeNetworking.sendState(source.getServer());
		source.sendSuccess(() -> Component.literal("Challenge ")
				.append(challenge.displayName())
				.append(enabled ? " aktiviert." : " deaktiviert."), false);
		return 1;
	}

	private static void printList(CommandSourceStack source) {
		source.sendSuccess(() -> {
			Component message = Component.literal("Challenges:\n");
			for (Challenge challenge : ChallengeRegistry.all()) {
				boolean enabled = challenge.isEnabled();
				Component button = Component.literal(enabled ? "[AN]" : "[AUS]")
						.withStyle(style -> style
								.withColor(enabled ? 0x55FF55 : 0xFF5555)
								.withClickEvent(new ClickEvent.RunCommand(
										"/challenges toggle " + challenge.id() + " " + !enabled))
								.withHoverEvent(new HoverEvent.ShowText(
										Component.literal("Klicken zum Umschalten"))));
				message = message.copy()
						.append(button)
						.append(Component.literal(" " + challenge.displayName().getString()
								+ " (" + challenge.id() + ") — " + challenge.description().getString() + "\n"));
			}
			return message;
		}, false);
	}
}
