package jurek.bach.client.mixin;

import jurek.bach.client.ChestLootOverlay;
import jurek.bach.client.MobDropsOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draw the challenge progress overlays in the top-right corner of the HUD. */
@Mixin(Hud.class)
public abstract class HudOverlayMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
			at = @At("TAIL"))
	private void challenges$drawOverlay(GuiGraphicsExtractor extractor, DeltaTracker deltaTracker, CallbackInfo ci) {
		int y = MobDropsOverlay.render(extractor);
		ChestLootOverlay.render(extractor, y);
	}
}
