package com.wanderersquests.client.gui;

import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.client.WanderersQuestsClient;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.network.payload.OpenNpcScreenPayload;
import com.wanderersquests.network.payload.QuestActionPayload;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.AdventurerRank;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class NpcContractScreen extends Screen {
	private static final int VISIBLE_CARDS = 3;
	private static final int CARD_HEIGHT = 50;
	private static final int CARD_GAP = 4;

	private final OpenNpcScreenPayload payload;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private int scrollIndex = 0;
	private List<ResourceLocation> displayedQuestIds = List.of();
	private final List<HoveredItemSlot> itemSlots = new ArrayList<>();
	private List<Component> pendingCardTooltip = null;

	private record HoveredItemSlot(int x, int y, ItemStack stack) {
	}

	public NpcContractScreen(OpenNpcScreenPayload payload) {
		super(payload.npcName());
		this.payload = payload;
	}

	public void refreshFromCache() {
		rebuildDisplayedList();
		clampScroll();
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		this.panelWidth = Math.min(356, this.width - 20);
		this.panelHeight = Math.min(232, this.height - 16);
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;

		rebuildDisplayedList();
		clampScroll();

		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		long gameTime = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;

		int cardsTop = this.panelTop + 42;
		int cardWidth = this.panelWidth - (displayedQuestIds.size() > VISIBLE_CARDS ? 28 : 16);
		int cardLeft = this.panelLeft + 8;

		int endIndex = Math.min(displayedQuestIds.size(), scrollIndex + VISIBLE_CARDS);
		for (int idx = scrollIndex; idx < endIndex; idx++) {
			int slotOffset = idx - scrollIndex;
			int cardY = cardsTop + slotOffset * (CARD_HEIGHT + CARD_GAP);
			ResourceLocation questId = displayedQuestIds.get(idx);
			Optional<QuestDefinition> optionalDef = ClientQuestCache.getDefinition(questId);
			if (optionalDef.isEmpty()) {
				continue;
			}

			QuestDefinition def = optionalDef.get();
			Optional<ActiveQuest> activeOpt = playerData.getActiveQuest(questId);

			int btnWidth = 72;
			int btnHeight = 20;
			int btnX = cardLeft + cardWidth - btnWidth - 6;
			int btnY = cardY + (CARD_HEIGHT - btnHeight) / 2;

			if (activeOpt.isPresent() && activeOpt.get().isReadyToTurnIn()) {
				Button turnInBtn = Button.builder(
						Component.translatable("gui.wanderers_quests.button.turn_in").withStyle(ChatFormatting.GOLD),
						btn -> {
							playScrollSound();
							WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.TURN_IN, questId, payload.npcEntityId());
						}
				).bounds(btnX, btnY, btnWidth, btnHeight).build();
				this.addRenderableWidget(turnInBtn);
			} else if (activeOpt.isPresent()) {
				Button inProgressBtn = Button.builder(
						Component.translatable("gui.wanderers_quests.button.in_progress"),
						btn -> {
						}
				).bounds(btnX, btnY, btnWidth, btnHeight).build();
				inProgressBtn.active = false;
				this.addRenderableWidget(inProgressBtn);
			} else {
				Button acceptBtn = Button.builder(
						Component.translatable("gui.wanderers_quests.button.accept"),
						btn -> {
							playScrollSound();
							WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.ACCEPT, questId, payload.npcEntityId());
						}
				).bounds(btnX, btnY, btnWidth, btnHeight).build();

				if (playerData.getRank() < def.minRank()) {
					acceptBtn.active = false;
					AdventurerRank req = AdventurerRank.fromLevel(def.minRank());
					acceptBtn.setTooltip(Tooltip.create(Component.translatable(
							"quest.wanderers_quests.error.rank_too_low",
							req.getLevel(),
							req.getDisplayName(),
							def.getTitle()
					)));
				} else if (playerData.getActiveQuests().size() >= playerData.getAdventurerRank().getMaxActiveQuests()) {
					acceptBtn.active = false;
					acceptBtn.setTooltip(Tooltip.create(Component.translatable(
							"quest.wanderers_quests.error.max_active_reached",
							playerData.getAdventurerRank().getMaxActiveQuests()
					)));
				} else if (playerData.isOnCooldown(questId, gameTime)) {
					acceptBtn.active = false;
					long secs = Math.max(1L, (playerData.getRemainingCooldownTicks(questId, gameTime) + 19L) / 20L);
					acceptBtn.setTooltip(Tooltip.create(Component.translatable(
							"quest.wanderers_quests.error.on_cooldown",
							secs,
							def.getTitle()
					)));
				}

				this.addRenderableWidget(acceptBtn);
			}
		}

		if (displayedQuestIds.size() > VISIBLE_CARDS) {
			int scrollBtnX = this.panelLeft + this.panelWidth - 18;
			Button upBtn = Button.builder(Component.literal("▲"), btn -> {
				if (scrollIndex > 0) {
					scrollIndex--;
					this.rebuildWidgets();
				}
			}).bounds(scrollBtnX, cardsTop, 12, 20).build();
			upBtn.active = scrollIndex > 0;
			this.addRenderableWidget(upBtn);

			Button downBtn = Button.builder(Component.literal("▼"), btn -> {
				if (scrollIndex + VISIBLE_CARDS < displayedQuestIds.size()) {
					scrollIndex++;
					this.rebuildWidgets();
				}
			}).bounds(scrollBtnX, cardsTop + VISIBLE_CARDS * (CARD_HEIGHT + CARD_GAP) - CARD_GAP - 20, 12, 20).build();
			downBtn.active = scrollIndex + VISIBLE_CARDS < displayedQuestIds.size();
			this.addRenderableWidget(downBtn);
		}

		int closeWidth = 84;
		this.addRenderableWidget(Button.builder(
				Component.translatable("gui.wanderers_quests.button.close"),
				btn -> this.onClose()
		).bounds(this.panelLeft + (this.panelWidth - closeWidth) / 2, this.panelTop + this.panelHeight - 23, closeWidth, 18).build());
	}

	private void rebuildDisplayedList() {
		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		boolean allowAny = ModConfig.get().allowTurnInAtAnyNpc;
		Set<ResourceLocation> ordered = new LinkedHashSet<>();

		for (ActiveQuest active : playerData.getActiveQuests()) {
			if (!active.isReadyToTurnIn()) {
				continue;
			}
			Optional<QuestDefinition> def = ClientQuestCache.getDefinition(active.getQuestId());
			if (def.isPresent() && (allowAny || def.get().matchesNpcArchetype(payload.archetype()))) {
				ordered.add(active.getQuestId());
			}
		}

		ordered.addAll(payload.offeredQuestIds());
		this.displayedQuestIds = List.copyOf(ordered);
	}

	private void clampScroll() {
		int maxScroll = Math.max(0, displayedQuestIds.size() - VISIBLE_CARDS);
		if (scrollIndex > maxScroll) {
			scrollIndex = maxScroll;
		}
		if (scrollIndex < 0) {
			scrollIndex = 0;
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (displayedQuestIds.size() > VISIBLE_CARDS) {
			int prev = scrollIndex;
			if (scrollY < 0) {
				scrollIndex++;
			} else if (scrollY > 0) {
				scrollIndex--;
			}
			clampScroll();
			if (prev != scrollIndex) {
				this.rebuildWidgets();
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// 1. Blur 3D world once and draw vanilla dark gradient veil
		super.renderBackground(graphics, mouseX, mouseY, partialTick);

		// 2. Draw crisp custom panel, header, cards, text, and reward item icons AFTER blur
		this.itemSlots.clear();
		this.pendingCardTooltip = null;

		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xEC12151C);
		graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, 0xFFD4A037);
		graphics.fill(panelLeft + 2, panelTop + 37, panelLeft + panelWidth - 2, panelTop + 38, 0x66D4A037);

		renderHeader(graphics);
		renderCards(graphics, mouseX, mouseY);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Calls renderBackground(...) once, then renders all widget buttons crisp on top
		super.render(graphics, mouseX, mouseY, partialTick);

		// 3. Render floating tooltips last so they appear above both cards and buttons
		boolean renderedItemTooltip = false;
		for (HoveredItemSlot slot : itemSlots) {
			if (mouseX >= slot.x() && mouseX < slot.x() + 16 && mouseY >= slot.y() && mouseY < slot.y() + 16) {
				graphics.renderTooltip(this.font, slot.stack(), mouseX, mouseY);
				renderedItemTooltip = true;
				break;
			}
		}

		if (!renderedItemTooltip && pendingCardTooltip != null) {
			graphics.renderComponentTooltip(this.font, pendingCardTooltip, mouseX, mouseY);
		}
	}

	private void renderHeader(GuiGraphics graphics) {
		NpcArchetype archetype = NpcArchetype.fromIdOrDefault(payload.archetype());
		PlayerQuestData data = ClientQuestCache.getPlayerData();
		AdventurerRank rank = data.getAdventurerRank();

		graphics.drawString(this.font, payload.npcName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				panelLeft + 8, panelTop + 7, 0xFFFFAA00, true);
		graphics.drawString(this.font, archetype.getTitleDisplayName().withStyle(ChatFormatting.GRAY),
				panelLeft + 8, panelTop + 19, 0xFFB8B8B8, false);

		int barWidth = 136;
		int barX = panelLeft + panelWidth - barWidth - 8;
		Component rankHeader = Component.translatable(
				"gui.wanderers_quests.header.rank_and_active",
				rank.getLevel(),
				rank.getDisplayName(),
				data.getActiveQuests().size(),
				rank.getMaxActiveQuests()
		);
		graphics.drawString(this.font, rankHeader, barX, panelTop + 7, 0xFFEAEAEA, false);

		int barY = panelTop + 20;
		int barHeight = 11;
		graphics.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF232834);
		graphics.renderOutline(barX, barY, barWidth, barHeight, 0xFF566074);

		Optional<AdventurerRank> nextOpt = rank.getNextRank();
		float progress;
		Component barLabel;
		if (nextOpt.isPresent()) {
			int curMin = rank.getMinReputation();
			int nextMin = nextOpt.get().getMinReputation();
			int span = Math.max(1, nextMin - curMin);
			progress = Math.max(0.0F, Math.min(1.0F, (data.getReputation() - curMin) / (float) span));
			barLabel = Component.translatable("gui.wanderers_quests.rep_bar.progress", data.getReputation(), nextMin);
		} else {
			progress = 1.0F;
			barLabel = Component.translatable("gui.wanderers_quests.rep_bar.max", data.getReputation());
		}

		int fillWidth = Math.round((barWidth - 2) * progress);
		if (fillWidth > 0) {
			graphics.fill(barX + 1, barY + 1, barX + 1 + fillWidth, barY + barHeight - 1, 0xFFD49B2A);
		}
		graphics.drawCenteredString(this.font, barLabel, barX + barWidth / 2, barY + 2, 0xFFFFFFFF);
	}

	private void renderCards(GuiGraphics graphics, int mouseX, int mouseY) {
		int cardsTop = this.panelTop + 42;
		if (displayedQuestIds.isEmpty()) {
			graphics.drawCenteredString(
					this.font,
					Component.translatable("gui.wanderers_quests.npc.no_contracts").withStyle(ChatFormatting.GRAY),
					panelLeft + panelWidth / 2,
					panelTop + panelHeight / 2 - 6,
					0xFFAAAAAA
			);
			return;
		}

		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		int cardWidth = this.panelWidth - (displayedQuestIds.size() > VISIBLE_CARDS ? 28 : 16);
		int cardLeft = this.panelLeft + 8;
		int maxTextWidth = cardWidth - 88;

		int endIndex = Math.min(displayedQuestIds.size(), scrollIndex + VISIBLE_CARDS);
		for (int idx = scrollIndex; idx < endIndex; idx++) {
			int slotOffset = idx - scrollIndex;
			int cardY = cardsTop + slotOffset * (CARD_HEIGHT + CARD_GAP);
			ResourceLocation questId = displayedQuestIds.get(idx);
			Optional<QuestDefinition> optionalDef = ClientQuestCache.getDefinition(questId);
			if (optionalDef.isEmpty()) {
				continue;
			}

			QuestDefinition def = optionalDef.get();
			Optional<ActiveQuest> activeOpt = playerData.getActiveQuest(questId);
			int rarityRgb = 0xFF000000 | def.rarity().getColorHex();

			graphics.fill(cardLeft, cardY, cardLeft + cardWidth, cardY + CARD_HEIGHT, 0xD81B202B);
			graphics.renderOutline(cardLeft, cardY, cardWidth, CARD_HEIGHT, rarityRgb);
			graphics.fill(cardLeft + 1, cardY + 1, cardLeft + 4, cardY + CARD_HEIGHT - 1, rarityRgb);

			// Row 1: Title + [Rarity]
			Component titleLine = Component.translatable(
					"gui.wanderers_quests.card.title_with_rarity",
					def.getColoredTitle(),
					def.rarity().getDisplayName()
			);
			drawClippedComponent(graphics, titleLine, cardLeft + 8, cardY + 5, maxTextWidth, 0xFFFFFFFF);

			// Row 2: First Objective
			if (!def.objectives().isEmpty()) {
				QuestObjective firstObj = def.objectives().get(0);
				Component objText = activeOpt.isPresent()
						? QuestTextFormatter.formatObjectiveProgress(firstObj, activeOpt.get().getProgress(0))
						: QuestTextFormatter.formatObjectiveOffer(firstObj);
				int objColor = (activeOpt.isPresent() && activeOpt.get().isReadyToTurnIn()) ? 0xFF55FF55 : 0xFFD0D4DC;
				drawClippedComponent(graphics, objText, cardLeft + 8, cardY + 18, maxTextWidth, objColor);
			}

			// Row 3: Rewards (+XP, +Rep, Item icons)
			Component rewardStats = Component.translatable(
					"gui.wanderers_quests.card.rewards_stats",
					def.rewards().xp(),
					def.rewards().reputation()
			);
			graphics.drawString(this.font, rewardStats, cardLeft + 8, cardY + 34, 0xFF8CE88C, false);

			int iconX = cardLeft + 12 + this.font.width(rewardStats);
			int iconY = cardY + 30;
			for (QuestReward.RewardItem rewardItem : def.rewards().items()) {
				List<ItemStack> stacks = rewardItem.createItemStacks();
				if (stacks.isEmpty()) {
					continue;
				}
				// Display combined count badge on a single icon slot per RewardItem
				ItemStack preview = stacks.get(0).copy();
				if (iconX + 16 > cardLeft + cardWidth - 82) {
					break;
				}
				graphics.renderItem(preview, iconX, iconY);
				String countStr = rewardItem.count() > 1 ? String.valueOf(rewardItem.count()) : null;
				graphics.renderItemDecorations(this.font, preview, iconX, iconY, countStr);
				itemSlots.add(new HoveredItemSlot(iconX, iconY, preview));
				iconX += 18;
			}

			// Record description tooltip when hovering over card title area (drawn in render() above widgets)
			if (mouseX >= cardLeft + 6 && mouseX <= cardLeft + maxTextWidth
					&& mouseY >= cardY + 3 && mouseY <= cardY + 16) {
				List<Component> tip = new ArrayList<>();
				tip.add(def.getColoredTitle());
				tip.add(def.getDescription().withStyle(ChatFormatting.GRAY));
				for (int o = 0; o < def.objectives().size(); o++) {
					QuestObjective obj = def.objectives().get(o);
					Component line = activeOpt.isPresent()
							? QuestTextFormatter.formatObjectiveProgress(obj, activeOpt.get().getProgress(o))
							: QuestTextFormatter.formatObjectiveOffer(obj);
					tip.add(line.copy().withStyle(ChatFormatting.AQUA));
				}
				this.pendingCardTooltip = tip;
			}
		}
	}

	private void drawClippedComponent(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
		if (this.font.width(text) <= maxWidth) {
			graphics.drawString(this.font, text, x, y, color, false);
		} else {
			String clipped = this.font.plainSubstrByWidth(text.getString(), Math.max(10, maxWidth - 8)) + "...";
			graphics.drawString(this.font, clipped, x, y, color, false);
		}
	}

	private static void playScrollSound() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.15F);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
