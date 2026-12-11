package com.wanderersquests.client.gui;

import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.client.WanderersQuestsClient;
import com.wanderersquests.compat.DynamicSpecialQuestGenerator;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class NpcContractScreen extends Screen {
	private static final int CARD_HEIGHT = 50;
	private static final int CARD_GAP = 4;
	private static final double SCROLL_STEP_PIXELS = 27.0D;
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int MIN_THUMB_HEIGHT = 20;

	private OpenNpcScreenPayload payload;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;

	private int viewportLeft;
	private int viewportTop;
	private int viewportRight;
	private int viewportBottom;
	private int viewportHeight;

	private int scrollbarX;
	private int contentHeight;
	private int maxScrollPixels;
	private double scrollOffset = 0.0D;
	private boolean draggingScrollbar = false;
	private double scrollbarDragGrabOffset = 0.0D;

	private List<ResourceLocation> displayedQuestIds = List.of();
	private final List<ViewportClippedButton> cardButtons = new ArrayList<>();
	private final List<HoveredItemSlot> itemSlots = new ArrayList<>();
	private List<Component> pendingCardTooltip = null;

	private record HoveredItemSlot(int x, int y, ItemStack stack) {
	}

	public NpcContractScreen(OpenNpcScreenPayload payload) {
		super(payload.npcName());
		this.payload = payload;
	}

	public int getNpcEntityId() {
		return this.payload.npcEntityId();
	}

	public void updatePayload(OpenNpcScreenPayload newPayload) {
		if (newPayload == null) {
			return;
		}
		this.payload = newPayload;
		rebuildDisplayedList();
		recomputeScrollMetrics();
		this.rebuildWidgets();
	}

	public void refreshFromCache() {
		rebuildDisplayedList();
		recomputeScrollMetrics();
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		this.cardButtons.clear();
		this.draggingScrollbar = false;

		this.panelWidth = Math.min(358, this.width - 20);
		this.panelHeight = Math.min(236, this.height - 16);
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;

		rebuildDisplayedList();
		recomputeScrollMetrics();

		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		long gameTime = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;

		int cardLeft = this.panelLeft + 8;
		int cardWidth = getCardWidth();

		for (int idx = 0; idx < displayedQuestIds.size(); idx++) {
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
			int baseOffsetY = idx * (CARD_HEIGHT + CARD_GAP) + (CARD_HEIGHT - btnHeight) / 2;

			ViewportClippedButton actionBtn;
			if (activeOpt.isPresent() && activeOpt.get().isReadyToTurnIn()) {
				actionBtn = new ViewportClippedButton(
						btnX,
						this.viewportTop + baseOffsetY,
						btnWidth,
						btnHeight,
						baseOffsetY,
						Component.translatable("gui.wanderers_quests.button.turn_in").withStyle(ChatFormatting.GOLD),
						btn -> {
							playScrollSound();
							WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.TURN_IN, questId, payload.npcEntityId());
						},
						null
				);
			} else if (activeOpt.isPresent()) {
				actionBtn = new ViewportClippedButton(
						btnX,
						this.viewportTop + baseOffsetY,
						btnWidth,
						btnHeight,
						baseOffsetY,
						Component.translatable("gui.wanderers_quests.button.in_progress"),
						btn -> {
						},
						null
				);
				actionBtn.active = false;
			} else {
				Component disabledTooltip = null;
				boolean canAccept = true;

				if (playerData.getRank() < def.minRank()) {
					canAccept = false;
					AdventurerRank req = AdventurerRank.fromLevel(def.minRank());
					disabledTooltip = Component.translatable(
							"quest.wanderers_quests.error.rank_too_low",
							req.getLevel(),
							req.getDisplayName(),
							def.getTitle()
					);
				} else if (playerData.getActiveQuests().size() >= playerData.getAdventurerRank().getMaxActiveQuests()) {
					canAccept = false;
					disabledTooltip = Component.translatable(
							"quest.wanderers_quests.error.max_active_reached",
							playerData.getAdventurerRank().getMaxActiveQuests()
					);
				} else if (playerData.isOnCooldown(questId, gameTime)) {
					canAccept = false;
					long secs = Math.max(1L, (playerData.getRemainingCooldownTicks(questId, gameTime) + 19L) / 20L);
					disabledTooltip = Component.translatable(
							"quest.wanderers_quests.error.on_cooldown",
							secs,
							def.getTitle()
					);
				}

				actionBtn = new ViewportClippedButton(
						btnX,
						this.viewportTop + baseOffsetY,
						btnWidth,
						btnHeight,
						baseOffsetY,
						Component.translatable("gui.wanderers_quests.button.accept"),
						btn -> {
							playScrollSound();
							WanderersQuestsClient.sendQuestAction(QuestActionPayload.Action.ACCEPT, questId, payload.npcEntityId());
						},
						disabledTooltip
				);
				actionBtn.active = canAccept;
			}

			this.cardButtons.add(actionBtn);
			this.addRenderableWidget(actionBtn);
		}

		updateCardButtonPositions();

		int closeWidth = 84;
		this.addRenderableWidget(Button.builder(
				Component.translatable("gui.wanderers_quests.button.close"),
				btn -> this.onClose()
		).bounds(this.panelLeft + (this.panelWidth - closeWidth) / 2, this.panelTop + this.panelHeight - 22, closeWidth, 18).build());
	}

	private void rebuildDisplayedList() {
		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		long gameTime = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;
		boolean allowAny = ModConfig.get().allowTurnInAtAnyNpc;
		boolean isChief = NpcArchetype.fromIdOrDefault(payload.archetype()).isVillageChief();
		Set<ResourceLocation> ordered = new LinkedHashSet<>();

		for (ActiveQuest active : playerData.getActiveQuests()) {
			if (!active.isReadyToTurnIn()) {
				continue;
			}
			Optional<QuestDefinition> defOpt = ClientQuestCache.getDefinition(active.getQuestId());
			if (defOpt.isEmpty()) {
				continue;
			}
			QuestDefinition def = defOpt.get();
			if (def.isSpecial()) {
				// Exclusive per-entity turn-in: only the issuing Village Chief shows the Turn In card
				if (isChief && DynamicSpecialQuestGenerator.isSpecialQuestOwnedByNpc(active.getQuestId(), payload.npcUuid())) {
					ordered.add(active.getQuestId());
				}
			} else if (!isChief && (allowAny || def.matchesNpcArchetype(payload.archetype()))) {
				ordered.add(active.getQuestId());
			}
		}

		for (ResourceLocation offeredId : payload.offeredQuestIds()) {
			if (isChief) {
				if (playerData.hasCompletedChiefContract(payload.npcUuid(), offeredId)) {
					continue;
				}
			} else if (!playerData.hasActiveQuest(offeredId) && playerData.isOnCooldown(offeredId, gameTime)) {
				continue;
			}
			ordered.add(offeredId);
		}
		this.displayedQuestIds = List.copyOf(ordered);
	}

	private void recomputeScrollMetrics() {
		this.viewportLeft = this.panelLeft + 6;
		this.viewportTop = this.panelTop + 40;
		this.viewportBottom = this.panelTop + this.panelHeight - 27;
		this.viewportHeight = Math.max(CARD_HEIGHT, this.viewportBottom - this.viewportTop);
		this.scrollbarX = this.panelLeft + this.panelWidth - 13;

		int count = this.displayedQuestIds.size();
		this.contentHeight = count == 0 ? 0 : count * CARD_HEIGHT + (count - 1) * CARD_GAP;
		this.maxScrollPixels = Math.max(0, this.contentHeight - this.viewportHeight);
		this.viewportRight = this.maxScrollPixels > 0
				? (this.scrollbarX - 3)
				: (this.panelLeft + this.panelWidth - 6);

		clampScroll();
	}

	private int getCardWidth() {
		return this.maxScrollPixels > 0 ? (this.panelWidth - 25) : (this.panelWidth - 16);
	}

	private int getScrollPixels() {
		return (int) Math.round(this.scrollOffset);
	}

	private void clampScroll() {
		if (this.scrollOffset > this.maxScrollPixels) {
			this.scrollOffset = this.maxScrollPixels;
		}
		if (this.scrollOffset < 0.0D) {
			this.scrollOffset = 0.0D;
		}
	}

	private void updateCardButtonPositions() {
		int scrollPx = getScrollPixels();
		for (ViewportClippedButton btn : this.cardButtons) {
			btn.updateScrollPosition(this.viewportTop, this.viewportBottom, scrollPx);
		}
	}

	private boolean isInsideViewport(double x, double y) {
		return x >= this.viewportLeft && x < this.viewportRight
				&& y >= this.viewportTop && y < this.viewportBottom;
	}

	private int getScrollbarThumbHeight() {
		if (this.maxScrollPixels <= 0 || this.contentHeight <= 0) {
			return this.viewportHeight;
		}
		int computed = Math.round((float) this.viewportHeight * this.viewportHeight / (float) this.contentHeight);
		return Math.max(MIN_THUMB_HEIGHT, Math.min(this.viewportHeight, computed));
	}

	private int getScrollbarThumbTop(int thumbHeight) {
		if (this.maxScrollPixels <= 0) {
			return this.viewportTop;
		}
		int trackRange = Math.max(1, this.viewportHeight - thumbHeight);
		float ratio = (float) (this.scrollOffset / (double) this.maxScrollPixels);
		return this.viewportTop + Math.round(ratio * trackRange);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.maxScrollPixels > 0 && scrollY != 0.0D) {
			double prev = this.scrollOffset;
			this.scrollOffset -= scrollY * SCROLL_STEP_PIXELS;
			clampScroll();
			if (Double.compare(prev, this.scrollOffset) != 0) {
				updateCardButtonPositions();
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && this.maxScrollPixels > 0
				&& mouseX >= this.scrollbarX - 1 && mouseX <= this.scrollbarX + SCROLLBAR_WIDTH + 1
				&& mouseY >= this.viewportTop && mouseY < this.viewportBottom) {
			int thumbHeight = getScrollbarThumbHeight();
			int thumbTop = getScrollbarThumbTop(thumbHeight);
			this.draggingScrollbar = true;

			if (mouseY >= thumbTop && mouseY <= thumbTop + thumbHeight) {
				this.scrollbarDragGrabOffset = mouseY - thumbTop;
			} else {
				this.scrollbarDragGrabOffset = thumbHeight / 2.0D;
				applyScrollbarDrag(mouseY, thumbHeight);
			}
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		if (this.draggingScrollbar && button == 0 && this.maxScrollPixels > 0) {
			applyScrollbarDrag(mouseY, getScrollbarThumbHeight());
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == 0 && this.draggingScrollbar) {
			this.draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	private void applyScrollbarDrag(double mouseY, int thumbHeight) {
		int trackRange = Math.max(1, this.viewportHeight - thumbHeight);
		double targetThumbTop = mouseY - this.scrollbarDragGrabOffset;
		double ratio = (targetThumbTop - this.viewportTop) / (double) trackRange;
		double clampedRatio = Math.max(0.0D, Math.min(1.0D, ratio));
		this.scrollOffset = clampedRatio * this.maxScrollPixels;
		clampScroll();
		updateCardButtonPositions();
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// 1. Blur 3D world once and draw vanilla dark gradient veil
		super.renderBackground(graphics, mouseX, mouseY, partialTick);

		// 2. Draw crisp custom panel, fixed header/footer separators, scissored cards, and scrollbar AFTER blur
		this.itemSlots.clear();
		this.pendingCardTooltip = null;

		NpcArchetype archetype = NpcArchetype.fromIdOrDefault(payload.archetype());
		int accentColor = archetype.getAccentColorArgb();

		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xEC12151C);
		graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, accentColor);
		graphics.fill(panelLeft + 1, panelTop + 1, panelLeft + panelWidth - 1, panelTop + 3, accentColor);
		graphics.fill(panelLeft + 2, panelTop + 37, panelLeft + panelWidth - 2, panelTop + 38, (accentColor & 0x00FFFFFF) | 0x66000000);
		graphics.fill(panelLeft + 2, panelTop + panelHeight - 25, panelLeft + panelWidth - 2, panelTop + panelHeight - 24, 0x44D4A037);

		renderHeader(graphics);
		renderCards(graphics, mouseX, mouseY);
		renderScrollbar(graphics, mouseX, mouseY);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Calls renderBackground(...) once, then renders all widget buttons crisp on top
		super.render(graphics, mouseX, mouseY, partialTick);

		// 3. Render floating tooltips last (strictly inside viewport bounds for scrollable card items/buttons)
		if (!isInsideViewport(mouseX, mouseY)) {
			return;
		}

		for (HoveredItemSlot slot : itemSlots) {
			if (mouseX >= slot.x() && mouseX < slot.x() + 16 && mouseY >= slot.y() && mouseY < slot.y() + 16) {
				graphics.renderTooltip(this.font, slot.stack(), mouseX, mouseY);
				return;
			}
		}

		for (ViewportClippedButton btn : cardButtons) {
			Component disabledReason = btn.getDisabledTooltipIfHovered(mouseX, mouseY);
			if (disabledReason != null) {
				graphics.renderTooltip(this.font, this.font.split(disabledReason, 210), mouseX, mouseY);
				return;
			}
		}

		if (pendingCardTooltip != null) {
			graphics.renderComponentTooltip(this.font, pendingCardTooltip, mouseX, mouseY);
		}
	}

	private void renderHeader(GuiGraphics graphics) {
		NpcArchetype archetype = NpcArchetype.fromIdOrDefault(payload.archetype());
		PlayerQuestData data = ClientQuestCache.getPlayerData();
		AdventurerRank rank = data.getAdventurerRank();

		int barWidth = 136;
		int barX = panelLeft + panelWidth - barWidth - 8;
		int leftMaxWidth = Math.max(60, barX - (panelLeft + 8) - 6);

		drawClippedComponent(
				graphics,
				payload.npcName().copy().withStyle(archetype.getChatColor(), ChatFormatting.BOLD),
				panelLeft + 8,
				panelTop + 7,
				leftMaxWidth,
				archetype.getAccentColorArgb()
		);

		Component subtitleWithCount = Component.translatable(
				"gui.wanderers_quests.npc.subtitle_with_count",
				archetype.getDisciplineDisplayName().withStyle(ChatFormatting.GRAY),
				Component.literal(String.valueOf(displayedQuestIds.size())).withStyle(ChatFormatting.AQUA)
		);
		drawClippedComponent(graphics, subtitleWithCount, panelLeft + 8, panelTop + 19, leftMaxWidth, 0xFFB8B8B8);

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
		if (displayedQuestIds.isEmpty()) {
			if (NpcArchetype.fromIdOrDefault(payload.archetype()).isVillageChief()) {
				renderChiefExhaustedPanel(graphics);
			} else {
				graphics.drawCenteredString(
						this.font,
						Component.translatable("gui.wanderers_quests.npc.no_contracts").withStyle(ChatFormatting.GRAY),
						panelLeft + panelWidth / 2,
						viewportTop + viewportHeight / 2 - 4,
						0xFFAAAAAA
				);
			}
			return;
		}

		PlayerQuestData playerData = ClientQuestCache.getPlayerData();
		int cardLeft = this.panelLeft + 8;
		int cardWidth = getCardWidth();
		int maxTextWidth = cardWidth - 88;
		int scrollPx = getScrollPixels();
		boolean cursorInViewport = isInsideViewport(mouseX, mouseY);

		graphics.enableScissor(viewportLeft, viewportTop, viewportRight, viewportBottom);
		try {
			for (int idx = 0; idx < displayedQuestIds.size(); idx++) {
				int cardY = viewportTop + idx * (CARD_HEIGHT + CARD_GAP) - scrollPx;
				if (cardY + CARD_HEIGHT <= viewportTop || cardY >= viewportBottom) {
					continue;
				}

				ResourceLocation questId = displayedQuestIds.get(idx);
				Optional<QuestDefinition> optionalDef = ClientQuestCache.getDefinition(questId);
				if (optionalDef.isEmpty()) {
					continue;
				}

				QuestDefinition def = optionalDef.get();
				Optional<ActiveQuest> activeOpt = playerData.getActiveQuest(questId);
				int rarityRgb = 0xFF000000 | def.rarity().getColorHex();

				if (def.isSpecial()) {
					// Royal Crimson backdrop (#FF2E63 tint) + double gold perimeter border
					graphics.fill(cardLeft, cardY, cardLeft + cardWidth, cardY + CARD_HEIGHT, 0xE628111B);
					graphics.renderOutline(cardLeft, cardY, cardWidth, CARD_HEIGHT, 0xFFD4A037);
					graphics.renderOutline(cardLeft + 1, cardY + 1, cardWidth - 2, CARD_HEIGHT - 2, 0xFFF5D06B);
					graphics.fill(cardLeft + 2, cardY + 2, cardLeft + 5, cardY + CARD_HEIGHT - 2, 0xFFFF2E63);
				} else {
					graphics.fill(cardLeft, cardY, cardLeft + cardWidth, cardY + CARD_HEIGHT, 0xD81B202B);
					graphics.renderOutline(cardLeft, cardY, cardWidth, CARD_HEIGHT, rarityRgb);
					graphics.fill(cardLeft + 1, cardY + 1, cardLeft + 4, cardY + CARD_HEIGHT - 1, rarityRgb);
				}

				// Row 1: Title + [Rarity] (+ [Mod] or [ESPECIAL] badge)
				Component titleLine = QuestTextFormatter.formatCardTitleWithRarityAndMod(def);
				drawClippedComponent(graphics, titleLine, cardLeft + 8, cardY + 5, maxTextWidth, 0xFFFFFFFF);

				// Row 2: Objective summary (plus Full Armor Set indicator / Extreme Danger warning for SPECIAL quests)
				if (!def.objectives().isEmpty()) {
					Component objText = buildCardObjectiveSummary(def, activeOpt);
					if (def.isSpecial() && def.rewards().fullArmorSetReward()) {
						objText = objText.copy()
								.append(Component.literal(" • "))
								.append(Component.translatable("gui.wanderers_quests.special.full_armor_set_short").withStyle(ChatFormatting.GOLD));
					}
					if (def.isSpecial() && def.getSpecialTierEnum().isPresent()
							&& playerData.getRank() < def.getSpecialTierEnum().get().getSuggestedRank()) {
						objText = objText.copy()
								.append(Component.literal(" "))
								.append(Component.translatable("gui.wanderers_quests.special.danger_short").withStyle(ChatFormatting.RED));
					}
					int objColor = (activeOpt.isPresent() && activeOpt.get().isReadyToTurnIn()) ? 0xFF55FF55 : 0xFFD0D4DC;
					drawClippedComponent(graphics, objText, cardLeft + 8, cardY + 18, maxTextWidth, objColor);
				}

				// Row 3: Rewards (+XP, +Rep, Real ItemStacks with glint + Static RewardItem icons)
				Component rewardStats = Component.translatable(
						"gui.wanderers_quests.card.rewards_stats",
						def.rewards().xp(),
						def.rewards().reputation()
				);
				graphics.drawString(this.font, rewardStats, cardLeft + 8, cardY + 34, 0xFF8CE88C, false);

				int iconX = cardLeft + 10 + this.font.width(rewardStats);
				int iconY = cardY + 30;
				int maxIconRight = cardLeft + cardWidth - 80;
				List<ItemStack> customStacks = def.rewards().customStacks();
				int totalPreviewIcons = customStacks.size() + def.rewards().items().size();
				int iconStep = totalPreviewIcons > 5 ? 16 : 18;

				for (ItemStack customStack : customStacks) {
					if (customStack.isEmpty() || iconX + 16 > maxIconRight) {
						break;
					}
					graphics.renderItem(customStack, iconX, iconY);
					String countStr = customStack.getCount() > 1 ? String.valueOf(customStack.getCount()) : null;
					graphics.renderItemDecorations(this.font, customStack, iconX, iconY, countStr);
					if (cursorInViewport) {
						itemSlots.add(new HoveredItemSlot(iconX, iconY, customStack));
					}
					iconX += iconStep;
				}

				for (QuestReward.RewardItem rewardItem : def.rewards().items()) {
					List<ItemStack> stacks = rewardItem.createItemStacks();
					if (stacks.isEmpty()) {
						continue;
					}
					ItemStack preview = stacks.get(0).copy();
					if (iconX + 16 > maxIconRight) {
						break;
					}
					graphics.renderItem(preview, iconX, iconY);
					String countStr = rewardItem.count() > 1 ? String.valueOf(rewardItem.count()) : null;
					graphics.renderItemDecorations(this.font, preview, iconX, iconY, countStr);
					if (cursorInViewport) {
						itemSlots.add(new HoveredItemSlot(iconX, iconY, preview));
					}
					iconX += iconStep;
				}

				// Record full description & multi-objective tooltip ONLY when cursor is inside the visible viewport
				if (cursorInViewport
						&& mouseX >= cardLeft + 6 && mouseX <= cardLeft + maxTextWidth
						&& mouseY >= cardY + 2 && mouseY <= cardY + CARD_HEIGHT - 3) {
					List<Component> tip = new ArrayList<>();
					Component headerTitle = QuestTextFormatter.formatQuestColoredTitle(def);
					Optional<net.minecraft.network.chat.MutableComponent> modBadge = QuestTextFormatter.formatModSourceBadge(def);
					if (modBadge.isPresent()) {
						tip.add(headerTitle.copy().append(Component.literal(" ")).append(modBadge.get()));
					} else {
						tip.add(headerTitle);
					}
					tip.add(QuestTextFormatter.formatQuestDescription(def).withStyle(ChatFormatting.GRAY));
					if (def.isSpecial() && def.rewards().fullArmorSetReward()) {
						tip.add(Component.translatable("gui.wanderers_quests.special.full_armor_set_reward")
								.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
					}
					if (def.isSpecial() && def.getSpecialTierEnum().isPresent()) {
						var tier = def.getSpecialTierEnum().get();
						tip.add(tier.getDisplayName());
						if (playerData.getRank() < tier.getSuggestedRank()) {
							tip.add(Component.translatable(
									"gui.wanderers_quests.special.danger_warning",
									tier.getSuggestedRank()
							).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
						}
					}
					for (int o = 0; o < def.objectives().size(); o++) {
						QuestObjective obj = def.objectives().get(o);
						if (activeOpt.isPresent()) {
							int cur = activeOpt.get().getProgress(o);
							boolean done = cur >= obj.count();
							tip.add(QuestTextFormatter.formatObjectiveProgress(obj, cur)
									.withStyle(done ? ChatFormatting.GREEN : ChatFormatting.AQUA));
						} else {
							tip.add(QuestTextFormatter.formatObjectiveOffer(obj).withStyle(ChatFormatting.AQUA));
						}
					}
					this.pendingCardTooltip = tip;
				}
			}
		} finally {
			graphics.disableScissor();
		}
	}

	private void renderChiefExhaustedPanel(GuiGraphics graphics) {
		int boxW = Math.min(panelWidth - 28, 300);
		int boxH = 74;
		int boxX = panelLeft + (panelWidth - boxW) / 2;
		int boxY = viewportTop + (viewportHeight - boxH) / 2;

		graphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xE628111B);
		graphics.renderOutline(boxX, boxY, boxW, boxH, 0xFFD4A037);
		graphics.renderOutline(boxX + 1, boxY + 1, boxW - 2, boxH - 2, 0xFFF5D06B);
		graphics.fill(boxX + 2, boxY + 2, boxX + boxW - 2, boxY + 4, 0xFFFF2E63);

		Component title = Component.translatable("gui.wanderers_quests.chief.exhausted_title")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		graphics.drawCenteredString(this.font, title, boxX + boxW / 2, boxY + 13, 0xFFFFD54F);

		Component body = Component.translatable("gui.wanderers_quests.chief.exhausted_desc")
				.withStyle(ChatFormatting.GRAY);
		var lines = this.font.split(body, boxW - 20);
		int lineY = boxY + 30;
		for (var line : lines) {
			graphics.drawCenteredString(this.font, line, boxX + boxW / 2, lineY, 0xFFE6DCE2);
			lineY += 11;
		}
	}

	private void renderScrollbar(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.maxScrollPixels <= 0) {
			return;
		}

		// Track background and outline
		graphics.fill(scrollbarX, viewportTop, scrollbarX + SCROLLBAR_WIDTH, viewportBottom, 0xCC181C26);
		graphics.renderOutline(scrollbarX, viewportTop, SCROLLBAR_WIDTH, viewportHeight, 0xFF454E61);

		int thumbHeight = getScrollbarThumbHeight();
		int thumbTop = getScrollbarThumbTop(thumbHeight);
		boolean hoveredThumb = mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_WIDTH
				&& mouseY >= thumbTop && mouseY < thumbTop + thumbHeight;

		int thumbFill = (this.draggingScrollbar || hoveredThumb) ? 0xFFF0B84B : 0xFFC7942E;
		int thumbBorder = (this.draggingScrollbar || hoveredThumb) ? 0xFFFFDF8E : 0xFFE3B454;

		graphics.fill(scrollbarX + 1, thumbTop, scrollbarX + SCROLLBAR_WIDTH - 1, thumbTop + thumbHeight, thumbFill);
		graphics.renderOutline(scrollbarX, thumbTop, SCROLLBAR_WIDTH, thumbHeight, thumbBorder);
	}

	private static Component buildCardObjectiveSummary(QuestDefinition def, Optional<ActiveQuest> activeOpt) {
		List<QuestObjective> objectives = def.objectives();
		if (objectives.size() == 1) {
			QuestObjective single = objectives.get(0);
			return activeOpt.isPresent()
					? QuestTextFormatter.formatObjectiveProgress(single, activeOpt.get().getProgress(0))
					: QuestTextFormatter.formatObjectiveOffer(single);
		}

		if (activeOpt.isPresent()) {
			ActiveQuest active = activeOpt.get();
			int completedCount = 0;
			int focusIndex = objectives.size() - 1;
			boolean foundIncomplete = false;
			for (int i = 0; i < objectives.size(); i++) {
				if (active.getProgress(i) >= objectives.get(i).count()) {
					completedCount++;
				} else if (!foundIncomplete) {
					focusIndex = i;
					foundIncomplete = true;
				}
			}
			Component primary = QuestTextFormatter.formatObjectiveProgress(
					objectives.get(focusIndex),
					active.getProgress(focusIndex)
			);
			return Component.translatable(
					"gui.wanderers_quests.card.multi_active_summary",
					primary,
					completedCount,
					objectives.size()
			);
		}

		Component firstOffer = QuestTextFormatter.formatObjectiveOffer(objectives.get(0));
		return Component.translatable(
				"gui.wanderers_quests.card.multi_offer_summary",
				firstOffer,
				objectives.size() - 1
		);
	}

	private void drawClippedComponent(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
		if (this.font.width(text) <= maxWidth) {
			graphics.drawString(this.font, text, x, y, color, false);
		} else {
			Component ellipsis = Component.literal("...");
			int available = Math.max(10, maxWidth - this.font.width(ellipsis));
			FormattedText clipped = FormattedText.composite(this.font.substrByWidth(text, available), ellipsis);
			graphics.drawString(this.font, Language.getInstance().getVisualOrder(clipped), x, y, color, false);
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

	private final class ViewportClippedButton extends Button {
		private final int baseOffsetY;
		@Nullable
		private final Component disabledReasonTooltip;

		private ViewportClippedButton(
				int x,
				int y,
				int width,
				int height,
				int baseOffsetY,
				Component message,
				OnPress onPress,
				@Nullable Component disabledReasonTooltip
		) {
			super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
			this.baseOffsetY = baseOffsetY;
			this.disabledReasonTooltip = disabledReasonTooltip;
		}

		private void updateScrollPosition(int viewTop, int viewBottom, int scrollPx) {
			int newY = viewTop + this.baseOffsetY - scrollPx;
			this.setY(newY);
			this.visible = (newY + this.getHeight() > viewTop) && (newY < viewBottom);
		}

		@Nullable
		private Component getDisabledTooltipIfHovered(int mouseX, int mouseY) {
			if (!this.visible || this.disabledReasonTooltip == null || !isInsideViewport(mouseX, mouseY)) {
				return null;
			}
			if (mouseX >= this.getX() && mouseX < this.getX() + this.getWidth()
					&& mouseY >= this.getY() && mouseY < this.getY() + this.getHeight()) {
				return this.disabledReasonTooltip;
			}
			return null;
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			if (!this.visible) {
				return;
			}
			boolean inView = isInsideViewport(mouseX, mouseY);
			if (!inView) {
				this.isHovered = false;
			}
			int effectiveMouseX = inView ? mouseX : Integer.MIN_VALUE;
			int effectiveMouseY = inView ? mouseY : Integer.MIN_VALUE;

			graphics.enableScissor(viewportLeft, viewportTop, viewportRight, viewportBottom);
			try {
				super.renderWidget(graphics, effectiveMouseX, effectiveMouseY, partialTick);
			} finally {
				graphics.disableScissor();
			}
		}

		@Override
		public boolean isMouseOver(double mouseX, double mouseY) {
			return this.visible && isInsideViewport(mouseX, mouseY) && super.isMouseOver(mouseX, mouseY);
		}

		@Override
		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			if (!this.visible || !isInsideViewport(mouseX, mouseY)) {
				return false;
			}
			return super.mouseClicked(mouseX, mouseY, button);
		}
	}
}
