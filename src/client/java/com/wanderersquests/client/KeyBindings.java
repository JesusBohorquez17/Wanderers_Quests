package com.wanderersquests.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;

public final class KeyBindings {
	public static final String KEY_CATEGORY = "key.categories.wanderers_quests";
	public static final String KEY_OPEN_JOURNAL = "key.wanderers_quests.open_journal";

	private static KeyMapping openJournalKey;
	private static Runnable openJournalAction = () -> {
	};

	private KeyBindings() {
	}

	public static void register(Runnable onOpenJournal) {
		openJournalAction = Objects.requireNonNull(onOpenJournal, "onOpenJournal");
		openJournalKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				KEY_OPEN_JOURNAL,
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_J,
				KEY_CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(KeyBindings::onEndClientTick);
	}

	public static KeyMapping getOpenJournalKey() {
		return openJournalKey;
	}

	private static void onEndClientTick(Minecraft client) {
		if (openJournalKey == null) {
			return;
		}
		while (openJournalKey.consumeClick()) {
			if (client.player != null && client.screen == null) {
				client.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.85F, 1.05F);
				openJournalAction.run();
			}
		}
	}
}
