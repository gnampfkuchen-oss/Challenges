package jurek.bach.mixin;

import jurek.bach.challenge.PlacedBlocks;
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
 * Allow only mob loot from the current target or already completed mobs, plus loot from
 * player-placed blocks. Nested loot tables (e.g. {@code minecraft:gameplay/fishing/fish}
 * referenced by guardian loot tables) inherit the parent's permission, so no required drop
 * can be lost to a differing parameter set. Chests, fishing rods, bartering, archaeology,
 * villager trades, etc. drop nothing.
 */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
	private static final StackWalker STACK_WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

	@Inject(method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
			at = @At("HEAD"), cancellable = true)
	private void challenges$gateLoot(LootContext context, Consumer<ItemStack> consumer, CallbackInfo ci) {
		if (!AllAndOnlyMobDropsChallenge.INSTANCE.isEnabled() || isNestedLootRoll()) {
			return;
		}
		ContextKeySet paramSet = ((LootTable) (Object) this).getParamSet();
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
