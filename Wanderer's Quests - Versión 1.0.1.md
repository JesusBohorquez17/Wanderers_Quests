# **Wanderer's Quests — Versión 1.0.1 (Expansión de Misiones)**

Especificación técnica y catálogo completo de las 40 nuevas misiones data-driven que se añadirán en la actualización 1.0.1 de Wanderer's Quests (llevando el catálogo de 10 a 50 misiones totales) para Fabric 1.21.x.

# **1\. Ficha de la Actualización (v1.0.1)**

| Campo | Valor |
| :---- | :---- |
| Mod | Wanderer's Quests (`wanderers_quests`) |
| Versión objetivo | `1.0.1` |
| Compatibilidad | Fabric Loader \+ Fabric API — Minecraft 1.21.x (1.21.1, 1.21.4 y targets configurados en Stonecutter) |
| Tipo de actualización | Expansión de contenido data-driven (JSON \+ traducciones `es_es.json` / `en_us.json` \+ incremento de versión) |
| Misiones existentes (v1.0.0 / MVP) | 10 misiones base (se conservan intactas, sin duplicar IDs) |
| Nuevas misiones (v1.0.1) | 40 misiones nuevas (8 por cada una de las 5 rarezas) |
| Total de misiones tras v1.0.1 | 50 misiones jugables |
| Cobertura de objetivos | `KILL_ENTITY`, `COLLECT_ITEM`, `VISIT_BIOME`, `VISIT_STRUCTURE`, `KILL_BOSS` y contratos multi-objetivo |
| Cobertura de arquetipos | `any`, `explorer`, `hunter`, `cartographer` y `merchant` |

# **2\. Reglas de Implementación para Google Antigravity**

1. **Conservar el catálogo base intacto:** Mantener sin modificar ni duplicar las 10 misiones existentes (`common_zombie_hunt`, `common_oak_gather`, `uncommon_iron_supply`, `uncommon_skeleton_purge`, `rare_outpost_scout`, `rare_blaze_harvest`, `epic_bastion_raid`, `epic_elder_guardian_slay`, `legendary_wither_bounty`, `legendary_warden_contract`).  
2. **Ruta de archivos JSON:** Crear cada nueva misión en `src/main/resources/data/wanderers_quests/quests/<rarity_lowercase>/<quest_id>.json` respetando exactamente el `Codec` de `QuestDefinition` (campos: `id`, `rarity`, `min_rank`, `archetype`, `title_key`, `description_key`, `objectives`, `rewards`).  
3. **Convención de claves de traducción:** Usar siempre `quest.wanderers_quests.<quest_id>.title` para `title_key` y `quest.wanderers_quests.<quest_id>.description` para `description_key`. Añadir las 80 nuevas claves (título y descripción por cada misión) tanto en `es_es.json` como en `en_us.json` con paridad del 100%, y verificar que todos los biomas, estructuras, ítems y entidades referenciados tengan formato legible en `QuestTextFormatter`.  
4. **Compatibilidad 1.21.1 – 1.21.4+:** Todos los IDs de entidades, ítems, biomas y estructuras definidos en este documento existen de forma nativa desde Minecraft 1.21.1 en adelante (incluyendo contenido de 1.21 como `minecraft:trial_chambers`, `minecraft:breeze`, `minecraft:bogged`, `minecraft:breeze_rod`, `minecraft:trial_key` y `minecraft:ominous_trial_key`). No usar ítems exclusivos de versiones posteriores a 1.21.1 para mantener compatibilidad total en todos los targets de Stonecutter.  
5. **Soporte multi-objetivo:** Varias misiones de esta actualización incluyen 2 o 3 objetivos dentro del array `objectives`. Verificar que `QuestService`, `QuestEventListeners`, `NpcContractScreen`, `QuestJournalScreen` y `QuestHudOverlay` procesen, muestren y validen correctamente todos los objetivos simultáneos sin truncar texto ni solapar líneas.  
6. **Incremento de versión:** Actualizar `mod_version` a `1.0.1` en `gradle.properties` (y propiedades de Stonecutter si aplica).  
7. **Verificación obligatoria:** Ejecutar la compilación multi-versión (`./gradlew chiseledBuild` o `./gradlew build`) y verificar en juego que `/quests reload` reporte exactamente **50 misiones cargadas** con 0 errores de parseo JSON y 0 claves de traducción faltantes.

# **3\. Distribución y Balance del Nuevo Catálogo (40 Misiones)**

| Rareza | Rango Mínimo | Nuevas | Total con MVP | Reputación / XP Base | Enfoque de Diseño |
| :---- | :---- | :---- | :---- | :---- | :---- |
| Común (`COMMON`) | 1 (Novato) | 8 | 10 | \+10 Rep / 50 XP | Supervivencia inicial, mobs nocturnos básicos, recolección accesible y exploración cercana |
| Poco Común (`UNCOMMON`) | 2 (Bronce) | 8 | 10 | \+25 Rep / 120 XP | Mobs especiales del Overworld, cuevas exuberantes, primeras estructuras y primer contrato multi-objetivo |
| Rara (`RARE`) | 3 (Plata) | 8 | 10 | \+60 Rep / 250 XP | Incursiones al Nether, biomas hostiles, pantanos con Bogged y entrada a Trial Chambers (1.21) |
| Épica (`EPIC`) | 4 (Oro) | 8 | 10 | \+150 Rep / 500 XP | Asaltos a estructuras mayores (Monumento, Mansión, Ciudad Antigua), enemigos élite y recolección de alto valor |
| Legendaria (`LEGENDARY`) | 5 (Maestro) | 8 | 10 | \+400 Rep / 1200 XP | Jefes finales (Ender Dragon, doble boss), expediciones al End, maestría de Trial Chambers y retos combinados de 3 objetivos |

# **4\. Catálogo Completo de Nuevas Misiones — Versión 1.0.1**

## **4.1 Misiones Comunes (`COMMON` — Rango 1, \+10 Rep, 50 XP)**

Carpeta: `data/wanderers_quests/quests/common/`

| ID de Misión | Título Sugerido (ES) | Arquetipo | Objetivo(s) (Tipo, Target, Cantidad) | Recompensa en Ítems | Notas |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `common_spider_clearing` | Limpieza de Telarañas | `hunter` | `KILL_ENTITY`: 8 `minecraft:spider` | 2 `minecraft:emerald`, 6 `minecraft:arrow`, 2 `minecraft:cooked_porkchop` | Caza nocturna básica |
| `common_creeper_watch` | Vigía de Creepers | `hunter` | `KILL_ENTITY`: 5 `minecraft:creeper` | 3 `minecraft:emerald`, 8 `minecraft:torch` | Control de amenazas explosivas |
| `common_coal_delivery` | Suministro de Carbón | `merchant` | `COLLECT_ITEM`: 24 `minecraft:coal` | 2 `minecraft:emerald`, 6 `minecraft:bread` | Combustible para fogatas del gremio |
| `common_wheat_harvest` | Cosecha para el Campamento | `merchant` | `COLLECT_ITEM`: 32 `minecraft:wheat` | 2 `minecraft:emerald`, 4 `minecraft:baked_potato` | Víveres agrícolas básicos |
| `common_cobblestone_order` | Piedra para Refuerzos | `merchant` | `COLLECT_ITEM`: 64 `minecraft:cobblestone` | 2 `minecraft:emerald`, 2 `minecraft:iron_ingot` | Material de construcción inicial |
| `common_leather_tanning` | Encargo de Curtidor | `any` | `COLLECT_ITEM`: 10 `minecraft:leather` | 3 `minecraft:emerald`, 4 `minecraft:apple` | Útil para fabricar diarios y equipo |
| `common_cherry_grove_walk` | Sendero de los Cerezos | `cartographer` | `VISIT_BIOME`: 1 `minecraft:cherry_grove` | 3 `minecraft:emerald`, 4 `minecraft:cooked_salmon` | Primera misión de bioma |
| `common_ruined_portal_survey` | Inspección de Portal en Ruinas | `explorer` | `VISIT_STRUCTURE`: 1 `minecraft:ruined_portal` | 3 `minecraft:emerald`, 2 `minecraft:gold_ingot` | Primera estructura introductoria |

## **4.2 Misiones Poco Comunes (`UNCOMMON` — Rango 2, \+25 Rep, 120 XP)**

Carpeta: `data/wanderers_quests/quests/uncommon/`

| ID de Misión | Título Sugerido (ES) | Arquetipo | Objetivo(s) (Tipo, Target, Cantidad) | Recompensa en Ítems | Notas |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `uncommon_drowned_patrol` | Patrulla Costera | `hunter` | `KILL_ENTITY`: 12 `minecraft:drowned` | 5 `minecraft:emerald`, 4 `minecraft:cooked_salmon`, 2 `minecraft:copper_ingot` | Caza en ríos y océanos |
| `uncommon_witch_bounty` | Contrato contra Brujas | `hunter` | `KILL_ENTITY`: 4 `minecraft:witch` | 6 `minecraft:emerald`, 4 `minecraft:glowstone_dust`, 2 `minecraft:golden_carrot` | Enemigo raro de pantanos/cuevas |
| `uncommon_phantom_skies` | Cielos Despejados | `hunter` | `KILL_ENTITY`: 6 `minecraft:phantom` | 6 `minecraft:emerald`, 2 `minecraft:phantom_membrane`, 8 `minecraft:arrow` | Combate nocturno aéreo |
| `uncommon_copper_foundry` | Fundición de Cobre | `merchant` | `COLLECT_ITEM`: 32 `minecraft:copper_ingot` | 5 `minecraft:emerald`, 4 `minecraft:iron_ingot` | Minería temprana/intermedia |
| `uncommon_amethyst_collector` | Cristales de Geoda | `merchant` | `COLLECT_ITEM`: 16 `minecraft:amethyst_shard` | 6 `minecraft:emerald`, 6 `minecraft:lapis_lazuli` | Exploración subterránea |
| `uncommon_lush_caves_expedition` | Cartografía de Cuevas Frondosas | `cartographer` | `VISIT_BIOME`: 1 `minecraft:lush_caves` | 6 `minecraft:emerald`, 16 `minecraft:torch`, 4 `minecraft:golden_carrot` | Exploración de bioma subterráneo |
| `uncommon_desert_pyramid_scout` | Reconocimiento de Pirámide | `cartographer` | `VISIT_STRUCTURE`: 1 `minecraft:desert_pyramid` | 7 `minecraft:emerald`, 3 `minecraft:gold_ingot` | Estructura clásica del desierto |
| `uncommon_shipwreck_salvage` | Rescate de Naufragio | `explorer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:shipwreck`2\. `COLLECT_ITEM`: 8 `minecraft:iron_ingot` | 7 `minecraft:emerald`, 1 `minecraft:nautilus_shell` | Primer contrato combinado (exploración \+ entrega) |

## **4.3 Misiones Raras (`RARE` — Rango 3, \+60 Rep, 250 XP)**

Carpeta: `data/wanderers_quests/quests/rare/`

| ID de Misión | Título Sugerido (ES) | Arquetipo | Objetivo(s) (Tipo, Target, Cantidad) | Recompensa en Ítems | Notas |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `rare_enderman_hunt` | Cazador de Sombras | `hunter` | `KILL_ENTITY`: 10 `minecraft:enderman` | 12 `minecraft:emerald`, 4 `minecraft:ender_pearl`, 4 `minecraft:experience_bottle` | Preparación para el End |
| `rare_ghast_sniping` | Duelo en los Cielos del Nether | `hunter` | `KILL_ENTITY`: 5 `minecraft:ghast` | 12 `minecraft:emerald`, 2 `minecraft:ghast_tear`, 16 `minecraft:spectral_arrow` | Combate a distancia en el Nether |
| `rare_bogged_swamp_purge` | Purga del Pantano Venenoso | `hunter` | `KILL_ENTITY`: 12 `minecraft:bogged` | 11 `minecraft:emerald`, 1 `minecraft:golden_apple`, 12 `minecraft:arrow` | Aprovecha mob de Minecraft 1.21 |
| `rare_gold_reserve` | Reserva de Oro del Gremio | `merchant` | `COLLECT_ITEM`: 24 `minecraft:gold_ingot` | 12 `minecraft:emerald`, 1 `minecraft:diamond`, 6 `minecraft:golden_carrot` | Suministro valioso de minería/Nether |
| `rare_nether_quartz_shipment` | Cargamento de Cuarzo | `merchant` | `COLLECT_ITEM`: 48 `minecraft:quartz` | 10 `minecraft:emerald`, 6 `minecraft:experience_bottle` | Recolección en el Nether |
| `rare_crimson_forest_mapping` | Mapa del Bosque Carmesí | `cartographer` | `VISIT_BIOME`: 1 `minecraft:crimson_forest` | 11 `minecraft:emerald`, 1 `minecraft:golden_apple`, 4 `minecraft:obsidian` | Exploración de bioma del Nether |
| `rare_nether_fortress_recon` | Reconocimiento de Fortaleza | `explorer` | `VISIT_STRUCTURE`: 1 `minecraft:fortress` | 14 `minecraft:emerald`, 2 `minecraft:blaze_rod`, 1 `minecraft:golden_apple` | Localización de Fortaleza del Nether |
| `rare_trial_chambers_entry` | Prueba de las Cámaras | `explorer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:trial_chambers`2\. `KILL_ENTITY`: 4 `minecraft:breeze` | 15 `minecraft:emerald`, 1 `minecraft:trial_key`, 8 `minecraft:wind_charge` | Contenido nativo 1.21 (Trial Chambers \+ Breeze) |

## **4.4 Misiones Épicas (`EPIC` — Rango 4, \+150 Rep, 500 XP)**

Carpeta: `data/wanderers_quests/quests/epic/`

| ID de Misión | Título Sugerido (ES) | Arquetipo | Objetivo(s) (Tipo, Target, Cantidad) | Recompensa en Ítems | Notas |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `epic_wither_skeleton_crusade` | Cruzada de la Fortaleza | `hunter` | `KILL_ENTITY`: 20 `minecraft:wither_skeleton` | 24 `minecraft:emerald`, 2 `minecraft:diamond`, 8 `minecraft:experience_bottle` | Combate sostenido de alto riesgo |
| `epic_piglin_brute_bounty` | Recompensa por Brutos Piglin | `hunter` | `KILL_ENTITY`: 8 `minecraft:piglin_brute` | 26 `minecraft:emerald`, 2 `minecraft:diamond`, 4 `minecraft:gold_ingot`, 1 `minecraft:golden_apple` | Enemigos élite de Bastiones |
| `epic_ravager_tamer` | Caída de las Bestias | `hunter` | `KILL_ENTITY`: 3 `minecraft:ravager` | 25 `minecraft:emerald`, 1 `minecraft:saddle`, 2 `minecraft:diamond` | Enfrentamiento en incursiones (raids) |
| `epic_evoker_inquisition` | Inquisición de Invocadores | `hunter` | `KILL_ENTITY`: 4 `minecraft:evoker` | 28 `minecraft:emerald`, 1 `minecraft:totem_of_undying`, 2 `minecraft:diamond` | Enemigos élite de Mansiones/Raids |
| `epic_diamond_vault` | Bóveda de Diamantes | `merchant` | `COLLECT_ITEM`: 12 `minecraft:diamond` | 32 `minecraft:emerald`, 2 `minecraft:netherite_scrap`, 10 `minecraft:experience_bottle` | Contrato mercantil de alto valor |
| `epic_ancient_city_descent` | Descenso a la Ciudad Antigua | `cartographer` | `VISIT_STRUCTURE`: 1 `minecraft:ancient_city` | 26 `minecraft:emerald`, 2 `minecraft:echo_shard`, 2 `minecraft:golden_apple` | Exploración de sigilo en Deep Dark |
| `epic_ocean_monument_assault` | Asalto al Monumento Oceánico | `explorer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:monument`2\. `KILL_ENTITY`: 15 `minecraft:guardian` | 26 `minecraft:emerald`, 4 `minecraft:sponge`, 1 `minecraft:heart_of_the_sea` | Incursión submarina combinada |
| `epic_woodland_mansion_expedition` | Expedición a la Mansión del Bosque | `cartographer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:mansion`2\. `KILL_ENTITY`: 10 `minecraft:vindicator` | 28 `minecraft:emerald`, 3 `minecraft:diamond`, 1 `minecraft:name_tag` | Exploración lejana \+ combate intenso |

## **4.5 Misiones Legendarias (`LEGENDARY` — Rango 5, \+400 Rep, 1200 XP)**

Carpeta: `data/wanderers_quests/quests/legendary/`

| ID de Misión | Título Sugerido (ES) | Arquetipo | Objetivo(s) (Tipo, Target, Cantidad) | Recompensa en Ítems | Notas |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `legendary_ender_dragon_slayer` | Matadragones del Fin | `hunter` | `KILL_BOSS`: 1 `minecraft:ender_dragon` | 64 `minecraft:emerald`, 1 `minecraft:netherite_ingot`, 4 `minecraft:dragon_breath`, 1 `minecraft:enchanted_golden_apple` | Jefe final vanilla (crédito cooperativo 48 bloques) |
| `legendary_end_city_conquest` | Conquista de la Ciudad del Fin | `explorer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:end_city`2\. `KILL_ENTITY`: 15 `minecraft:shulker` | 56 `minecraft:emerald`, 4 `minecraft:shulker_shell`, 6 `minecraft:diamond` | Endgame de exploración y combate en el End |
| `legendary_trial_mastery` | Maestría de las Cámaras de Prueba | `explorer` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:trial_chambers`2\. `KILL_ENTITY`: 12 `minecraft:breeze`3\. `COLLECT_ITEM`: 16 `minecraft:breeze_rod` | 60 `minecraft:emerald`, 2 `minecraft:ominous_trial_key`, 1 `minecraft:netherite_ingot` | Reto completo 1.21 de 3 objetivos |
| `legendary_netherite_tribute` | Tributo de Netherite | `merchant` | `COLLECT_ITEM`: 8 `minecraft:netherite_scrap` | 64 `minecraft:emerald`, 1 `minecraft:netherite_ingot`, 1 `minecraft:enchanted_golden_apple`, 16 `minecraft:experience_bottle` | Encargo supremo de minería en el Nether |
| `legendary_abyssal_cartography` | Cartografía de los Tres Reinos | `cartographer` | Multi-objetivo:1. `VISIT_BIOME`: 1 `minecraft:deep_dark`2\. `VISIT_BIOME`: 1 `minecraft:mushroom_fields`3\. `VISIT_BIOME`: 1 `minecraft:end_highlands` | 56 `minecraft:emerald`, 6 `minecraft:diamond`, 1 `minecraft:enchanted_golden_apple` | Gran expedición por los 3 biomas más icónicos/raros |
| `legendary_deep_dark_relics` | Reliquias del Abismo Oscuro | `merchant` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:ancient_city`2\. `COLLECT_ITEM`: 8 `minecraft:echo_shard` | 60 `minecraft:emerald`, 1 `minecraft:netherite_ingot`, 1 `minecraft:totem_of_undying` | Exploración peligrosa \+ entrega de botín raro |
| `legendary_stronghold_to_end` | El Umbral del Fin | `any` | Multi-objetivo:1. `VISIT_STRUCTURE`: 1 `minecraft:stronghold`2\. `KILL_ENTITY`: 20 `minecraft:enderman`3\. `COLLECT_ITEM`: 12 `minecraft:ender_eye` | 56 `minecraft:emerald`, 8 `minecraft:diamond`, 1 `minecraft:totem_of_undying` | Contrato triple rumbo al End |
| `legendary_double_boss_gauntlet` | Prueba de los Dos Colosos | `hunter` | Multi-objetivo:1. `KILL_BOSS`: 1 `minecraft:elder_guardian`2\. `KILL_BOSS`: 1 `minecraft:wither` | 64 `minecraft:emerald`, 2 `minecraft:netherite_ingot`, 1 `minecraft:enchanted_golden_apple` | Desafío definitivo de doble jefe cooperativo |

# **5\. Plantilla JSON de Referencia (Contrato Multi-Objetivo)**

A continuación se detalla la estructura JSON canónica compatible con el `Codec` de `QuestDefinition` para contratos con múltiples objetivos (`rare_trial_chambers_entry.json`):

```
{
  "id": "wanderers_quests:rare_trial_chambers_entry",
  "rarity": "RARE",
  "min_rank": 3,
  "archetype": "explorer",
  "title_key": "quest.wanderers_quests.rare_trial_chambers_entry.title",
  "description_key": "quest.wanderers_quests.rare_trial_chambers_entry.description",
  "objectives": [
    {
      "type": "VISIT_STRUCTURE",
      "target": "minecraft:trial_chambers",
      "count": 1
    },
    {
      "type": "KILL_ENTITY",
      "target": "minecraft:breeze",
      "count": 4
    }
  ],
  "rewards": {
    "xp": 250,
    "reputation": 60,
    "items": [
      {
        "id": "minecraft:emerald",
        "count": 15
      },
      {
        "id": "minecraft:trial_key",
        "count": 1
      },
      {
        "id": "minecraft:wind_charge",
        "count": 8
      }
    ]
  }
}
```

# **6\. Checklist de Verificación para Lanzar la Versión 1.0.1**

1. Confirmar que existen exactamente **50 archivos JSON** en `data/wanderers_quests/quests/` (10 por cada rareza: `common`, `uncommon`, `rare`, `epic`, `legendary`).  
2. Auditar que todas las claves de traducción (`title` y `description` de las 40 misiones nuevas \+ nombres localizados de biomas/estructuras en `QuestTextFormatter`) existen con 100% de paridad en `es_es.json` y `en_us.json`.  
3. Verificar visualmente en `NpcContractScreen`, `QuestJournalScreen` y `QuestHudOverlay` que las misiones de 2 y 3 objetivos se renderizan sin desbordar las tarjetas ni tapar los botones.  
4. Ejecutar `/quests reload` en juego y comprobar el conteo exacto de **50 misiones cargadas** sin errores en consola.  
5. Compilar todos los targets configurados en Stonecutter (`./gradlew chiseledBuild`) generando los artefactos `wanderers_quests-1.0.1+<mc_version>.jar` en `build/libs/`.  
6. Actualizar el `CHANGELOG.md` / `README.md` y publicar el tag `v1.0.1` en GitHub.

