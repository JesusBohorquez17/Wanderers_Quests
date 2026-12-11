package com.wanderersquests.client.hud;

import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.client.gui.NpcContractScreen;
import com.wanderersquests.client.gui.QuestJournalScreen;
import com.wanderersquests.client.gui.QuestTextFormatter;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
//? if >=1.21.4 {
/*import com.wanderersquests.WanderersQuestsMod;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;*/
//?} else {
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//?}
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class QuestHudOverlay {
	private QuestHudOverlay() {
	}

	public static void register() {
		//? if >=1.21.4 {
		/*HudLayerRegistrationCallback.EVENT.register(layeredDrawer ->
				layeredDrawer.attachLayerAfter(
						IdentifiedLayer.STATUS_EFFECTS,
						WanderersQuestsMod.id("quest_hud"),
						QuestHudOverlay::onHudRender
				)
		);*/
		//?} else {
		HudRenderCallback.EVENT.register(QuestHudOverlay::onHudRender);
		//?}
	}

	private static void onHudRender(GuiGraphics graphics, DeltaTracker deltaTracker) {
		if (!ModConfig.get().hudEnabled) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
			return;
		}
		if (mc.screen instanceof NpcContractScreen || mc.screen instanceof QuestJournalScreen) {
			return;
		}

		Optional<ActiveQuest> pinnedOpt = ClientQuestCache.getPinnedActiveQuest();
		if (pinnedOpt.isEmpty()) {
			return;
		}

		ActiveQuest active = pinnedOpt.get();
		Optional<QuestDefinition> defOpt = ClientQuestCache.getDefinition(active.getQuestId());
		if (defOpt.isEmpty()) {
			return;
		}

		QuestDefinition def = defOpt.get();
		Font font = mc.font;
		int rarityColor = 0xFF000000 | def.rarity().getColorHex();

		Component headerTag = Component.translatable("hud.wanderers_quests.pinned_header")
				.withStyle(ChatFormatting.GRAY);
		Optional<net.minecraft.network.chat.MutableComponent> modBadge = QuestTextFormatter.formatModSourceBadge(def);
		if (modBadge.isPresent()) {
			headerTag = headerTag.copy().append(Component.literal(" ")).append(modBadge.get());
		}
		Component questTitle = QuestTextFormatter.formatQuestColoredTitle(def);

		List<QuestObjective> objectives = def.objectives();
		List<Component> objectiveLines = new ArrayList<>(objectives.size());
		for (int i = 0; i < objectives.size(); i++) {
			objectiveLines.add(QuestTextFormatter.formatObjectiveProgress(objectives.get(i), active.getProgress(i)));
		}

		Component readyBanner = active.isReadyToTurnIn()
				? Component.translatable("hud.wanderers_quests.ready_to_turn_in").withStyle(ChatFormatting.GREEN)
				: null;

		int contentMaxWidth = Math.max(font.width(headerTag), font.width(questTitle));
		for (Component line : objectiveLines) {
			contentMaxWidth = Math.max(contentMaxWidth, font.width(line));
		}
		if (readyBanner != null) {
			contentMaxWidth = Math.max(contentMaxWidth, font.width(readyBanner));
		}

		int boxWidth = Math.max(142, Math.min(220, contentMaxWidth + 14));
		int boxHeight = 25 + objectiveLines.size() * 15 + (readyBanner != null ? 13 : 0);

		int boxX = graphics.guiWidth() - boxWidth - 8;
		int boxY = mc.player.getActiveEffects().isEmpty() ? 8 : 34;
		int maxLineWidth = boxWidth - 12;

		// Minimalist semi-transparent backdrop + rarity top accent bar (Royal Crimson + Gold border for SPECIAL)
		if (def.isSpecial()) {
			graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xBC26101A);
			graphics.renderOutline(boxX, boxY, boxWidth, boxHeight, 0xFFD4A037);
			graphics.fill(boxX + 1, boxY + 1, boxX + boxWidth - 1, boxY + 3, 0xFFFF2E63);
		} else {
			graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xA810141C);
			graphics.renderOutline(boxX, boxY, boxWidth, boxHeight, 0x66485268);
			graphics.fill(boxX, boxY, boxX + boxWidth, boxY + 2, rarityColor);
		}

		int cursorY = boxY + 5;
		drawClipped(graphics, font, headerTag, boxX + 6, cursorY, maxLineWidth, 0xFFAAAAAA);
		cursorY += 10;

		drawClipped(graphics, font, questTitle, boxX + 6, cursorY, maxLineWidth, rarityColor);
		cursorY += 11;

		for (int i = 0; i < objectives.size(); i++) {
			QuestObjective obj = objectives.get(i);
			int current = active.getProgress(i);
			int target = Math.max(1, obj.count());
			boolean objDone = current >= target;

			int textColor = objDone ? 0xFF55FF55 : 0xFFE6EAF2;
			drawClipped(graphics, font, objectiveLines.get(i), boxX + 6, cursorY, maxLineWidth, textColor);
			cursorY += 10;

			// Progress bar (3px tall)
			int barW = boxWidth - 12;
			graphics.fill(boxX + 6, cursorY, boxX + 6 + barW, cursorY + 3, 0xCC262C3A);
			float ratio = Math.max(0.0F, Math.min(1.0F, current / (float) target));
			int fillW = Math.round(barW * ratio);
			if (fillW > 0) {
				graphics.fill(boxX + 6, cursorY, boxX + 6 + fillW, cursorY + 3, objDone ? 0xFF55FF55 : rarityColor);
			}
			cursorY += 5;
		}

		if (readyBanner != null) {
			cursorY += 1;
			drawClipped(graphics, font, readyBanner, boxX + 6, cursorY, maxLineWidth, 0xFF55FF55);
		}
	}

	private static void drawClipped(GuiGraphics graphics, Font font, Component text, int x, int y, int maxWidth, int color) {
		if (font.width(text) <= maxWidth) {
			graphics.drawString(font, text, x, y, color, true);
		} else {
			Component ellipsis = Component.literal("...");
			int available = Math.max(10, maxWidth - font.width(ellipsis));
			FormattedText clipped = FormattedText.composite(font.substrByWidth(text, available), ellipsis);
			graphics.drawString(font, Language.getInstance().getVisualOrder(clipped), x, y, color, true);
		}
	}
}
