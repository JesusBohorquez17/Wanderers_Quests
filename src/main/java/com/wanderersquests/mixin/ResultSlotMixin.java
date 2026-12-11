package com.wanderersquests.mixin;

import com.wanderersquests.progression.QuestEventListeners;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
	@Shadow
	@Final
	private Player player;

	@Shadow
	private int removeCount;

	/**
	 * Captures both normal-click crafts and Shift+Click (quickMoveStack / onQuickCraft) batch crafts
	 * right before vanilla resets {@code removeCount} to 0. Runs strictly server-side with zero
	 * per-tick inventory polling and zero double-counting.
	 */
	@Inject(method = "checkTakeAchievements", at = @At("HEAD"))
	private void wanderersQuests$onItemCrafted(ItemStack stack, CallbackInfo ci) {
		if (this.removeCount > 0 && !stack.isEmpty() && this.player instanceof ServerPlayer serverPlayer) {
			QuestEventListeners.onItemCrafted(serverPlayer, stack, this.removeCount);
		}
	}
}
