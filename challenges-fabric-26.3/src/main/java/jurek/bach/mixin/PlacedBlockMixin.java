package jurek.bach.mixin;

import jurek.bach.challenge.PlacedBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Track blocks successfully placed by players. */
@Mixin(BlockItem.class)
public abstract class PlacedBlockMixin {
	@Inject(method = "placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z",
			at = @At("RETURN"))
	private void challenges$trackPlacement(BlockPlaceContext context, net.minecraft.world.level.block.state.BlockState state,
			CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue()) {
			Level level = context.getLevel();
			if (context.getPlayer() != null) {
				PlacedBlocks.markPlaced(level, context.getClickedPos());
			}
		}
	}
}
