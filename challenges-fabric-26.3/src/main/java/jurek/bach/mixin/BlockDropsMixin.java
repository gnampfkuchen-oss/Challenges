package jurek.bach.mixin;

import jurek.bach.challenge.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gate all block loot rolls and direct block item pops on player placement. */
@Mixin(Block.class)
public abstract class BlockDropsMixin {
	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
			at = @At("HEAD"))
	private static void challenges$beginDrops1(BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
		PlacedBlocks.beginBlockDrops(level, pos);
	}

	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
			at = @At("RETURN"))
	private static void challenges$endDrops1(BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
		PlacedBlocks.endBlockDrops();
	}

	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
			at = @At("HEAD"))
	private static void challenges$beginDrops2(BlockState state, LevelAccessor level, BlockPos pos,
			BlockEntity blockEntity, CallbackInfo ci) {
		PlacedBlocks.beginBlockDrops(level instanceof Level realLevel ? realLevel : null, pos);
	}

	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
			at = @At("RETURN"))
	private static void challenges$endDrops2(BlockState state, LevelAccessor level, BlockPos pos,
			BlockEntity blockEntity, CallbackInfo ci) {
		PlacedBlocks.endBlockDrops();
	}

	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"))
	private static void challenges$beginDrops3(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity,
			Entity entity, ItemStack tool, CallbackInfo ci) {
		PlacedBlocks.beginBlockDrops(level, pos);
	}

	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("RETURN"))
	private static void challenges$endDrops3(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity,
			Entity entity, ItemStack tool, CallbackInfo ci) {
		PlacedBlocks.endBlockDrops();
	}

	@Inject(method = "popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private static void challenges$popResource(Level level, BlockPos pos, ItemStack stack, CallbackInfo ci) {
		if (!PlacedBlocks.canPopResource(level, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "popResourceFromFace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private static void challenges$popResourceFromFace(Level level, BlockPos pos,
			net.minecraft.core.Direction direction, ItemStack stack, CallbackInfo ci) {
		if (!PlacedBlocks.canPopResource(level, pos)) {
			ci.cancel();
		}
	}
}
