package com.wanderersquests.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.wanderersquests.compat.DynamicModQuestGenerator;
import com.wanderersquests.compat.DynamicRewardScanner;
import com.wanderersquests.compat.DynamicSpecialQuestGenerator;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.network.ModNetworking;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.AdventurerRank;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.progression.QuestAttachments;
import com.wanderersquests.progression.QuestService;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.SpecialDifficultyTier;
import com.wanderersquests.world.NomadCabinBuilder;
import com.wanderersquests.world.VillageChiefHallBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?}
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

public final class QuestCommands {
	private static final Set<String> SPAWN_ARCHETYPES = Set.of(
			"hunter",
			"explorer",
			"gatherer",
			"village_chief"
	);

	private static final Set<String> SPAWN_CABIN_ROLES = Set.of(
			"hunter",
			"explorer",
			"gatherer"
	);

	private static final Set<String> SPAWN_CLIMATES = Set.of(
			"cold",
			"arid",
			"humid",
			"temperate",
			"dark"
	);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ALL_QUESTS = (context, builder) ->
			SharedSuggestionProvider.suggestResource(QuestManager.getInstance().getQuestsMap().keySet(), builder);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ACTIVE_OR_ALL_QUESTS = (context, builder) -> {
		try {
			ServerPlayer target = EntityArgument.getPlayer(context, "player");
			PlayerQuestData data = QuestAttachments.get(target);
			if (!data.getActiveQuests().isEmpty()) {
				return SharedSuggestionProvider.suggestResource(
						data.getActiveQuests().stream().map(ActiveQuest::getQuestId),
						builder
				);
			}
		} catch (CommandSyntaxException ignored) {
		}
		return SharedSuggestionProvider.suggestResource(QuestManager.getInstance().getQuestsMap().keySet(), builder);
	};

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ARCHETYPES = (context, builder) ->
			SharedSuggestionProvider.suggest(SPAWN_ARCHETYPES, builder);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_CABIN_ROLES = (context, builder) ->
			SharedSuggestionProvider.suggest(SPAWN_CABIN_ROLES, builder);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_CLIMATES = (context, builder) ->
			SharedSuggestionProvider.suggest(SPAWN_CLIMATES, builder);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_COMPAT_MODS = (context, builder) -> {
		Set<String> modIds = new TreeSet<>();
		for (QuestDefinition def : QuestManager.getInstance().getDynamicQuests()) {
			def.sourceModId().ifPresent(modIds::add);
		}
		return SharedSuggestionProvider.suggest(modIds, builder);
	};

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_REWARD_MODS = (context, builder) -> {
		Set<String> modIds = new TreeSet<>();
		DynamicRewardScanner.RewardPool pool = DynamicRewardScanner.getCachedPool();
		for (DynamicRewardScanner.ExternalRewardCandidate c : pool.weapons()) {
			modIds.add(c.modId());
		}
		for (DynamicRewardScanner.ExternalRewardCandidate c : pool.armorPieces()) {
			modIds.add(c.modId());
		}
		for (DynamicRewardScanner.ExternalRewardCandidate c : pool.relics()) {
			modIds.add(c.modId());
		}
		return SharedSuggestionProvider.suggest(modIds, builder);
	};

	private QuestCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
	}

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("quests")
				.then(Commands.literal("status")
						.executes(ctx -> executeStatus(ctx.getSource(), ctx.getSource().getPlayerOrException()))
						.then(Commands.argument("player", EntityArgument.player())
								.requires(source -> source.hasPermission(2))
								.executes(ctx -> executeStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
						)
				)
				.then(Commands.literal("reload")
						.requires(source -> source.hasPermission(2))
						.executes(ctx -> executeReload(ctx.getSource()))
				)
				.then(Commands.literal("refresh")
						.requires(source -> source.hasPermission(2))
						.executes(ctx -> executeRefresh(ctx.getSource()))
				)
				.then(Commands.literal("rank")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("set")
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("rank", IntegerArgumentType.integer(1, 5))
												.executes(ctx -> executeRankSet(
														ctx.getSource(),
														EntityArgument.getPlayer(ctx, "player"),
														IntegerArgumentType.getInteger(ctx, "rank")
												))
										)
								)
						)
				)
				.then(Commands.literal("reputation")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("add")
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("amount", IntegerArgumentType.integer())
												.executes(ctx -> executeReputationAdd(
														ctx.getSource(),
														EntityArgument.getPlayer(ctx, "player"),
														IntegerArgumentType.getInteger(ctx, "amount")
												))
										)
								)
						)
				)
				.then(Commands.literal("give")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("quest_id", ResourceLocationArgument.id())
										.suggests(SUGGEST_ALL_QUESTS)
										.executes(ctx -> executeGive(
												ctx.getSource(),
												EntityArgument.getPlayer(ctx, "player"),
												ResourceLocationArgument.getId(ctx, "quest_id")
										))
								)
						)
				)
				.then(Commands.literal("complete")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("quest_id", ResourceLocationArgument.id())
										.suggests(SUGGEST_ACTIVE_OR_ALL_QUESTS)
										.executes(ctx -> executeComplete(
												ctx.getSource(),
												EntityArgument.getPlayer(ctx, "player"),
												ResourceLocationArgument.getId(ctx, "quest_id")
										))
								)
						)
				)
				.then(Commands.literal("reset")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> executeReset(
										ctx.getSource(),
										EntityArgument.getPlayer(ctx, "player")
								))
						)
				)
				.then(Commands.literal("spawn")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("cabin")
								.then(Commands.argument("role", StringArgumentType.word())
										.suggests(SUGGEST_CABIN_ROLES)
										.executes(ctx -> executeSpawnCabin(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "role"),
												null
										))
										.then(Commands.argument("climate", StringArgumentType.word())
												.suggests(SUGGEST_CLIMATES)
												.executes(ctx -> executeSpawnCabin(
														ctx.getSource(),
														StringArgumentType.getString(ctx, "role"),
														StringArgumentType.getString(ctx, "climate")
												))
										)
								)
						)
						.then(Commands.literal("chief_hall")
								.executes(ctx -> executeSpawnChiefHall(ctx.getSource(), null))
								.then(Commands.argument("climate", StringArgumentType.word())
										.suggests(SUGGEST_CLIMATES)
										.executes(ctx -> executeSpawnChiefHall(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "climate")
										))
								)
						)
						.then(Commands.argument("archetype", StringArgumentType.word())
								.suggests(SUGGEST_ARCHETYPES)
								.executes(ctx -> executeSpawn(
										ctx.getSource(),
										StringArgumentType.getString(ctx, "archetype"),
										null
								))
								.then(Commands.argument("climate", StringArgumentType.word())
										.suggests(SUGGEST_CLIMATES)
										.executes(ctx -> executeSpawn(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "archetype"),
												StringArgumentType.getString(ctx, "climate")
										))
								)
						)
				)
				.then(Commands.literal("compat")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("info")
								.executes(ctx -> executeCompatInfo(ctx.getSource()))
						)
						.then(Commands.literal("list")
								.executes(ctx -> executeCompatList(ctx.getSource(), null))
								.then(Commands.argument("mod_id", StringArgumentType.word())
										.suggests(SUGGEST_COMPAT_MODS)
										.executes(ctx -> executeCompatList(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "mod_id")
										))
								)
						)
						.then(Commands.literal("special")
								.executes(ctx -> executeCompatSpecial(ctx.getSource()))
								.then(Commands.literal("preview")
										.executes(ctx -> executeCompatSpecialPreview(ctx.getSource()))
								)
						)
						.then(Commands.literal("rewards")
								.executes(ctx -> executeCompatRewards(ctx.getSource(), null))
								.then(Commands.argument("mod_id", StringArgumentType.word())
										.suggests(SUGGEST_REWARD_MODS)
										.executes(ctx -> executeCompatRewards(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "mod_id")
										))
								)
						)
				)
		);
	}

	private static int executeStatus(CommandSourceStack source, ServerPlayer target) {
		QuestService.refreshAllCollectObjectives(target);
		PlayerQuestData data = QuestAttachments.get(target);
		AdventurerRank rank = data.getAdventurerRank();

		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.status.header", target.getDisplayName())
				.withStyle(ChatFormatting.GOLD), false);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.rank",
				rank.getLevel(),
				rank.getDisplayName().withStyle(ChatFormatting.YELLOW)
		).withStyle(ChatFormatting.WHITE), false);

		Optional<AdventurerRank> nextRank = rank.getNextRank();
		if (nextRank.isPresent()) {
			AdventurerRank next = nextRank.get();
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.status.reputation_progress",
					data.getReputation(),
					next.getMinReputation(),
					next.getDisplayName()
			).withStyle(ChatFormatting.AQUA), false);
		} else {
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.status.reputation_max",
					data.getReputation()
			).withStyle(ChatFormatting.GOLD), false);
		}

		List<ActiveQuest> activeQuests = data.getActiveQuests();
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.active_header",
				activeQuests.size(),
				rank.getMaxActiveQuests()
		).withStyle(ChatFormatting.WHITE), false);

		if (activeQuests.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.status.active_none")
					.withStyle(ChatFormatting.GRAY), false);
		} else {
			for (ActiveQuest active : activeQuests) {
				Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
				Component title = optionalDef
						.<Component>map(QuestDefinition::getColoredTitle)
						.orElseGet(() -> Component.literal(active.getQuestId().toString()));
				Component rarity = optionalDef
						.<Component>map(def -> def.rarity().getDisplayName())
						.orElseGet(() -> Component.literal("?"));
				String progressSummary = formatObjectiveProgress(active, optionalDef);
				Component badge = active.isReadyToTurnIn()
						? Component.translatable("command.wanderers_quests.status.ready_badge").withStyle(ChatFormatting.GREEN)
						: Component.translatable("command.wanderers_quests.status.in_progress_badge").withStyle(ChatFormatting.YELLOW);

				source.sendSuccess(() -> Component.translatable(
						"command.wanderers_quests.status.active_entry",
						title,
						rarity,
						progressSummary,
						badge
				), false);
			}
		}

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.completed_total",
				data.getTotalCompletedQuests()
		).withStyle(ChatFormatting.GRAY), false);

		return 1;
	}

	private static String formatObjectiveProgress(ActiveQuest active, Optional<QuestDefinition> optionalDef) {
		if (optionalDef.isEmpty()) {
			return active.getObjectiveProgressAsList().stream()
					.map(String::valueOf)
					.collect(Collectors.joining(", "));
		}
		List<QuestObjective> objectives = optionalDef.get().objectives();
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < objectives.size(); i++) {
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(active.getProgress(i)).append('/').append(objectives.get(i).count());
		}
		return sb.toString();
	}

	private static int executeReload(CommandSourceStack source) {
		ModConfig.load();
		QuestManager manager = QuestManager.getInstance();
		manager.reload(source.getServer().getResourceManager());
		int totalCount = manager.regenerateExternalQuests(source.getServer());
		int staticCount = manager.getStaticQuestCount();
		int dynamicCount = manager.getDynamicQuestCount();
		QuestService.forceRefreshAllBoards();
		QuestService.purgeOrphanQuestsForAll(source.getServer());
		ModNetworking.syncAllPlayers(source.getServer());
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.reload.success_detailed",
				staticCount,
				dynamicCount,
				totalCount
		).withStyle(ChatFormatting.GREEN), true);
		return totalCount;
	}

	private static int executeRefresh(CommandSourceStack source) {
		QuestService.forceRefreshAllBoards();
		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.refresh.success")
				.withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeCompatInfo(CommandSourceStack source) {
		QuestManager manager = QuestManager.getInstance();
		ModConfig config = ModConfig.get();
		DynamicModQuestGenerator.GenerationReport report = manager.getLastCompatReport();

		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.info.header")
				.withStyle(ChatFormatting.GOLD), false);

		if (!config.enableExternalModQuests || !report.enabled()) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.info.disabled")
					.withStyle(ChatFormatting.YELLOW), false);
			return 1;
		}

		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.info.enabled")
				.withStyle(ChatFormatting.GREEN), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.info.summary",
				report.detectedModsCount(),
				report.quests().size(),
				manager.getStaticQuestCount()
		).withStyle(ChatFormatting.WHITE), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.info.categories",
				report.mobCount(),
				report.bossCount(),
				report.biomeCount(),
				report.structureCount()
		).withStyle(ChatFormatting.AQUA), false);

		Map<QuestRarity, Integer> byRarity = report.countByRarity();
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.info.rarities",
				byRarity.getOrDefault(QuestRarity.COMMON, 0),
				byRarity.getOrDefault(QuestRarity.UNCOMMON, 0),
				byRarity.getOrDefault(QuestRarity.RARE, 0),
				byRarity.getOrDefault(QuestRarity.EPIC, 0),
				byRarity.getOrDefault(QuestRarity.LEGENDARY, 0)
		).withStyle(ChatFormatting.GRAY), false);

		if (report.hitPerModLimit() || report.hitTotalLimit()) {
			String hitDetails = (report.hitPerModLimit() && report.hitTotalLimit())
					? "maxExternalQuestsPerMod, maxTotalExternalQuests"
					: (report.hitPerModLimit() ? "maxExternalQuestsPerMod" : "maxTotalExternalQuests");
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.info.limits_hit",
					hitDetails,
					config.maxExternalQuestsPerMod,
					config.maxTotalExternalQuests
			).withStyle(ChatFormatting.YELLOW), false);
		} else {
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.info.limits_ok",
					config.maxExternalQuestsPerMod,
					config.maxTotalExternalQuests
			).withStyle(ChatFormatting.GREEN), false);
		}

		return 1;
	}

	private static int executeCompatList(CommandSourceStack source, String modIdFilter) {
		List<QuestDefinition> dynamicQuests = QuestManager.getInstance().getDynamicQuests();
		String normalizedFilter = (modIdFilter == null || modIdFilter.isBlank())
				? null
				: modIdFilter.trim().toLowerCase(Locale.ROOT);

		List<QuestDefinition> filtered = normalizedFilter == null
				? dynamicQuests
				: dynamicQuests.stream()
						.filter(def -> def.sourceModId()
								.map(id -> id.toLowerCase(Locale.ROOT).equals(normalizedFilter))
								.orElse(false))
						.toList();

		if (filtered.isEmpty()) {
			if (normalizedFilter == null) {
				source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.list.empty")
						.withStyle(ChatFormatting.GRAY), false);
			} else {
				source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.list.empty_mod", normalizedFilter)
						.withStyle(ChatFormatting.GRAY), false);
			}
			return 0;
		}

		if (normalizedFilter == null) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.list.header", filtered.size())
					.withStyle(ChatFormatting.GOLD), false);
		} else {
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.list.header_mod",
					normalizedFilter,
					filtered.size()
			).withStyle(ChatFormatting.GOLD), false);
		}

		for (QuestDefinition def : filtered) {
			String objType = def.objectives().isEmpty() ? "-" : def.objectives().get(0).type().name();
			String objTarget = def.objectives().isEmpty() ? "-" : def.objectives().get(0).target();
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.list.entry",
					Component.literal(def.id().toString()).withStyle(ChatFormatting.WHITE),
					def.rarity().getDisplayName(),
					Component.literal(objType).withStyle(ChatFormatting.AQUA),
					Component.literal(objTarget).withStyle(ChatFormatting.GRAY)
			), false);
		}

		return filtered.size();
	}

	private static int executeCompatSpecial(CommandSourceStack source) {
		DynamicSpecialQuestGenerator.SpecialScanReport report = DynamicSpecialQuestGenerator.getLastScanReport();
		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.special.header")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.special.bosses",
				report.totalBosses(), report.vanillaBosses(), report.externalBosses()
		).withStyle(ChatFormatting.RED), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.special.elites",
				report.totalElites(), report.vanillaElites(), report.externalElites()
		).withStyle(ChatFormatting.GOLD), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.special.structures",
				report.totalStructures(), report.vanillaStructures(), report.externalStructures()
		).withStyle(ChatFormatting.AQUA), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.special.crafts",
				report.totalCrafts(), report.vanillaCrafts(), report.externalCrafts()
		).withStyle(ChatFormatting.GREEN), false);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.special.total",
				report.totalAll()
		).withStyle(ChatFormatting.GRAY), false);
		return report.totalAll();
	}

	private static int executeCompatSpecialPreview(CommandSourceStack source) {
		List<QuestDefinition> previewBatch = DynamicSpecialQuestGenerator.generateBatchForNpc(
				UUID.randomUUID(),
				3,
				source.getServer().registryAccess(),
				ModConfig.get()
		);
		if (previewBatch.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.special.preview_empty")
					.withStyle(ChatFormatting.YELLOW), false);
			return 0;
		}

		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.special.preview_header")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
		for (QuestDefinition def : previewBatch) {
			QuestObjective obj = def.objectives().get(0);
			Component tierComp = def.getSpecialTierEnum()
					.<Component>map(SpecialDifficultyTier::getDisplayName)
					.orElseGet(() -> Component.literal("Tier ?"));
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.special.preview_entry",
					tierComp,
					Component.literal(obj.type().name()).withStyle(ChatFormatting.AQUA),
					obj.count(),
					Component.literal(obj.target()).withStyle(ChatFormatting.WHITE),
					def.rewards().xp(),
					def.rewards().reputation()
			), false);
		}
		return previewBatch.size();
	}

	private static int executeCompatRewards(CommandSourceStack source, String modIdFilter) {
		DynamicRewardScanner.RewardPool pool = DynamicRewardScanner.getCachedPool();
		String normalized = (modIdFilter == null || modIdFilter.isBlank())
				? null
				: modIdFilter.trim().toLowerCase(Locale.ROOT);

		List<DynamicRewardScanner.ExternalRewardCandidate> weapons = pool.weapons().stream()
				.filter(c -> normalized == null || c.modId().equals(normalized))
				.toList();
		List<DynamicRewardScanner.ExternalRewardCandidate> armor = pool.armorPieces().stream()
				.filter(c -> normalized == null || c.modId().equals(normalized))
				.toList();
		List<DynamicRewardScanner.ExternalArmorSet> sets = pool.fullArmorSets().stream()
				.filter(s -> normalized == null || s.modId().equals(normalized))
				.toList();
		List<DynamicRewardScanner.ExternalRewardCandidate> relics = pool.relics().stream()
				.filter(c -> normalized == null || c.modId().equals(normalized))
				.toList();

		if (normalized == null) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.rewards.header")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		} else {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.compat.rewards.header_mod", normalized)
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		}

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.compat.rewards.summary",
				weapons.size(),
				armor.size(),
				sets.size(),
				relics.size()
		).withStyle(ChatFormatting.AQUA), false);

		int shown = 0;
		for (DynamicRewardScanner.ExternalArmorSet set : sets) {
			if (shown >= 8) {
				break;
			}
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.rewards.set_entry",
					set.setKey(),
					set.highestRarity().name(),
					String.format(Locale.ROOT, "%.1f", set.totalArmor())
			).withStyle(ChatFormatting.LIGHT_PURPLE), false);
			shown++;
		}

		int weaponShown = 0;
		for (DynamicRewardScanner.ExternalRewardCandidate w : weapons) {
			if (weaponShown >= 8) {
				break;
			}
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.rewards.weapon_entry",
					w.itemId().toString(),
					w.rarity().name(),
					String.format(Locale.ROOT, "%.1f", w.attackDamage())
			).withStyle(ChatFormatting.RED), false);
			weaponShown++;
		}

		int armorShown = 0;
		for (DynamicRewardScanner.ExternalRewardCandidate a : armor) {
			if (armorShown >= 8) {
				break;
			}
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.compat.rewards.armor_entry",
					a.itemId().toString(),
					a.rarity().name(),
					String.format(Locale.ROOT, "%.1f", a.armor())
			).withStyle(ChatFormatting.GREEN), false);
			armorShown++;
		}

		return weapons.size() + armor.size() + sets.size() + relics.size();
	}

	private static int executeRankSet(CommandSourceStack source, ServerPlayer target, int rankLevel) {
		AdventurerRank rank = QuestService.setPlayerRank(target, rankLevel);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.rank.set",
				target.getDisplayName(),
				rank.getLevel(),
				rank.getDisplayName(),
				rank.getMinReputation()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeReputationAdd(CommandSourceStack source, ServerPlayer target, int amount) {
		PlayerQuestData updated = QuestService.addPlayerReputation(target, amount);
		String signedAmount = amount >= 0 ? "+" + amount : String.valueOf(amount);
		AdventurerRank currentRank = updated.getAdventurerRank();

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.reputation.add",
				target.getDisplayName(),
				signedAmount,
				updated.getReputation(),
				currentRank.getLevel(),
				currentRank.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeGive(CommandSourceStack source, ServerPlayer target, ResourceLocation questId) {
		QuestService.ActionResult result = QuestService.forceGiveQuest(target, questId);
		if (!result.success()) {
			source.sendFailure(result.message());
			return 0;
		}

		if (source.getEntity() != target) {
			target.sendSystemMessage(result.message());
		}

		Component title = QuestManager.getInstance().getQuest(questId)
				.<Component>map(QuestDefinition::getColoredTitle)
				.orElseGet(() -> Component.literal(questId.toString()));

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.give.success",
				title,
				target.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeComplete(CommandSourceStack source, ServerPlayer target, ResourceLocation questId) {
		QuestService.ActionResult result = QuestService.completeQuestCommand(target, questId);
		if (!result.success()) {
			source.sendFailure(result.message());
			return 0;
		}

		Component title = QuestManager.getInstance().getQuest(questId)
				.<Component>map(QuestDefinition::getColoredTitle)
				.orElseGet(() -> Component.literal(questId.toString()));

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.complete.success",
				title,
				target.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeReset(CommandSourceStack source, ServerPlayer target) {
		QuestService.resetPlayer(target);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.reset.success",
				target.getDisplayName()
		).withStyle(ChatFormatting.YELLOW), true);
		return 1;
	}

	private static int executeSpawn(CommandSourceStack source, String rawArchetype, String rawClimate) {
		Optional<NpcArchetype> optionalArchetype = NpcArchetype.fromId(rawArchetype);
		if (optionalArchetype.isEmpty()) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.invalid_archetype", rawArchetype));
			return 0;
		}

		NpcArchetype archetype = optionalArchetype.get();
		ServerLevel level = source.getLevel();
		Vec3 pos = source.getPosition();
		BlockPos blockPos = BlockPos.containing(pos);
		float yaw = source.getRotation().y;

		BiomeClimate climate;
		if (rawClimate != null && !rawClimate.isBlank()) {
			Optional<BiomeClimate> optionalClimate = BiomeClimate.fromId(rawClimate);
			if (optionalClimate.isEmpty()) {
				source.sendFailure(Component.translatable("command.wanderers_quests.spawn.invalid_climate", rawClimate));
				return 0;
			}
			climate = optionalClimate.get();
		} else {
			climate = ModConfig.get().enableBiomeAdaptation
					? BiomeClimate.fromBiome(level.getBiome(blockPos))
					: BiomeClimate.TEMPERATE;
		}

		//? if >=1.21.2 {
		/*GuildNpcEntity npc = ModEntities.GUILD_NPC.create(level, EntitySpawnReason.COMMAND);*/
		//?} else {
		GuildNpcEntity npc = ModEntities.GUILD_NPC.create(level);
		//?}
		if (npc == null) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.failed"));
			return 0;
		}

		//? if >=1.21.5 {
		/*npc.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);*/
		//?} else {
		npc.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
		//?}
		npc.setYHeadRot(yaw);
		npc.setYBodyRot(yaw);
		npc.setArchetype(archetype);
		npc.setBiomeClimate(climate);
		npc.applyAppearanceFromConfig();
		npc.setHomePos(blockPos);
		npc.setPersistenceRequired();

		if (!level.addFreshEntity(npc)) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.failed"));
			return 0;
		}

		level.sendParticles(
				ParticleTypes.HAPPY_VILLAGER,
				pos.x,
				pos.y + 1.0D,
				pos.z,
				15,
				0.35D,
				0.6D,
				0.35D,
				0.05D
		);
		level.playSound(
				null,
				pos.x,
				pos.y,
				pos.z,
				SoundEvents.VILLAGER_CELEBRATE,
				SoundSource.NEUTRAL,
				0.8F,
				1.05F
		);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.spawn.success_with_climate",
				npc.getDisplayName(),
				archetype.getId(),
				climate.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeSpawnCabin(CommandSourceStack source, String rawRole, String rawClimate) {
		Optional<NpcArchetype> optionalRole = NpcArchetype.fromId(rawRole);
		if (optionalRole.isEmpty() || optionalRole.get().isVillageChief()) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn_cabin.invalid_role", rawRole));
			return 0;
		}
		NpcArchetype role = optionalRole.get();
		ServerLevel level = source.getLevel();
		Vec3 pos = source.getPosition();
		Direction lookDir = Direction.fromYRot(source.getRotation().y);
		if (!lookDir.getAxis().isHorizontal()) {
			lookDir = Direction.NORTH;
		}
		Direction cabinFacing = lookDir.getOpposite();

		BlockPos basePos = BlockPos.containing(pos).relative(lookDir, 8);
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, basePos.getX(), basePos.getZ()) - 1;
		int originY = Math.abs(surfaceY - basePos.getY()) <= 10 ? surfaceY : basePos.getY() - 1;
		BlockPos cabinOrigin = new BlockPos(basePos.getX(), originY, basePos.getZ());

		BiomeClimate climate;
		if (rawClimate != null && !rawClimate.isBlank()) {
			Optional<BiomeClimate> optionalClimate = BiomeClimate.fromId(rawClimate);
			if (optionalClimate.isEmpty()) {
				source.sendFailure(Component.translatable("command.wanderers_quests.spawn.invalid_climate", rawClimate));
				return 0;
			}
			climate = optionalClimate.get();
		} else {
			climate = ModConfig.get().enableBiomeAdaptation
					? BiomeClimate.fromBiome(level.getBiome(cabinOrigin))
					: BiomeClimate.TEMPERATE;
		}

		NomadCabinBuilder.buildCabin(level, cabinOrigin, cabinFacing, climate, role, null, true, true);
		level.playSound(
				null,
				cabinOrigin.getX() + 0.5D,
				cabinOrigin.getY() + 1.0D,
				cabinOrigin.getZ() + 0.5D,
				SoundEvents.WOOD_PLACE,
				SoundSource.BLOCKS,
				1.0F,
				0.9F
		);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.spawn_cabin.success",
				role.getTitleDisplayName(),
				climate.getDisplayName(),
				cabinOrigin.getX(),
				cabinOrigin.getY(),
				cabinOrigin.getZ()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeSpawnChiefHall(CommandSourceStack source, String rawClimate) {
		ServerLevel level = source.getLevel();
		Vec3 pos = source.getPosition();
		Direction lookDir = Direction.fromYRot(source.getRotation().y);
		if (!lookDir.getAxis().isHorizontal()) {
			lookDir = Direction.NORTH;
		}
		Direction hallFacing = lookDir.getOpposite();

		BlockPos basePos = BlockPos.containing(pos).relative(lookDir, 11);
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, basePos.getX(), basePos.getZ()) - 1;
		int originY = Math.abs(surfaceY - basePos.getY()) <= 10 ? surfaceY : basePos.getY() - 1;
		BlockPos hallOrigin = new BlockPos(basePos.getX(), originY, basePos.getZ());

		BiomeClimate climate;
		if (rawClimate != null && !rawClimate.isBlank()) {
			Optional<BiomeClimate> optionalClimate = BiomeClimate.fromId(rawClimate);
			if (optionalClimate.isEmpty()) {
				source.sendFailure(Component.translatable("command.wanderers_quests.spawn.invalid_climate", rawClimate));
				return 0;
			}
			climate = optionalClimate.get();
		} else {
			climate = ModConfig.get().enableBiomeAdaptation
					? BiomeClimate.fromBiome(level.getBiome(hallOrigin))
					: BiomeClimate.TEMPERATE;
		}

		VillageChiefHallBuilder.buildHall(level, hallOrigin, hallFacing, climate, true, true);
		level.playSound(
				null,
				hallOrigin.getX() + 0.5D,
				hallOrigin.getY() + 2.0D,
				hallOrigin.getZ() + 0.5D,
				SoundEvents.BELL_RESONATE,
				SoundSource.BLOCKS,
				1.0F,
				0.95F
		);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.spawn_chief_hall.success",
				climate.getDisplayName(),
				hallOrigin.getX(),
				hallOrigin.getY(),
				hallOrigin.getZ()
		).withStyle(ChatFormatting.GOLD), true);
		return 1;
	}
}
