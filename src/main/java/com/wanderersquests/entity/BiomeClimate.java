package com.wanderersquests.entity;

import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum BiomeClimate {
	COLD("cold"),
	ARID("arid"),
	HUMID("humid"),
	TEMPERATE("temperate"),
	DARK("dark");

	private static final TagKey<Biome> C_IS_COLD = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_cold"));
	private static final TagKey<Biome> C_IS_SNOWY = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_snowy"));
	private static final TagKey<Biome> C_IS_ICY = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_icy"));
	private static final TagKey<Biome> C_IS_DESERT = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_desert"));
	private static final TagKey<Biome> C_IS_BADLANDS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_badlands"));
	private static final TagKey<Biome> C_IS_SAVANNA = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_savanna"));
	private static final TagKey<Biome> C_IS_DRY = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_dry"));
	private static final TagKey<Biome> C_IS_JUNGLE = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_jungle"));
	private static final TagKey<Biome> C_IS_SWAMP = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_swamp"));
	private static final TagKey<Biome> C_IS_SPOOKY = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_spooky"));

	private static final List<String> DARK_PATH_TOKENS = List.of(
			"dark_forest", "pale_garden", "spooky", "deep_dark", "shadow", "haunted", "ominous", "sculk", "cursed", "dread"
	);
	private static final List<String> COLD_PATH_TOKENS = List.of(
			"snow", "frozen", "ice", "icy", "glacial", "glacier", "tundra", "frost", "arctic", "alpine", "blizzard"
	);
	private static final List<String> ARID_PATH_TOKENS = List.of(
			"desert", "badlands", "savanna", "mesa", "dune", "arid", "outback", "wasteland", "canyon"
	);
	private static final List<String> HUMID_PATH_TOKENS = List.of(
			"jungle", "swamp", "mangrove", "rainforest", "bayou", "marsh", "bog", "fen", "tropics", "wetland"
	);

	private final String id;
	private final ResourceLocation baseTextureLocation;

	BiomeClimate(String id) {
		this.id = id;
		this.baseTextureLocation = WanderersQuestsMod.id("textures/entity/nomad_base_" + id + ".png");
	}

	public String getId() {
		return id;
	}

	public ResourceLocation getBaseTextureLocation() {
		return baseTextureLocation;
	}

	public String getTranslationKey() {
		return "climate.wanderers_quests." + id;
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey());
	}

	public static Optional<BiomeClimate> fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (BiomeClimate climate : values()) {
			if (climate.id.equals(normalized) || climate.name().equalsIgnoreCase(normalized)) {
				return Optional.of(climate);
			}
		}
		return Optional.empty();
	}

	public static BiomeClimate fromIdOrDefault(String raw) {
		return fromId(raw).orElse(TEMPERATE);
	}

	/**
	 * Universal biome climate classifier compatible with Vanilla and external worldgen mods
	 * (Terralith, Biomes O' Plenty, etc.).
	 */
	public static BiomeClimate fromBiome(Holder<Biome> biomeHolder) {
		if (biomeHolder == null || !biomeHolder.isBound()) {
			return TEMPERATE;
		}

		String path = biomeHolder.unwrapKey()
				.map(key -> key.location().getPath().toLowerCase(Locale.ROOT))
				.orElse("");

		// 1. Priority: conventional/vanilla tags + biome path keywords
		if (biomeHolder.is(C_IS_SPOOKY) || containsAny(path, DARK_PATH_TOKENS)) {
			return DARK;
		}
		if (biomeHolder.is(C_IS_COLD) || biomeHolder.is(C_IS_SNOWY) || biomeHolder.is(C_IS_ICY)
				|| containsAny(path, COLD_PATH_TOKENS)) {
			return COLD;
		}
		if (biomeHolder.is(C_IS_DESERT) || biomeHolder.is(C_IS_BADLANDS) || biomeHolder.is(C_IS_SAVANNA)
				|| biomeHolder.is(BiomeTags.IS_BADLANDS) || biomeHolder.is(BiomeTags.IS_SAVANNA)
				|| containsAny(path, ARID_PATH_TOKENS)) {
			return ARID;
		}
		if (biomeHolder.is(C_IS_JUNGLE) || biomeHolder.is(C_IS_SWAMP) || biomeHolder.is(BiomeTags.IS_JUNGLE)
				|| containsAny(path, HUMID_PATH_TOKENS)) {
			return HUMID;
		}

		// 2. Universal fallback by biome base temperature and precipitation
		Biome biome = biomeHolder.value();
		float temperature = biome.getBaseTemperature();
		boolean hasPrecipitation = biome.hasPrecipitation();
		Biome.Precipitation precipitation = getPrecipitation(biome);

		if (temperature <= 0.15F || precipitation == Biome.Precipitation.SNOW) {
			return COLD;
		}
		if (temperature >= 1.0F && (!hasPrecipitation || biomeHolder.is(C_IS_DRY))) {
			return ARID;
		}
		if (temperature >= 0.8F && hasPrecipitation) {
			return HUMID;
		}
		return TEMPERATE;
	}

	private static Biome.Precipitation getPrecipitation(Biome biome) {
		//? if >=1.21.2 {
		/*return biome.getPrecipitationAt(BlockPos.ZERO, 63);*/
		//?} else {
		return biome.getPrecipitationAt(BlockPos.ZERO);
		//?}
	}

	private static boolean containsAny(String path, List<String> tokens) {
		if (path.isEmpty()) {
			return false;
		}
		for (String token : tokens) {
			if (path.contains(token)) {
				return true;
			}
		}
		return false;
	}
}
