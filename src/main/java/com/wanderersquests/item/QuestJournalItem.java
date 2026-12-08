package com.wanderersquests.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
//? if >=1.21.2 {
/*import net.minecraft.world.InteractionResult;*/
//?} else {
import net.minecraft.world.InteractionResultHolder;
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
//? if >=1.21.5 {
/*import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;*/
//?} else {
import java.util.List;
//?}
import net.minecraft.world.level.Level;

import java.util.Objects;

public class QuestJournalItem extends Item {
	private static Runnable clientOpenScreenHandler = () -> {
	};

	public QuestJournalItem(Properties properties) {
		super(properties);
	}

	public static void setClientOpenScreenHandler(Runnable handler) {
		clientOpenScreenHandler = Objects.requireNonNull(handler, "clientOpenScreenHandler");
	}

	//? if >=1.21.2 {
	/*@Override
	public InteractionResult use(Level level, Player player, InteractionHand usedHand) {
		player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.85F, 1.05F);
		if (level.isClientSide()) {
			clientOpenScreenHandler.run();
		}
		return InteractionResult.SUCCESS;
	}*/
	//?} else {
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
		ItemStack stack = player.getItemInHand(usedHand);
		player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.85F, 1.05F);
		if (level.isClientSide()) {
			clientOpenScreenHandler.run();
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}
	//?}

	//? if >=1.21.5 {
	/*@SuppressWarnings("deprecation")
	@Override
	public void appendHoverText(
			ItemStack stack,
			TooltipContext context,
			TooltipDisplay tooltipDisplay,
			Consumer<Component> tooltipAdder,
			TooltipFlag tooltipFlag
	) {
		tooltipAdder.accept(createTooltipLine());
	}*/
	//?} else {
	@Override
	public void appendHoverText(
			ItemStack stack,
			TooltipContext context,
			List<Component> tooltipComponents,
			TooltipFlag tooltipFlag
	) {
		tooltipComponents.add(createTooltipLine());
	}
	//?}

	private static Component createTooltipLine() {
		return Component.translatable("item.wanderers_quests.quest_journal.tooltip")
				.withStyle(ChatFormatting.GRAY);
	}
}
