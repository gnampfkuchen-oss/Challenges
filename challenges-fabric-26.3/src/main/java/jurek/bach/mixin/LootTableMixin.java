package jurek.bach.mixin;

import jurek.bach.challenge.PlacedBlocks;
import jurek.bach.challenge.chests.AllAndOnlyChestsChallenge;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Gate loot rolls according to the active challenge(s):
 * <ul>
 *   <li>{@code All & Only Chests}: only loot from generated structure chests whose loot table is
 *       the current target or already completed (once per chest position). All other sources —
 *       blocks, mobs, fishing, bartering, archaeology, villager trades — drop nothing.</li>
 *   <li>{@code All & Only Mob Drops}: only mob loot from the current target or already completed
 *       mobs, plus loot from player-placed blocks.</li>
 * </ul>
 * Nested loot tables inherit the parent's permission, so no required drop can be lost to a
 * differing parameter set. When both challenges are enabled, the stricter chest rules apply.
 */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
	private static final StackWalker STACK_WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

	@Inject(method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
			at = @At("HEAD"), cancellable = true)
	private void challenges$gateLoot(LootContext context, Consumer<ItemStack> consumer, CallbackInfo ci) {
		boolean chests = AllAndOnlyChestsChallenge.INSTANCE.isEnabled();
		boolean mobs = AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled();
		if ((!chests && !mobs) || isNestedLootRoll()) {
			return;
		}
		ContextKeySet paramSet = ((LootTable) (Object) this).getParamSet();
		if (chests) {
			if (paramSet == LootContextParamSets.CHEST
					&& AllAndOnlyChestsChallenge.INSTANCE.isChestLootAllowed(context)) {
				return;
			}
			ci.cancel();
			return;
		}
		if (paramSet == LootContextParamSets.ENTITY
				|| paramSet == LootContextParamSets.SHEARING
				|| paramSet == LootContextParamSets.GIFT
				|| paramSet == LootContextParamSets.ENTITY_INTERACT) {
			Entity mob = context.getOptional(LootContextParams.THIS_ENTITY);
			if (mob == null) {
				mob = context.getOptional(LootContextParams.TARGET_ENTITY);
			}
			String mobId = mob == null ? null
					: BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
			if (!AllAndOnlyMobDropsChallenge.INSTANCE.isMobLootAllowed(mobId)) {
				ci.cancel();
			}
			return;
		}
		if (paramSet == LootContextParamSets.BLOCK && PlacedBlocks.isBlockDropAllowed()) {
			return;
		}
		ci.cancel();
	}

	/** True when this loot roll is a nested table expanded inside an already approved loot roll. */
	private static boolean isNestedLootRoll() {
		return STACK_WALKER.walk(stream -> stream
				.filter(frame -> frame.getClassName().equals("net.minecraft.world.level.storage.loot.LootTable")
						&& frame.getMethodName().equals("getRandomItemsRaw")
						&& frame.getDescriptor().startsWith("(Lnet/minecraft/world/level/storage/loot/LootContext;"))
				.count() > 1);
	}
}
