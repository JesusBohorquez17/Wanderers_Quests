package com.wanderersquests.client.gui;

import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.client.KeyBindings;
import com.wanderersquests.client.WanderersQuestsClient;
import com.wanderersquests.network.payload.QuestActionPayload;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.AdventurerRank;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class QuestJournalScreen extends Screen {
	private static final int ACTIVE_VISIBLE_CARDS = 3;
	private static final int ACTIVE_CARD_HEIGHT = 50;
	private static final int ACTIVE_CARD_GAP = 4;

	private static final int HISTORY_VISIBLE_ROWS = 5;
	private static final int HISTORY_ROW_HEIGHT = 27;
	private static final int HISTORY_ROW_GAP = 3;

	public enum Tab {
		ACTIVE,
		HISTORY,
		RANK
	}

	private Tab currentTab = Tab.ACTIVE;
	private int scrollIndex = 0;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private List<Component> pendingCardTooltip = null;

	public QuestJournalScreen() {
		super(Component.translatable("gui.wanderers_quests.journal.title"));
	}

	public void refreshFromCache() {
		clampScroll();
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		this.panelWidth = Math.min(356, this.width - 20);
		this.panelHeight = Math.min(234, this.height - 16);
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;

		clampScroll();
		PlayerQuestData data = ClientQuestCache.getPlayerData();

		// 3 Top Tab Buttons
		int tabY = this.panelTop + 22;
		int tabGap = 4;
		int tabWidth = (this.panelWidth - 16 - tabGap * 2) / 3;

		Button activeTabBtn = Button.builder(
				Component.translatable(
						"gui.wanderers_quests.journal.tab.active",
						data.getActiveQuests().size(),
						data.getAdventurerRank().getMaxActiveQuests()
				),
				btn -> switchTab(Tab.ACTIVE)
		).bounds(this.panelLeft + 8, tabY, tabWidth, 18).build();
		activeTabBtn.active = currentTab != Tab.ACTIVE;
		this.addRenderableWidget(activeTabBtn);

		Button historyTabBtn = Button.builder(
				Component.translatable("gui.wanderers_quests.journal.tab.history"),
				btn -> switchTab(Tab.HISTORY)
		).bounds(this.panelLeft + 8 + tabWidth + tabGap, tabY, tabWidth, 18).build();
		historyTabBtn.active = currentTab != Tab.HISTORY;
		this.addRenderableWidget(historyTabBtn);

		Button rankTabBtn = Button.builder(
				Component.translatable("gui.wanderers_quests.journal.tab.rank"),
				btn -> switchTab(Tab.RANK)
		).bounds(this.panelLeft + 8 + (tabWidth + tabGap) * 2, tabY, tabWidth, 18).build();
		rankTabBtn.active = currentTab != Tab.RANK;
		this.addRenderableWidget(rankTabBtn);

		if (currentTab == Tab.ACTIVE) {
			initActiveTabWidgets(data);
		} else if (currentTab == Tab.HISTORY) {
			initHistoryTabWidgets(data);
		}

		int closeWidth = 84;
		this.addRenderableWidget(Button.builder(
				Component.translatable("gui.wanderers_quests.button.close"),
				btn -> this.onClose()
		).bounds(this.panelLeft + (this.panelWidth - closeWidth) / 2, this.panelTop + this.panelHeight - 22, closeWidth, 18).build());
	}

	private void switchTab(Tab nextTab) {
		if (this.currentTab != nextTab) {
			this.currentTab = nextTab;
			this.scrollIndex = 0;
			playPageSound();
			this.rebuildWidgets();
		}
	}

	private void initActiveTabWidgets(PlayerQuestData data) {
		List<ActiveQuest> activeList = data.getActiveQuests();
		int contentTop = this.panelTop + 45;
		int cardWidth = this.panelWidth - (activeList.size() > ACTIVE_VISIBLE_CARDS ? 28 : 16);
		int cardLeft = this.panelLeft + 8;

		int endIndex = Math.min(activeList.size(), scrollIndex + ACTIVE_VISIBLE_CARDS);
		for (int idx = scrollIndex; idx < endIndex; idx++) {
			int slotOffset = idx - scrollIndex;
			int cardY = contentTop + slotOffset * (ACTIVE_CARD_HEIGHT + ACTIVE_CARD_GAP);
			ActiveQuest active = activeList.get(idx);
			ResourceLocation questId = active.getQuestId();

			boolean isPinned = data.getPinnedQuestId().isPresent() && data.getPinnedQuestId().get().equals(questId);
			int btnWidth = 76;
			int btnX = cardLeft + cardWidth - btnWidth - 5;

			Button pinBtn = Button.builder(
					Component.translatable(isPinned
							? "gui.wanderers_quests.button.unpin"
							: "gui.wanderers_quests.button.pin"),
					btn -> {
						playPageSound();
						WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.PIN, questId, -1);
					}
			).bounds(btnX, cardY + 5, btnWidth, 18).build();
			this.addRenderableWidget(pinBtn);

			Button abandonBtn = Button.builder(
					Component.translatable("gui.wanderers_quests.button.abandon").withStyle(ChatFormatting.RED),
					btn -> {
						playPageSound();
						WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.ABANDON, questId, -1);
					}
			).bounds(btnX, cardY + 26, btnWidth, 18).build();
			this.addRenderableWidget(abandonBtn);
		}

		if (activeList.size() > ACTIVE_VISIBLE_CARDS) {
			addScrollButtons(contentTop, ACTIVE_VISIBLE_CARDS * (ACTIVE_CARD_HEIGHT + ACTIVE_CARD_GAP) - ACTIVE_CARD_GAP,
					activeList.size(), ACTIVE_VISIBLE_CARDS);
		}
	}

	private void initHistoryTabWidgets(PlayerQuestData data) {
		int totalRows = data.getCompletedCounts().size();
		if (totalRows > HISTORY_VISIBLE_ROWS) {
			int contentTop = this.panelTop + 59;
			addScrollButtons(contentTop, HISTORY_VISIBLE_ROWS * (HISTORY_ROW_HEIGHT + HISTORY_ROW_GAP) - HISTORY_ROW_GAP,
					totalRows, HISTORY_VISIBLE_ROWS);
		}
	}

	private void addScrollButtons(int topY, int totalHeight, int totalItems, int pageSize) {
		int scrollBtnX = this.panelLeft + this.panelWidth - 18;
		Button upBtn = Button.builder(Component.literal("▲"), btn -> {
			if (scrollIndex > 0) {
				scrollIndex--;
				this.rebuildWidgets();
			}
		}).bounds(scrollBtnX, topY, 12, 20).build();
		upBtn.active = scrollIndex > 0;
		this.addRenderableWidget(upBtn);

		Button downBtn = Button.builder(Component.literal("▼"), btn -> {
			if (scrollIndex + pageSize < totalItems) {
				scrollIndex++;
				this.rebuildWidgets();
			}
		}).bounds(scrollBtnX, topY + totalHeight - 20, 12, 20).build();
		downBtn.active = scrollIndex + pageSize < totalItems;
		this.addRenderableWidget(downBtn);
	}

	private void clampScroll() {
		PlayerQuestData data = ClientQuestCache.getPlayerData();
		int maxScroll = switch (currentTab) {
			case ACTIVE -> Math.max(0, data.getActiveQuests().size() - ACTIVE_VISIBLE_CARDS);
			case HISTORY -> Math.max(0, data.getCompletedCounts().size() - HISTORY_VISIBLE_ROWS);
			case RANK -> 0;
		};
		if (scrollIndex > maxScroll) {
			scrollIndex = maxScroll;
		}
		if (scrollIndex < 0) {
			scrollIndex = 0;
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (currentTab == Tab.ACTIVE || currentTab == Tab.HISTORY) {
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
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (KeyBindings.getOpenJournalKey() != null && KeyBindings.getOpenJournalKey().matches(keyCode, scanCode)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// 1. Blur 3D world once and draw vanilla dark gradient veil
		super.renderBackground(graphics, mouseX, mouseY, partialTick);

		// 2. Draw crisp journal panel, header, active tab content, and progress bars AFTER blur
		this.pendingCardTooltip = null;

		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xEC13161E);
		graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, 0xFFD4A037);
		graphics.drawCenteredString(
				this.font,
				this.title.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				panelLeft + panelWidth / 2,
				panelTop + 7,
				0xFFFFAA00
		);
		graphics.fill(panelLeft + 2, panelTop + 42, panelLeft + panelWidth - 2, panelTop + 43, 0x66D4A037);

		PlayerQuestData data = ClientQuestCache.getPlayerData();
		switch (currentTab) {
			case ACTIVE -> renderActiveTab(graphics, data, mouseX, mouseY);
			case HISTORY -> renderHistoryTab(graphics, data);
			case RANK -> renderRankTab(graphics, data, mouseX, mouseY);
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Calls renderBackground(...) once, then renders all tab & action buttons crisp on top
		super.render(graphics, mouseX, mouseY, partialTick);

		// 3. Render floating tooltips last above all content and buttons
		if (pendingCardTooltip != null) {
			graphics.renderComponentTooltip(this.font, pendingCardTooltip, mouseX, mouseY);
		}
	}

	private void renderActiveTab(GuiGraphics graphics, PlayerQuestData data, int mouseX, int mouseY) {
		List<ActiveQuest> activeList = data.getActiveQuests();
		if (activeList.isEmpty()) {
			graphics.drawCenteredString(
					this.font,
					Component.translatable("gui.wanderers_quests.journal.active.empty").withStyle(ChatFormatting.GRAY),
					panelLeft + panelWidth / 2,
					panelTop + panelHeight / 2 - 4,
					0xFFAAAAAA
			);
			return;
		}

		int contentTop = this.panelTop + 45;
		int cardWidth = this.panelWidth - (activeList.size() > ACTIVE_VISIBLE_CARDS ? 28 : 16);
		int cardLeft = this.panelLeft + 8;
		int maxTextWidth = cardWidth - 92;

		int endIndex = Math.min(activeList.size(), scrollIndex + ACTIVE_VISIBLE_CARDS);
		for (int idx = scrollIndex; idx < endIndex; idx++) {
			int slotOffset = idx - scrollIndex;
			int cardY = contentTop + slotOffset * (ACTIVE_CARD_HEIGHT + ACTIVE_CARD_GAP);
			ActiveQuest active = activeList.get(idx);
			Optional<QuestDefinition> optionalDef = ClientQuestCache.getDefinition(active.getQuestId());

			boolean isSpecial = optionalDef.map(QuestDefinition::isSpecial).orElse(false);
			int rarityColor = optionalDef.map(def -> 0xFF000000 | def.rarity().getColorHex()).orElse(0xFFB0B0B0);
			if (isSpecial) {
				graphics.fill(cardLeft, cardY, cardLeft + cardWidth, cardY + ACTIVE_CARD_HEIGHT, 0xE628111B);
				graphics.renderOutline(cardLeft, cardY, cardWidth, ACTIVE_CARD_HEIGHT, 0xFFD4A037);
				graphics.renderOutline(cardLeft + 1, cardY + 1, cardWidth - 2, ACTIVE_CARD_HEIGHT - 2, 0xFFF5D06B);
				graphics.fill(cardLeft + 2, cardY + 2, cardLeft + 5, cardY + ACTIVE_CARD_HEIGHT - 2, 0xFFFF2E63);
			} else {
				graphics.fill(cardLeft, cardY, cardLeft + cardWidth, cardY + ACTIVE_CARD_HEIGHT, 0xD81B202B);
				graphics.renderOutline(cardLeft, cardY, cardWidth, ACTIVE_CARD_HEIGHT, rarityColor);
				graphics.fill(cardLeft + 1, cardY + 1, cardLeft + 4, cardY + ACTIVE_CARD_HEIGHT - 1, rarityColor);
			}

			boolean isPinned = data.getPinnedQuestId().isPresent()
					&& data.getPinnedQuestId().get().equals(active.getQuestId());

			Component titleComp = optionalDef
					.<Component>map(QuestTextFormatter::formatCardTitleWithRarityAndMod)
					.orElseGet(() -> Component.literal(active.getQuestId().toString()));

			if (isPinned) {
				titleComp = Component.translatable("gui.wanderers_quests.journal.pinned_prefix", titleComp);
			}
			drawClipped(graphics, titleComp, cardLeft + 8, cardY + 5, maxTextWidth, 0xFFFFFFFF);

			float progressRatio = 0.0F;
			if (optionalDef.isPresent() && !optionalDef.get().objectives().isEmpty()) {
				QuestDefinition def = optionalDef.get();
				List<QuestObjective> objectives = def.objectives();
				float ratioSum = 0.0F;
				int completedCount = 0;
				int focusIndex = objectives.size() - 1;
				boolean foundIncomplete = false;

				for (int o = 0; o < objectives.size(); o++) {
					QuestObjective obj = objectives.get(o);
					int cur = active.getProgress(o);
					int target = Math.max(1, obj.count());
					ratioSum += Math.max(0.0F, Math.min(1.0F, cur / (float) target));
					if (cur >= target) {
						completedCount++;
					} else if (!foundIncomplete) {
						focusIndex = o;
						foundIncomplete = true;
					}
				}

				progressRatio = ratioSum / objectives.size();
				Component primaryObj = QuestTextFormatter.formatObjectiveProgress(
						objectives.get(focusIndex),
						active.getProgress(focusIndex)
				);
				Component objComp = objectives.size() > 1
						? Component.translatable(
								"gui.wanderers_quests.card.multi_active_summary",
								primaryObj,
								completedCount,
								objectives.size()
						)
						: primaryObj;
				int color = active.isReadyToTurnIn() ? 0xFF55FF55 : 0xFFD4D8E0;
				drawClipped(graphics, objComp, cardLeft + 8, cardY + 18, maxTextWidth, color);
			}

			// Mini progress bar
			int barX = cardLeft + 8;
			int barY = cardY + 30;
			int barW = Math.min(150, maxTextWidth);
			graphics.fill(barX, barY, barX + barW, barY + 4, 0xFF282E3D);
			int fillW = Math.round(barW * progressRatio);
			if (fillW > 0) {
				int fillColor = active.isReadyToTurnIn() ? 0xFF55FF55 : rarityColor;
				graphics.fill(barX, barY, barX + fillW, barY + 4, fillColor);
			}

			Component footerStatus = active.isReadyToTurnIn()
					? Component.translatable("command.wanderers_quests.status.ready_badge").withStyle(ChatFormatting.GREEN)
					: optionalDef.<Component>map(def -> Component.translatable(
							"gui.wanderers_quests.card.rewards_stats",
							def.rewards().xp(),
							def.rewards().reputation()
					)).orElse(Component.empty());
			drawClipped(graphics, footerStatus, cardLeft + 8, cardY + 37, maxTextWidth, 0xFF8CE88C);

			if (optionalDef.isPresent()
					&& mouseX >= cardLeft + 6 && mouseX <= cardLeft + maxTextWidth
					&& mouseY >= cardY + 2 && mouseY <= cardY + ACTIVE_CARD_HEIGHT - 3) {
				QuestDefinition def = optionalDef.get();
				List<Component> tip = new ArrayList<>();
				Component headerTitle = QuestTextFormatter.formatQuestColoredTitle(def);
				Optional<net.minecraft.network.chat.MutableComponent> modBadge = QuestTextFormatter.formatModSourceBadge(def);
				if (modBadge.isPresent()) {
					tip.add(headerTitle.copy().append(Component.literal(" ")).append(modBadge.get()));
				} else {
					tip.add(headerTitle);
				}
				tip.add(QuestTextFormatter.formatQuestDescription(def).withStyle(ChatFormatting.GRAY));
				if (def.isSpecial() && def.getSpecialTierEnum().isPresent()) {
					var tier = def.getSpecialTierEnum().get();
					tip.add(tier.getDisplayName());
					if (data.getRank() < tier.getSuggestedRank()) {
						tip.add(Component.translatable(
								"gui.wanderers_quests.special.danger_warning",
								tier.getSuggestedRank()
						).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					}
				}
				for (int o = 0; o < def.objectives().size(); o++) {
					QuestObjective obj = def.objectives().get(o);
					int cur = active.getProgress(o);
					boolean done = cur >= obj.count();
					tip.add(QuestTextFormatter.formatObjectiveProgress(obj, cur)
							.withStyle(done ? ChatFormatting.GREEN : ChatFormatting.AQUA));
				}
				this.pendingCardTooltip = tip;
			}
		}
	}

	private void renderHistoryTab(GuiGraphics graphics, PlayerQuestData data) {
		Map<ResourceLocation, Integer> completedMap = data.getCompletedCounts();
		graphics.drawString(
				this.font,
				Component.translatable("gui.wanderers_quests.journal.history.total", data.getTotalCompletedQuests())
						.withStyle(ChatFormatting.GOLD),
				panelLeft + 10,
				panelTop + 47,
				0xFFFFAA00,
				false
		);

		if (completedMap.isEmpty()) {
			graphics.drawCenteredString(
					this.font,
					Component.translatable("gui.wanderers_quests.journal.history.empty").withStyle(ChatFormatting.GRAY),
					panelLeft + panelWidth / 2,
					panelTop + panelHeight / 2,
					0xFFAAAAAA
			);
			return;
		}

		List<Map.Entry<ResourceLocation, Integer>> entries = new ArrayList<>(completedMap.entrySet());
		int contentTop = this.panelTop + 59;
		int rowWidth = this.panelWidth - (entries.size() > HISTORY_VISIBLE_ROWS ? 28 : 16);
		int rowLeft = this.panelLeft + 8;

		int endIndex = Math.min(entries.size(), scrollIndex + HISTORY_VISIBLE_ROWS);
		for (int idx = scrollIndex; idx < endIndex; idx++) {
			int slotOffset = idx - scrollIndex;
			int rowY = contentTop + slotOffset * (HISTORY_ROW_HEIGHT + HISTORY_ROW_GAP);
			Map.Entry<ResourceLocation, Integer> entry = entries.get(idx);

			Optional<QuestDefinition> optionalDef = ClientQuestCache.getDefinition(entry.getKey());
			int rarityColor = optionalDef.map(def -> 0xFF000000 | def.rarity().getColorHex()).orElse(0xFFB0B0B0);

			graphics.fill(rowLeft, rowY, rowLeft + rowWidth, rowY + HISTORY_ROW_HEIGHT, 0xD81B202B);
			graphics.renderOutline(rowLeft, rowY, rowWidth, HISTORY_ROW_HEIGHT, rarityColor);
			graphics.fill(rowLeft + 1, rowY + 1, rowLeft + 4, rowY + HISTORY_ROW_HEIGHT - 1, rarityColor);

			Component titleComp = optionalDef
					.<Component>map(QuestTextFormatter::formatCardTitleWithRarityAndMod)
					.orElseGet(() -> Component.literal(entry.getKey().toString()));

			Component countComp = Component.translatable("gui.wanderers_quests.journal.history.times", entry.getValue())
					.withStyle(ChatFormatting.AQUA);
			int countW = this.font.width(countComp);

			drawClipped(graphics, titleComp, rowLeft + 8, rowY + 9, rowWidth - countW - 18, 0xFFFFFFFF);
			graphics.drawString(this.font, countComp, rowLeft + rowWidth - countW - 7, rowY + 9, 0xFF55FFFF, false);
		}
	}

	private void renderRankTab(GuiGraphics graphics, PlayerQuestData data, int mouseX, int mouseY) {
		AdventurerRank rank = data.getAdventurerRank();
		int boxLeft = panelLeft + 10;
		int boxWidth = panelWidth - 20;

		// Top summary box
		int summaryTop = panelTop + 47;
		graphics.fill(boxLeft, summaryTop, boxLeft + boxWidth, summaryTop + 56, 0xD81B202B);
		graphics.renderOutline(boxLeft, summaryTop, boxWidth, 56, 0xFFD4A037);

		Component rankTitle = Component.translatable(
				"gui.wanderers_quests.journal.rank.current",
				rank.getLevel(),
				rank.getDisplayName().withStyle(ChatFormatting.GOLD)
		);
		Component limitsSummary = Component.translatable(
				"gui.wanderers_quests.journal.rank.limits_summary",
				rank.getMaxActiveQuests(),
				rank.getMaxOfferedQuests()
		);
		int limitsWidth = Math.min(boxWidth / 2 + 24, this.font.width(limitsSummary));
		int limitsX = boxLeft + boxWidth - limitsWidth - 8;

		drawClipped(graphics, rankTitle, boxLeft + 8, summaryTop + 7, Math.max(60, limitsX - (boxLeft + 8) - 6), 0xFFFFFFFF);
		drawClipped(graphics, limitsSummary, limitsX, summaryTop + 7, limitsWidth, 0xFF55FFFF);

		int barX = boxLeft + 8;
		int barY = summaryTop + 22;
		int barW = boxWidth - 16;
		int barH = 12;
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF252A36);
		graphics.renderOutline(barX, barY, barW, barH, 0xFF5A6478);

		Optional<AdventurerRank> nextOpt = rank.getNextRank();
		float progress;
		Component repDetail;
		if (nextOpt.isPresent()) {
			AdventurerRank next = nextOpt.get();
			int span = Math.max(1, next.getMinReputation() - rank.getMinReputation());
			progress = Math.max(0.0F, Math.min(1.0F, (data.getReputation() - rank.getMinReputation()) / (float) span));
			int remaining = Math.max(0, next.getMinReputation() - data.getReputation());
			repDetail = Component.translatable(
					"gui.wanderers_quests.journal.rank.next_needed",
					data.getReputation(),
					next.getMinReputation(),
					remaining,
					next.getDisplayName()
			);
		} else {
			progress = 1.0F;
			repDetail = Component.translatable("gui.wanderers_quests.journal.rank.max_reached", data.getReputation());
		}

		int fillW = Math.round((barW - 2) * progress);
		if (fillW > 0) {
			graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFFD49B2A);
		}

		drawClipped(graphics, repDetail, boxLeft + 8, summaryTop + 40, boxWidth - 16, 0xFFD8DCE6);

		// Bottom columns: Left = Current Rank Rarity Weights + Offer Quota | Right = Guild Rank Ladder
		int colsTop = summaryTop + 62;
		int colGap = 8;
		int colW = (boxWidth - colGap) / 2;
		int colH = 92;

		// Left column: Probabilities & Current NPC Offer Quota
		graphics.fill(boxLeft, colsTop, boxLeft + colW, colsTop + colH, 0xD81B202B);
		graphics.renderOutline(boxLeft, colsTop, colW, colH, 0xFF4C566A);
		drawClipped(
				graphics,
				Component.translatable("gui.wanderers_quests.journal.rank.probabilities_header").withStyle(ChatFormatting.YELLOW),
				boxLeft + 6,
				colsTop + 5,
				colW - 12,
				0xFFFFFF55
		);

		int probY = colsTop + 18;
		for (Map.Entry<QuestRarity, Integer> weightEntry : rank.getRarityWeights().entrySet()) {
			QuestRarity rarity = weightEntry.getKey();
			Component line = Component.translatable(
					"gui.wanderers_quests.journal.rank.probability_entry",
					rarity.getDisplayName(),
					weightEntry.getValue()
			);
			drawClipped(graphics, line, boxLeft + 8, probY, colW - 14, 0xFFE5E9F0);
			probY += 13;
		}

		graphics.fill(boxLeft + 6, colsTop + 72, boxLeft + colW - 6, colsTop + 73, 0x554C566A);
		Component quotaLine = Component.translatable(
				"gui.wanderers_quests.journal.rank.npc_offers_unlocked",
				rank.getMaxOfferedQuests()
		);
		drawClipped(graphics, quotaLine, boxLeft + 6, colsTop + 77, colW - 12, 0xFF55FFFF);

		// Right column: Rank Ladder (with unlocked NPC offer count per rank + detailed hover tooltip)
		int rightLeft = boxLeft + colW + colGap;
		graphics.fill(rightLeft, colsTop, rightLeft + colW, colsTop + colH, 0xD81B202B);
		graphics.renderOutline(rightLeft, colsTop, colW, colH, 0xFF4C566A);
		drawClipped(
				graphics,
				Component.translatable("gui.wanderers_quests.journal.rank.ladder_header").withStyle(ChatFormatting.YELLOW),
				rightLeft + 6,
				colsTop + 5,
				colW - 12,
				0xFFFFFF55
		);

		int ladderY = colsTop + 19;
		for (AdventurerRank r : AdventurerRank.values()) {
			boolean isCurrent = r.getLevel() == rank.getLevel();
			Component line = Component.translatable(
					"gui.wanderers_quests.journal.rank.ladder_entry",
					r.getLevel(),
					r.getDisplayName(),
					r.getMinReputation(),
					r.getMaxOfferedQuests()
			);
			int color = isCurrent ? 0xFFFFAA00 : (r.getLevel() < rank.getLevel() ? 0xFF8CE88C : 0xFF8890A0);
			drawClipped(graphics, line, rightLeft + 6, ladderY, colW - 12, color);

			if (mouseX >= rightLeft + 4 && mouseX < rightLeft + colW - 4
					&& mouseY >= ladderY - 1 && mouseY < ladderY + 11) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.translatable(
						"gui.wanderers_quests.journal.rank.current",
						r.getLevel(),
						r.getDisplayName()
				).withStyle(ChatFormatting.GOLD));
				tip.add(Component.translatable(
						"gui.wanderers_quests.journal.rank.tooltip_reputation",
						r.getMinReputation()
				).withStyle(ChatFormatting.GRAY));
				tip.add(Component.translatable(
						"gui.wanderers_quests.journal.rank.max_active",
						r.getMaxActiveQuests()
				).withStyle(ChatFormatting.AQUA));
				tip.add(Component.translatable(
						"gui.wanderers_quests.journal.rank.tooltip_npc_offers",
						r.getMaxOfferedQuests()
				).withStyle(ChatFormatting.GREEN));
				this.pendingCardTooltip = tip;
			}

			ladderY += 14;
		}
	}

	private void drawClipped(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
		if (this.font.width(text) <= maxWidth) {
			graphics.drawString(this.font, text, x, y, color, false);
		} else {
			Component ellipsis = Component.literal("...");
			int available = Math.max(10, maxWidth - this.font.width(ellipsis));
			FormattedText clipped = FormattedText.composite(this.font.substrByWidth(text, available), ellipsis);
			graphics.drawString(this.font, Language.getInstance().getVisualOrder(clipped), x, y, color, false);
		}
	}

	private static void playPageSound() {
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
