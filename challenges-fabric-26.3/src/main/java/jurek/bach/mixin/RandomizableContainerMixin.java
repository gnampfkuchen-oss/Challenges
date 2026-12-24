package jurek.bach.mixin;

import jurek.bach.challenge.ChestLootContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remember the chest/barrel loot table id before vanilla clears it to fill the container. */
@Mixin(RandomizableContainer.class)
public interface RandomizableContainerMixin {
	@Inject(method = "unpackLootTable(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"))
	private void challenges$beginUnpack(Player player, CallbackInfo ci) {
		ResourceKey<LootTable> table = ((RandomizableContainer) this).getLootTable();
		ChestLootContext.push(table == null ? null : table.identifier().toString());
	}

	@Inject(method = "unpackLootTable(Lnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"))
	private void challenges$endUnpack(Player player, CallbackInfo ci) {
		ChestLootContext.pop();
	}
}
