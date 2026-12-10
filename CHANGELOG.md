# Changelog — Wanderer's Quests

Todos los cambios notables de este proyecto se documentan en este archivo.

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
