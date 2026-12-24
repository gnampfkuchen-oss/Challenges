package jurek.bach.mixin;

import jurek.bach.challenge.PlacedBlocks;
import jurek.bach.challenge.chests.AllAndOnlyChestsChallenge;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gate direct entity item spawns to allowed mobs (target/completed) and player-placed block drops. */
@Mixin(Entity.class)
public abstract class EntityDropMixin {
	@Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/entity/item/ItemEntity;",
			at = @At("HEAD"), cancellable = true)
	private void challenges$gateEntityDrops(ServerLevel level, ItemStack stack, Vec3 pos,
			CallbackInfoReturnable<ItemEntity> cir) {
		if (!AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled()) {
			return;
		}
		if ((Object) this instanceof Player) {
			// Dropping/throwing items from the player's own inventory is not new loot.
			return;
		}
		if (AllAndOnlyChestsChallenge.INSTANCE.isEnabled()) {
			// Structure chests fill their container directly; no mob or entity may spawn items.
			cir.setReturnValue(null);
			return;
		}
		if ((Object) this instanceof LivingEntity living) {
			String mobId = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).toString();
			if (!AllAndOnlyMobDropsChallenge.INSTANCE.isMobLootAllowed(mobId)) {
				cir.setReturnValue(null);
			}
			return;
		}
		// Non-living entities (minecarts, item frames, fishing bobbers, etc.) may only
		// spawn items as part of a player-placed block's dropResources call.
		if (!PlacedBlocks.isBlockDropAllowed()) {
			cir.setReturnValue(null);
		}
	}
}
