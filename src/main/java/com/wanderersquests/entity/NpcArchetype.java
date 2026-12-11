package com.wanderersquests.entity;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Optional;

public enum NpcArchetype {
	HUNTER("hunter", ChatFormatting.RED, 0xFFE05252),
	EXPLORER("explorer", ChatFormatting.AQUA, 0xFF4ECDC4),
	GATHERER("gatherer", ChatFormatting.GOLD, 0xFFF2B632),
	VILLAGE_CHIEF("village_chief", ChatFormatting.GOLD, 0xFFFF2E63);

	private final String id;
	private final ChatFormatting chatColor;
	private final int accentColorArgb;
	private final ResourceLocation textureLocation;

	NpcArchetype(String id, ChatFormatting chatColor, int accentColorArgb) {
		this.id = id;
		this.chatColor = chatColor;
		this.accentColorArgb = accentColorArgb;
		this.textureLocation = WanderersQuestsMod.id("textures/entity/npc/" + id + ".png");
	}

	public String getId() {
		return id;
	}

	public ChatFormatting getChatColor() {
		return chatColor;
	}

	public int getAccentColorArgb() {
		return accentColorArgb;
	}

	public ResourceLocation getTextureLocation() {
		return textureLocation;
	}

	public String getEntityTranslationKey() {
		return "entity.wanderers_quests.guild_npc." + id;
	}

	public String getTitleTranslationKey() {
		return "npc.wanderers_quests.archetype." + id;
	}

	public String getDisciplineTranslationKey() {
		return "npc.wanderers_quests.discipline." + id;
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getEntityTranslationKey());
	}

	public MutableComponent getStyledDisplayName() {
		return getDisplayName().withStyle(chatColor);
	}

	public MutableComponent getTitleDisplayName() {
		return Component.translatable(getTitleTranslationKey());
	}

	public MutableComponent getDisciplineDisplayName() {
		return Component.translatable(getDisciplineTranslationKey());
	}

	public boolean isVillageChief() {
		return this == VILLAGE_CHIEF;
	}

	public boolean supportsObjectiveType(ObjectiveType type) {
		if (type == null) {
			return false;
		}
		return switch (this) {
			case HUNTER -> type == ObjectiveType.KILL_ENTITY || type == ObjectiveType.KILL_BOSS;
			case EXPLORER -> type == ObjectiveType.VISIT_BIOME || type == ObjectiveType.VISIT_STRUCTURE;
			case GATHERER -> type == ObjectiveType.COLLECT_ITEM || type == ObjectiveType.CRAFT_ITEM;
			case VILLAGE_CHIEF -> false;
		};
	}

	public boolean matchesQuestStrictly(QuestDefinition definition) {
		if (definition == null || definition.objectives().isEmpty()) {
			return false;
		}
		if (this == VILLAGE_CHIEF) {
			return definition.isSpecial();
		}
		if (definition.isSpecial()) {
			return false;
		}
		return supportsObjectiveType(definition.objectives().get(0).type());
	}

	public boolean matchesQuest(QuestDefinition definition) {
		return definition.matchesNpcArchetype(this.id);
	}

	public static NpcArchetype pickBalancedForPosition(BlockPos pos) {
		if (pos == null) {
			return EXPLORER;
		}
		int hash = (pos.getX() >> 4) * 31 + (pos.getZ() >> 4) * 17;
		NpcArchetype[] campRoles = {HUNTER, EXPLORER, GATHERER};
		return campRoles[Math.floorMod(hash, campRoles.length)];
	}

	public static Optional<NpcArchetype> fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		// Retroactive mapping for legacy worlds saved with pre-1.3.0 archetype names
		if ("cartographer".equals(normalized)) {
			return Optional.of(EXPLORER);
		}
		if ("merchant".equals(normalized)) {
			return Optional.of(GATHERER);
		}
		for (NpcArchetype archetype : values()) {
			if (archetype.id.equals(normalized) || archetype.name().equalsIgnoreCase(normalized)) {
				return Optional.of(archetype);
			}
		}
		return Optional.empty();
	}

	public static NpcArchetype fromIdOrDefault(String raw) {
		return fromId(raw).orElse(EXPLORER);
	}
}
