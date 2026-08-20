package jurek.bach.challenges.client.screens;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;

import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;

import jurek.bach.challenges.procedures.TimerReturnTimeProcedure;

@Environment(EnvType.CLIENT)
public class MainOverlayOverlay {
	public static void render(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker) {
		int w = guiGraphics.guiWidth();
		int h = guiGraphics.guiHeight();
		Level world = null;
		double x = 0;
		double y = 0;
		double z = 0;
		Player entity = Minecraft.getInstance().player;
		if (entity != null) {
			world = entity.level();
			x = entity.getX();
			y = entity.getY();
			z = entity.getZ();
		}
		if (true) {
			guiGraphics.text(Minecraft.getInstance().font,

					TimerReturnTimeProcedure.execute(world), 0, 1, -1, false);
		}
	}
}