package com.wanderersquests.entity;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.quest.QuestDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Optional;

public enum NpcArchetype {
	EXPLORER("explorer"),
	HUNTER("hunter"),
	CARTOGRAPHER("cartographer"),
	MERCHANT("merchant");

	private final String id;
	private final ResourceLocation textureLocation;

	NpcArchetype(String id) {
		this.id = id;
		this.textureLocation = WanderersQuestsMod.id("textures/entity/npc/" + id + ".png");
	}

	public String getId() {
		return id;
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

	public MutableComponent getDisplayName() {
		return Component.translatable(getEntityTranslationKey());
	}

	public MutableComponent getTitleDisplayName() {
		return Component.translatable(getTitleTranslationKey());
	}

	public boolean matchesQuest(QuestDefinition definition) {
		return definition.matchesNpcArchetype(this.id);
	}

	public static Optional<NpcArchetype> fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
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
