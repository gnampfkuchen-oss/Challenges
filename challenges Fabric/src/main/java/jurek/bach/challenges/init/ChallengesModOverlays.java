/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package jurek.bach.challenges.init;

import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;

import jurek.bach.challenges.client.screens.MainOverlayOverlay;
import jurek.bach.challenges.ChallengesMod;

@Environment(EnvType.CLIENT)
public class ChallengesModOverlays {
	public static void clientLoad() {
		register("main_overlay", MainOverlayOverlay::render);
	}

	private static void register(Identifier identifier, String registryname, HudElement element) {
		HudElementRegistry.attachElementAfter(identifier, Identifier.fromNamespaceAndPath(ChallengesMod.MODID, registryname), element);
	}

	private static void register(String registryname, HudElement element) {
		register(VanillaHudElements.MISC_OVERLAYS, registryname, element);
	}
}