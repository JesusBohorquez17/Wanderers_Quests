# Changelog — Wanderer's Quests

Todos los cambios notables de este proyecto se documentan en este archivo.

## [1.4.0] — 2026-12-11

### Añadido
- **Sistema Universal de Climas (`BiomeClimate`):** clasificación automática de cualquier bioma en 5 climas (`cold`, `arid`, `humid`, `temperate`, `dark`) evaluando tags convencionales/vanilla, palabras clave de ruta y respaldo universal por temperatura y precipitación. 100 % compatible con biomas Vanilla y mods de generación mundial (*Terralith*, *Biomes O' Plenty*, *Regions Unexplored*, etc.), con persistencia en NBT (`BiomeVariant`) y autodetección retrocompatible para mundos `v1.3.0`.
- **NPCs Imponentes y Pack de Skins Nómadas Rústicas (64×64):** escala nativa configurable mediante `Attributes.SCALE` (`1.06` para especialistas y `1.10` para Cazador y Jefe de la Aldea), arquitectura de renderizado en 2 capas (`5` bases climáticas + `4` overlays de rol = **20 combinaciones únicas**), sombreado pixel art rústico con relieve 3D en capas exteriores, manos limpias sin ítems equipados (`ItemInHandLayer` retirado) y placas de nombre mejoradas con color por especialidad (`#E04040`, `#40A0FF`, `#FFA040`, `#FFD700`) y subtítulo discreto `[Rol • Clima]`.
- **Accesorios Geométricos 3D Nativos (sin GeckoLib):** nuevo modelo dedicado `GuildNpcAccessoriesModel` + capa multi-versión `GuildNpcAccessoriesLayer` con atlas UV propio de 64×64 sin solapamientos (`npc_accessories_3d.png`):
  - **Por rol:** manto ceremonial animado con física de caminata/brisa, hombreras, fíbula dorada y corona 3D para el Jefe de la Aldea; mochila de expedición con manta enrollada, bolsillos y correas para el Intendente; carcaj diagonal con 4 flechas y hombrera asimétrica con colmillo para el Cazador; tubo porta-mapas diagonal con pergamino y morral lateral para el Cartógrafo.
  - **Por clima:** volumen 3D en capucha térmica y cuello de piel (`cold`), pliegues y cola de turbante (`arid`), sombrero nómada de ala ancha y cuello de poncho (`humid`), bufanda viajera enrollada (`temperate`), y capucha puntiaguda con visera y cuello alto (`dark`), con regla anti-colisión para la corona del Jefe.
- **Choza-Cabaña Nómada Adaptable (`wanderers_quests:nomad_cabin`):** sustitución de la carpa simple manteniendo el ID `wanderers_quests:explorer_camp` (100 % compatible con `/locate` y mundos previos) y ampliando su tag de biomas a los 5 climas. Huella 11×11 con 5 paletas arquitectónicas (`NomadCabinPalette`), techo a dos aguas con voladizos, porche frontal cubierto, entrada amplia 3×3, chimenea funcional con humo alto (`HAY_BLOCK` + `CAMPFIRE` de señal), mástil de 8 bloques con estandarte y linterna, fogata comunitaria con bancos, decoración interior temática por especialista y cimentación automática anti-flotación hasta 18 bloques.
- **Salón del Jefe de la Aldea (*Chief's Hall*):** construcción monumental (13×15, ~15 bloques de altura) ligada al 8 % de aparición en aldeas, adaptada al clima con sello carmesí y dorado, podio elevado de 2 bloques, escalinata ceremonial con braseros, campanario central con `BELL` y aguja dorada, chimenea monumental humeante y sala de consejo con estrado, trono señorial y mesa de guerra. Incluye buscador de solares en 2 pasadas (`ChiefHallSiteFinder`, 7 anillos radiales hasta 60 bloques, puntuación por cercanía/planitud, tolerancia de desnivel de hasta 9 bloques con cimentación profunda de 24 bloques, protección estricta de edificios habitados y reintento automático de hasta 3 intentos en `VillageChiefSavedData` cuando >40 % de los candidatos caen en chunks sin cargar).
- **Nuevos comandos administrativos y configuración:** `/quests spawn <rol> [clima]`, `/quests spawn cabin <hunter|explorer|gatherer> [clima]`, `/quests spawn chief_hall [clima]` y nuevas claves retrocompatibles en `config/wanderers_quests.json` (`enableBiomeAdaptation`, `enableNpcImposingScale`, `npcSpecialistScale`, `npcImposingScale`, `enableNpcCosmeticGear`, `enableNpc3dAccessories`, `enableNomadCabinStructures`, `enableVillageChiefHall`), con 100 % de paridad entre `es_es.json` y `en_us.json` (356 claves).

---

## [1.3.0] — 2026-12-10

### Añadido
- **Especialización estricta de NPCs del Gremio:** los contratistas se dividen en 3 disciplinas cerradas sin mezcla de categorías (`strictNpcSpecialization = true`), con identidad visual diferenciada (textura propia, color temático en placa y subtítulo de disciplina) y reparto equilibrado al generar campamentos (`explorer_camp`):
  - **Cazador del Gremio (`hunter`):** solo contratos de combate y jefes (`KILL_ENTITY`, `KILL_BOSS`).
  - **Cartógrafo del Gremio (`explorer`):** solo exploración de biomas y estructuras (`VISIT_BIOME`, `VISIT_STRUCTURE`; mapeo retroactivo desde `cartographer`).
  - **Intendente del Gremio (`gatherer`):** solo recolección y fabricación (`COLLECT_ITEM`, `CRAFT_ITEM`; mapeo retroactivo desde `merchant`).
- **Nuevo objetivo `CRAFT_ITEM` y 15 misiones base:** detección server-side mediante `ResultSlotMixin` con conteo exacto tanto en clic normal como en *Shift + Clic* (sin escaneo por tick), soporte de IDs concretos y `#tags` (`#c:chests/wooden`, `#c:shulker_boxes`), retención íntegra de los objetos fabricados al entregar y **15 nuevos contratos base** para el Intendente (llevando el catálogo base de 50 a **65 misiones**).
- **Nuevo NPC raro — Jefe de la Aldea (`village_chief`):** aparición con probabilidad fija del **8 %** en aldeas del Overworld (`#minecraft:village`, priorizando la cercanía a `minecraft:bell`) evaluada una única vez por aldea (`VillageChiefSavedData`), lote determinístico e inmutable de **1 a 3 contratos** sin rotación diaria ni reemplazo, entrega exclusiva por `npcUuid`, seguimiento individual por jugador (`completedChiefContracts`) y panel honorífico al completar todos sus decretos.
- **Categoría `SPECIAL` 100 % dinámica y dificultad extrema:** categoría separada de `LEGENDARY` sin JSONs estáticos en disco, sintetizada en memoria por `DynamicSpecialQuestGenerator` a partir de registros vivos (Vanilla + mods externos) en 4 familias (*Jefes Apex*, *Purgas de Élite*, *Expediciones Ultra-Raras* y *Maestría Artesanal Extrema*), clasificada en **Tier I–III**, con estética Carmesí Real (`#FF2E63`) con doble borde dorado, aviso de Peligro Extremo para rangos bajos y exclusión fija de mobs vanilla sin spawn natural (`minecraft:giant`, `minecraft:illusioner`, `minecraft:zombie_horse`).
- **Recompensas dinámicas *God-Roll* y Sets Completos Encantados:** `DynamicRewardScanner` + `DynamicRewardRoller` ensamblan paquetes en 3 capas: (1) armas/herramientas/armaduras raras de mods externos o endgame Vanilla encantadas al máximo —incluyendo modalidad de **Set Completo de 4 piezas encantadas** con agrupación automática de sets de mods externos—, (2) botín secundario potenciado (2–3 lotes) y (3) XP (`1,200–4,500`) y Reputación (`200–450`) escaladas por Tier, sincronizados como `ItemStack` reales con brillo y tooltips nativos en `NpcContractScreen`.
- **Nuevos comandos y configuración:** `/quests spawn <hunter|explorer|gatherer|village_chief>`, `/quests compat special [preview]`, `/quests compat rewards [mod_id]` y nuevas claves retrocompatibles en `config/wanderers_quests.json` (`strictNpcSpecialization`, `enableVillageChief`, `villageChiefSpawnChance`, `villageChiefMinQuests`, `villageChiefMaxQuests`, `villageChiefMinRank`, `enableDynamicRareRewards`, `chiefModdedRewardChance`, `chiefFullArmorSetChance`, `maxRewardAttackDamage`, `chiefRewardBlacklist`, `chiefRewardWhitelist`, `specialBossMinHealth`, `specialEliteMinHealth`, `specialStructureMinSpacing`), además de los tags de ítems `#wanderers_quests:chief_rare_rewards` y `#wanderers_quests:chief_reward_blacklist`.

### Mejorado y Corregido
- **Entrega segura de recompensas (`giveOrDropReward`):** todas las recompensas de ítems se dividen automáticamente respetando `maxStackSize`, se entregan sobre copias seguras, sueltan cualquier excedente como `ItemEntity` directamente a los pies del jugador (`player.getY() + 0.5`) cuando el inventario está lleno, sincronizan de inmediato el inventario (`setChanged()` + `broadcastChanges()`) y avisan por chat.
- **Limpieza de cachés dinámicas y blindaje de red:** limpieza obligatoria en `SERVER_STARTING`, `SERVER_STOPPING`, `SERVER_STOPPED` y recargas, re-hidratación de Jefes cargados en `JOIN`/`reload` usando el `RegistryAccess` vivo, y saneamiento defensivo de `Holder<Enchantment>` en `SyncQuestDefinitionsPayload.encode` para prevenir `IllegalArgumentException` / `EncoderException` al cambiar de mundo o reconectar.

---

## [1.2.1] — 2026-12-10

### Corregido
- **Reemplazo puntual de contratos entregados sin regenerar el tablón:** al entregar una misión (`turnInQuest`), se registra un cooldown obligatorio (`completionCooldownTicks`, mínimo `24000` ticks / 1 día), se incrementa `offerRotationNonce` y se reemplaza únicamente ese índice en todos los `CachedOfferBoard` del jugador en el día actual, manteniendo intactas las demás ofertas del día y eliminando la aparición de tarjetas con temporizador de cooldown.
- **Refresco inmediato de `NpcContractScreen` en sitio:** al recibir `OpenNpcScreenPayload` tras entregar un contrato en el mismo NPC, la pantalla actualiza su lista interna y widgets sin cerrarse ni perder `scrollOffset`, conservando intactos el scroll con recorte, la corrección del desenfoque (`menu blur`) y la insignia `[Mod]`.
- **Rotación diaria sincronizada con el reloj de días del mundo (`level.getDayTime()`):** corregido el cálculo de ventana diaria (antes usaba `getGameTime()`), habilitando el cambio automático de tablón al dormir en una cama o ejecutar `/time add 24000`.
- **Recarga en caliente real en `/quests reload`:** recarga `config/wanderers_quests.json` desde disco, regenera las misiones dinámicas con la nueva configuración, renueva los tablones mediante `forceRefreshAllBoards()` (`boardRefreshNonce`) y resincroniza todos los clientes.

### Añadido y Mejorado
- **Nuevo comando `/quests refresh` (OP nivel 2):** fuerza la rotación inmediata de los tablones de todos los contratistas del Gremio con mensaje traducible (`es_es.json` / `en_us.json`, 265 claves con 100 % de paridad).
- **Reparto equilibrado 50 % / 50 % y mayores topes por defecto para mods externos:** `QuestService.generateOffers(...)` decide cada ranura con probabilidad exacta `50/50` entre misiones base y dinámicas externas (respetando prioridad de arquetipo, pesos de rareza y `maxExternalOfferRatio`), y se elevan los valores por defecto en `ModConfig` a `maxExternalQuestsPerMod = 30`, `maxTotalExternalQuests = 300` y `maxExternalOfferRatio = 0.80` (además de añadir `completionCooldownTicks = 24000`).

---

## [1.2.0] — 2026-12-09

### Añadido
- **Motor de compatibilidad dinámica con mods externos (`com.wanderersquests.compat`):** generación automática 100 % en servidor (sin dependencias obligatorias de terceros) de contratos de caza de mobs hostiles (`KILL_ENTITY`), jefes (`KILL_BOSS`), exploración de biomas (`VISIT_BIOME`) y estructuras (`VISIT_STRUCTURE`) registrados por cualquier mod de Fabric o datapack instalado.
- **Clasificación determinística y filtros de calidad (`ExternalQuestClassifier` & `CompatTags`):** descarte automático de entidades/biomas técnicos, validación de `DefaultAttributes`, `SpawnEggItem` / `MobSpawnSettings` y pertenencia a `StructureSet`, promoción por daño de ataque, IDs estables (`compat_<tipo>_<modid>_<path>`), prioridad a JSONs estáticos curados y tags vacíos extensibles (`#wanderers_quests:compat_bosses`, `#wanderers_quests:compat_blacklist`).
- **Control de saturación y configuración (`ModConfig`):** 12 nuevas opciones retrocompatibles en `config/wanderers_quests.json` (interruptores por categoría, `requireNaturalSpawnOrEgg`, `maxExternalQuestsPerMod = 15`, `maxTotalExternalQuests = 150`, `maxExternalOfferRatio = 0.40` aplicado al tablón de 5–8 ofertas y 4 listas de exclusión `compatBlacklist*`).
- **Resiliencia ante mods desinstalados (`PlayerQuestData.purgeOrphanQuests`):** purga segura de contratos huérfanos inexistentes al iniciar sesión o recargar el catálogo sin afectar reputación ni rango.
- **UI con insignia de origen `[Mod]` y plantillas traducibles:** `QuestTextFormatter`, `NpcContractScreen`, `QuestJournalScreen` y `QuestHudOverlay` resuelven nombres localizados de entidades/biomas/estructuras externas y muestran `[Mod]` usando `FabricLoader`, con 100 % de paridad entre `es_es.json` y `en_us.json` (264 claves).
- **Comandos de diagnóstico (OP nivel 2):** `/quests compat info`, `/quests compat list [mod_id]` (con autocompletado Brigadier) y desglose detallado (`base + dinámicas`) en `/quests reload`.

---

## [1.1.0] — 2026-12-09

### Añadido
- **Ofertas de contratos escalables por Rango de Aventurero (`5` a `8` ofertas por NPC):** `AdventurerRank` incorpora `maxOfferedQuests` (`getMaxOfferedQuests()`), pasando de 3 ofertas fijas a **5** en Rango 1 (*Novato*), **6** en Rango 2 (*Bronce*), **7** en Rango 3 (*Plata*), **7** en Rango 4 (*Oro*) y **8** en Rango 5 (*Maestro*).
- **Relleno inteligente en 3 niveles de prioridad (`QuestService.generateOffers`):** cuando el pool estricto del arquetipo del NPC tiene menos misiones elegibles que el cupo del rango (por ejemplo, un Cartógrafo en Rango 1), el servidor prioriza primero las misiones del arquetipo del NPC, luego las misiones restantes de arquetipo `"any"` y finalmente otras misiones elegibles del rango del jugador, evitando duplicados, misiones activas o en cooldown sin riesgo de bucles infinitos.
- **Lista de contratos desplazable con recorte en `NpcContractScreen`:** viewport con `enableScissor` / `disableScissor`, desplazamiento suave con rueda del ratón (`mouseScrolled`), barra de scroll visual clicable y arrastrable, indicador traducido de contratos mostrados en el subtítulo, encabezado y botón `Cerrar` fijos, y botones/tooltips limitados estrictamente al área visible conservando intacta la corrección del desenfoque (`menu blur`) en Minecraft `1.21.1`, `1.21.4` y `1.21.5`.
- **Visibilidad del cupo de ofertas en `QuestJournalScreen`:** la pestaña **Rango** muestra ahora cuántas ofertas por NPC desbloquea el rango actual y cada peldaño del Escalafón del Gremio (con tooltip detallado al pasar el cursor), manteniendo 100 % de paridad entre `es_es.json` y `en_us.json` (241 claves).

---

## [1.0.1] — 2026-12-09

### Añadido
- **Expansión de 40 nuevas misiones data-driven** (8 nuevas por cada nivel de rareza: `COMMON`, `UNCOMMON`, `RARE`, `EPIC` y `LEGENDARY`), llevando el catálogo incluido de **10 a 50 misiones jugables** (10 por rareza).
- **Contratos multi-objetivo (2 y 3 objetivos simultáneos):** nuevas expediciones combinadas de exploración de estructuras/biomas, caza y entrega de botín (incluyendo contenido nativo de Minecraft 1.21 como `minecraft:trial_chambers`, `minecraft:breeze`, `minecraft:bogged`, `minecraft:breeze_rod`, `minecraft:trial_key` y `minecraft:ominous_trial_key`, además de `minecraft:ender_dragon` y reto doble de jefes).
- **Cobertura completa de arquetipos especializados:** contratos dedicados para `explorer`, `hunter`, `cartographer`, `merchant` y `any`.
- **Traducciones ampliadas (`es_es.json` y `en_us.json`):** 80 nuevas claves de título y descripción de misiones más nombres localizados para estructuras vanilla (`ruined_portal`, `desert_pyramid`, `shipwreck`, `fortress`, `trial_chambers`, `ancient_city`, `monument`, `mansion`, `end_city`, `stronghold`, etc.) con 100 % de paridad entre Español e Inglés.

### Mejorado
- **Interfaz multi-objetivo en `NpcContractScreen` y `QuestJournalScreen`:** cálculo ponderado real de la barra de progreso entre todos los objetivos de un contrato, enfoque dinámico sobre el siguiente objetivo pendiente, resumen `[completados/total obj.]`, truncamiento seguro preservando colores de rareza y tooltips completos con estado individual por objetivo.
- **Detección de variantes de estructuras en servidor:** `VISIT_STRUCTURE` reconoce también etiquetas equivalentes de variantes vanilla (como variantes regionales de `#minecraft:ruined_portal` y `#minecraft:shipwreck`).

---

## [0.1.0-alpha] — 2026-12-08

### Añadido
- Lanzamiento inicial MVP con soporte multi-versión Stonecutter para **Minecraft `1.21.1`, `1.21.4` y `1.21.5`** (Fabric Loader + Fabric API, Java 21).
- Entidad `wanderers_quests:guild_npc` con 4 arquetipos, IA acotada a `homePos`, indicadores flotantes `!` / `?` y generación natural de `wanderers_quests:explorer_camp`.
- Motor data-driven `QuestManager`, persistencia por jugador con `AttachmentRegistry` (`copyOnDeath()`), 5 rarezas, 5 rangos de aventurero, networking `CustomPacketPayload` y comandos `/quests`.
- Ítem `wanderers_quests:quest_journal`, tecla rápida `J`, pantallas `NpcContractScreen` y `QuestJournalScreen` (3 pestañas) y `QuestHudOverlay`.
