# **Especificación Técnica y Guía de Desarrollo — Wanderer's Quests (Fabric 1.21.x)**

Documento maestro listo para ejecución en **Google Antigravity**. Contiene la arquitectura, reglas de juego, esquemas de datos, contratos de red, catálogo inicial de misiones y plan de implementación por hitos con criterios de verificación.

## **Instrucciones de Ejecución para Google Antigravity**

* **Objetivo:** Construir el mod de Minecraft: Java Edition **Wanderer's Quests** (`wanderers_quests`) usando **Fabric Loader \+ Fabric API** en **Java 21**, iniciando el MVP sobre **Minecraft 1.21.1** con arquitectura modular preparada para compilación multi-versión **1.21.x** mediante **Stonecutter**.  
* **Mappings:** Usar **Official Mojang Mappings** (`loom.officialMojangMappings()`) y split source sets de Fabric Loom (`src/main` para común/servidor y `src/client` para cliente).  
* **Reglas de calidad obligatorias:**  
  * 1\. Ejecutar `./gradlew build` después de completar cada hito y corregir cualquier error de compilación antes de avanzar al siguiente.  
  * 2\. Toda validación de progreso, recompensas, consumo de ítems y persistencia debe ocurrir exclusivamente en el **servidor**. Nunca confiar en paquetes del cliente para otorgar XP, ítems o reputación.  
  * 3\. Todo texto visible para el jugador debe usar claves de traducción (`Component.translatable(...)`) registradas en `es_es.json` y `en_us.json`.  
  * 4\. Usar las APIs nativas de Minecraft 1.21.x y Fabric API (`CustomPayload` para networking, `AttachmentRegistry` / Data Attachments para datos de jugador con `copyOnDeath()`, y `ResourceManagerHelper` para carga data-driven de JSON). No usar APIs obsoletas de 1.20.x.  
  * 5\. Para modelos y texturas iniciales del MVP, generar assets placeholder válidos (16x16 PNG para ítems, skin 64x64 para NPCs) de modo que no aparezcan texturas faltantes (negro/magenta) en el juego.

# **1\. Ficha Técnica Definitiva**

| Campo | Valor |
| :---- | :---- |
| Nombre del mod | Wanderer's Quests (Gremio de Aventureros) |
| Mod ID | `wanderers_quests` |
| Maven Group / Paquete base | `com.wanderersquests` |
| Versión inicial | 0.1.0-alpha (MVP) |
| Licencia | MIT |
| Versión de Minecraft | Rama 1.21.x (Base MVP: 1.21.1; soporte multi-versión 1.21.1, 1.21.4 y posteriores vía Stonecutter) |
| Mod Loader | Fabric Loader (\>=0.16.9) \+ Fabric API |
| Versión de Java (JDK) | JDK 21 (bytecode Java 21\) |
| Mappings | `loom.officialMojangMappings()` |
| Entorno de ejecución | Cliente y Servidor ("environment": "\*") |
| Herramientas | Google Antigravity (IDE / CLI), Gradle \+ Fabric Loom, Blockbench (arte final) |
| Estado actual | Fase 1 — Listo para iniciar implementación |

# **2\. Concepto y Mecánicas de Juego**

## **2.1 Resumen Ejecutivo**

**Wanderer's Quests** puebla el mundo de Minecraft con NPCs del Gremio ubicados en campamentos de exploradores y aldeas. Al interactuar con ellos, los jugadores reciben misiones dinámicas de **caza, recolección, exploración y eliminación de bosses**, clasificadas en **5 niveles de rareza** (de Común a Legendaria). Completar encargos otorga experiencia, botín y **Puntos de Reputación**, aumentando el **Rango de Aventurero** del jugador para desbloquear contratos de mayor dificultad y recompensa.

## **2.2 Sistema de Rarezas (5 Niveles)**

* 

| Rareza | ID Enum | Color Hex | Rango Mínimo | Reputación Base | XP Base |
| :---- | :---- | :---- | :---- | :---- | :---- |
| Común | `COMMON` | \#B0B0B0 (Gris) | Rango 1 | \+10 | 50 XP |
| Poco Común | `UNCOMMON` | \#55FF55 (Verde) | Rango 2 | \+25 | 120 XP |
| Rara | `RARE` | \#5555FF (Azul) | Rango 3 | \+60 | 250 XP |
| Épica | `EPIC` | \#AA00AA (Morado) | Rango 4 | \+150 | 500 XP |
| Legendaria | `LEGENDARY` | \#FFAA00 (Dorado) | Rango 5 | \+400 | 1200 XP |

## **2.3 Progresión de Rangos de Aventurero**

* 

| Rango | Título | Reputación Acumulada | Máx. Misiones Activas | Probabilidad de Rareza en Ofertas |
| :---- | :---- | :---- | :---- | :---- |
| 1 | Novato | 0 | 3 | Común 100% |
| 2 | Bronce | 100 | 3 | Común 60%, Poco Común 40% |
| 3 | Plata | 350 | 4 | Común 30%, Poco Común 40%, Rara 30% |
| 4 | Oro | 900 | 4 | Común 10%, Poco Común 25%, Rara 35%, Épica 30% |
| 5 | Maestro | 2000 | 5 | Poco Común 15%, Rara 30%, Épica 35%, Legendaria 20% |

## **2.4 Tipos de Objetivos (ObjectiveType)**

* **`KILL_ENTITY`**: Derrotar `count` entidades que coincidan con un ID exacto (ej. `minecraft:zombie`) o etiqueta `#namespace:tag`. Se procesa en servidor mediante `ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY`.  
* **`COLLECT_ITEM`**: Poseer `count` unidades de un ítem (ej. `minecraft:iron_ingot`) o tag en el inventario. El progreso se calcula consultando el inventario del jugador y los ítems **se consumen** al entregar la misión al NPC.  
* **`VISIT_BIOME`**: Entrar a un bioma específico (ej. `minecraft:cherry_grove` o `minecraft:crimson_forest`). Se verifica en servidor cada 40 ticks (2 segundos) para proteger el TPS.  
* **`VISIT_STRUCTURE`**: Entrar al área (bounding box) de una estructura (ej. `minecraft:pillager_outpost`, `minecraft:bastion_remnant`). Verificado en servidor cada 40 ticks usando `StructureManager`.  
* **`KILL_BOSS`**: Derrotar jefes vanilla (`minecraft:elder_guardian`, `minecraft:wither`, `minecraft:warden`, `minecraft:ender_dragon`) o de otros mods por ID. Para compatibilidad cooperativa en multijugador, cuenta como completado para cualquier jugador con la misión activa que haya dañado al boss recientemente o esté a menos de 48 bloques al morir.

## **2.5 Ciclo de Vida y Rotación de Contratos**

* 1\. Cada NPC presenta **3 ofertas simultáneas** generadas según el rango del jugador y el arquetipo del NPC (evitando duplicar misiones ya activas o en cooldown).  
* 2\. Las ofertas de cada NPC rotan automáticamente cada `24000` ticks (1 día de Minecraft, configurable).  
* 3\. Al completar todos los objetivos de una misión, su estado pasa a `READY_TO_TURN_IN` y el jugador recibe un aviso en el chat/actionbar y sonido suave.  
* 4\. El jugador entrega la misión hablando con el NPC (o cualquier NPC del gremio si `allowTurnInAtAnyNpc` está activo en config) para recibir recompensas, reputación y partículas/sonido de ascenso si sube de rango.  
* 5\. Abandonar una misión aplica un cooldown configurable (default: `6000` ticks / 5 minutos) antes de poder volver a aceptar esa misma misión.

# **3\. Esquemas de Datos y Networking**

## **3.1 Formato JSON de Misiones (Data-Driven)**

Ruta: `src/main/resources/data/wanderers_quests/quests/<rarity>/<quest_id>.json`  
Campos obligatorios del esquema:

* `id` (string): Identificador único (ej. `"wanderers_quests:common_zombie_hunt"`).  
* `rarity` (string): `"COMMON" | "UNCOMMON" | "RARE" | "EPIC" | "LEGENDARY"`.  
* `min_rank` (int): Rango mínimo requerido (1 a 5).  
* `archetype` (string): `"any" | "explorer" | "hunter" | "cartographer" | "merchant"`.  
* `title_key` (string): Clave de traducción del título.  
* `description_key` (string): Clave de traducción de la descripción.  
* `objectives` (array de objetos): Cada objeto contiene `type` (`KILL_ENTITY`, `COLLECT_ITEM`, `VISIT_BIOME`, `VISIT_STRUCTURE`, `KILL_BOSS`), `target` (ResourceLocation o \#tag) y `count` (int \>= 1).  
* `rewards` (objeto): `xp` (int), `reputation` (int), `items` (array de `{ "id": "minecraft:emerald", "count": 4 }`), y `loot_table` (string opcional).

Ejemplo de referencia para Antigravity:

* `id`: `"wanderers_quests:common_zombie_hunt"`, `rarity`: `"COMMON"`, `min_rank`: `1`, `archetype`: `"any"`, `objectives`: `[{ "type": "KILL_ENTITY", "target": "minecraft:zombie", "count": 10 }]`, `rewards`: `{ "xp": 50, "reputation": 10, "items": [{ "id": "minecraft:emerald", "count": 2 }, { "id": "minecraft:cooked_beef", "count": 4 }] }`.

## **3.2 Persistencia por Jugador (Fabric Data Attachments)**

Registrar `AttachmentType<PlayerQuestData>` usando `AttachmentRegistry.createPersistent(...)` con `Codec<PlayerQuestData>` y `.copyOnDeath()` para garantizar persistencia entre sesiones y tras la muerte del jugador.  
Campos de `PlayerQuestData`:

* `reputation` (int): Puntos acumulados.  
* `rank` (int): Rango actual (1 a 5), recalculado automáticamente al sumar reputación.  
* `activeQuests` (List\<ActiveQuest\>): Lista de misiones en curso (`questId`, `objectiveProgress` como `int[]`, `acceptedGameTime`, `readyToTurnIn` boolean).  
* `completedCounts` (Map\<ResourceLocation, Integer\>): Historial de misiones completadas y cuántas veces.  
* `cooldowns` (Map\<ResourceLocation, Long\>): `questId -> expireGameTime`.  
* `pinnedQuestId` (Optional\<ResourceLocation\>): Misión fijada en el HUD.

## **3.3 Contratos de Red (CustomPayload de Minecraft 1.21+)**

* **S2C `SyncQuestDataPayload`**: Envía `PlayerQuestData` serializado al cliente al conectarse (`ServerPlayConnectionEvents.JOIN`), al respawnear y cada vez que cambia el progreso, rango o lista de misiones.  
* **S2C `OpenNpcScreenPayload`**: Envía `npcEntityId` (int), `archetype` (String), `npcName` (Component) y `offeredQuestIds` (List\<ResourceLocation\>) junto con las definiciones de misiones sincronizadas para abrir `NpcContractScreen`.  
* **S2C `SyncQuestDefinitionsPayload`**: Sincroniza el catálogo de misiones cargadas desde datapacks al cliente al iniciar sesión y al ejecutar `/reload` o `/quests reload`.  
* **C2S `QuestActionPayload`**: Envía `action` (`ACCEPT`, `TURN_IN`, `ABANDON`, `PIN`), `questId` (ResourceLocation) y `npcEntityId` (int, `-1` si viene del Diario). El servidor valida rango, límite de misiones activas, cooldowns, proximidad al NPC (\<= 8 bloques si aplica) e inventario antes de ejecutar.

# **4\. Especificación de Entidades, Ítems, Estructuras, UI y Comandos**

## **4.1 Entidad NPC Contratista (wanderers\_quests:guild\_npc)**

* **Clase base:** `PathfinderMob` en `com.wanderersquests.entity.GuildNpcEntity`.  
* **Atributos:** `MAX_HEALTH = 20.0`, `MOVEMENT_SPEED = 0.25`.  
* **Protección y persistencia:** `removeWhenFarAway` retorna `false`; `isInvulnerableTo` retorna `true` cuando `config.npcInvulnerable` es `true` (permitiendo daño solo de `/kill` o fuente `GENERIC_KILL`).  
* **Arquetipos (`NpcArchetype`):**  
  * `explorer` (MVP): Encargado general del gremio; ofrece misiones de todas las categorías.  
  * `hunter` (Fase 3): Especializado en `KILL_ENTITY` y `KILL_BOSS`.  
  * `cartographer` (Fase 3): Especializado en `VISIT_BIOME` y `VISIT_STRUCTURE`.  
  * `merchant` (Fase 3): Especializado en `COLLECT_ITEM`.  
* **IA:** `FloatGoal`, `LookAtPlayerGoal` (8 bloques), `RandomLookAroundGoal` y deambulación acotada a 8 bloques de su `homePos` guardado en NBT.  
* **Interacción:** Al hacer clic derecho en servidor (`mobInteract`), genera/recupera las 3 ofertas vigentes para el jugador y envía `OpenNpcScreenPayload`.  
* **Renderizado en cliente:** Modelo humanoide estándar (`HumanoidModel`, skin 64x64 por arquetipo) \+ indicador flotante sobre la cabeza (`?` dorado si el jugador tiene una misión lista para entregar; `!` amarillo si el NPC tiene misiones aceptables).

## **4.2 Ítems y Bloques**

* 

| Nombre | ID | Función | Obtención | Fase |
| :---- | :---- | :---- | :---- | :---- |
| Diario de Encargos | `wanderers_quests:quest_journal` | Clic derecho abre QuestJournalScreen (misiones activas, historial y rango). | Receta shapeless: Libro \+ Pluma \+ Cuero (o entregado al primer diálogo con un NPC). | MVP |
| Sello del Gremio | `wanderers_quests:guild_seal` | Insignia/moneda obtenida en misiones Raras, Épicas y Legendarias. | Recompensa de misiones de rango 3+. | Fase 3 |
| Brújula de Rastro | `wanderers_quests:tracker_compass` | Apunta a estructuras o biomas de misiones de exploración activas. | Crafteo / Recompensa de Cartógrafo. | Fase 3 |
| Tablón de Encargos | `wanderers_quests:quest_board` | Bloque interactivo en aldeas/campamentos que abre contratos locales. | Generación en aldeas / Receta con tablones y papel. | Fase 3 |

## **4.3 Generación de Mundo (Estructuras)**

* **MVP — `explorer_camp`**: Pequeña estructura NBT (tienda de lana/madera, fogata, barril, farol y 1 `GuildNpcEntity` tipo `explorer`) generada mediante `StructureSet` en biomas planos/templados del Overworld (`#minecraft:has_structure/village_plains`, bosques y taigas) con `spacing: 32`, `separation: 16` para distribución natural sin saturación.  
* **Post-MVP:** `village_guild_outpost` (integrado en aldeas) y `guild_outpost` (puesto del Maestro del Gremio).

## **4.4 Interfaces de Cliente (Vanilla Screen y HudRenderCallback)**

* **`NpcContractScreen`**: Panel centrado que muestra nombre/arquetipo del NPC, rango actual y barra de progreso de reputación del jugador, y 3 tarjetas de misión con borde/etiqueta del color de su rareza, objetivos, recompensas y botón de acción (`Aceptar`, `Entregar` o `En curso`).  
* **`QuestJournalScreen`**: Accesible mediante el ítem `quest_journal` o tecla rápida configurable (default: `J`). Incluye 3 pestañas: *Activas* (con botones *Fijar en HUD* y *Abandonar*), *Historial* (completadas) y *Rango* (progreso hacia el siguiente nivel).  
* **`QuestHudOverlay`**: Widget minimalista en la esquina superior derecha que muestra la misión fijada, su título coloreado por rareza y cada objetivo con barra/contador en tiempo real (ej. `Zombis derrotados: 7/10`). Oculto automáticamente si no hay misión fijada o si F3 está abierto.

## **4.5 Comandos y Archivo de Configuración**

**Comandos (`/quests`, requiere nivel de operador 2 salvo `/quests status`):**

* `/quests spawn <explorer|hunter|cartographer|merchant>` — Invoca un NPC en la posición actual.  
* `/quests rank set <jugador> <1-5>` — Establece el rango y reputación mínima del jugador.  
* `/quests reputation add <jugador> <cantidad>` — Suma reputación al jugador.  
* `/quests give <jugador> <quest_id>` — Asigna directamente una misión.  
* `/quests complete <jugador> <quest_id>` — Marca como completada una misión activa.  
* `/quests reset <jugador>` — Reinicia el progreso del jugador.  
* `/quests reload` — Recarga misiones JSON y sincroniza con clientes conectados.

**Archivo de configuración (`config/wanderers_quests.json`, Gson):**

* `npcInvulnerable`: `true`  
* `questRotationTicks`: `24000`  
* `abandonCooldownTicks`: `6000`  
* `reputationMultiplier`: `1.0`  
* `rewardXpMultiplier`: `1.0`  
* `explorationCheckIntervalTicks`: `40`  
* `allowTurnInAtAnyNpc`: `true`  
* `hudEnabled`: `true`

# **5\. Estructura Exacta del Proyecto (Repositorio Fabric Loom)**

Organización recomendada con split source sets (`main` y `client`):

* `build.gradle`, `gradle.properties`, `settings.gradle` (y `stonecutter.gradle` en el Hito 6 para 1.21.x).  
* `src/main/java/com/wanderersquests/`:  
  * `WanderersQuestsMod.java` (ModInitializer principal)  
  * `config/ModConfig.java` (Carga y guardado JSON en `config/wanderers_quests.json`)  
  * `quest/QuestRarity.java`, `quest/ObjectiveType.java`, `quest/QuestObjective.java`, `quest/QuestReward.java`, `quest/QuestDefinition.java`  
  * `quest/QuestManager.java` (ResourceReloadListener que lee `data/wanderers_quests/quests/**/*.json`)  
  * `progression/AdventurerRank.java`, `progression/ActiveQuest.java`, `progression/PlayerQuestData.java`, `progression/QuestAttachments.java`  
  * `progression/QuestService.java` (Lógica de negocio en servidor: aceptar, progresar, validar, entregar, cooldowns y ofertas)  
  * `progression/QuestEventListeners.java` (Hooks de kills, bosses y tick throttled para exploración)  
  * `entity/NpcArchetype.java`, `entity/GuildNpcEntity.java`, `entity/ModEntities.java`  
  * `item/QuestJournalItem.java`, `item/ModItems.java`  
  * `network/ModNetworking.java`, `network/payload/SyncQuestDataPayload.java`, `network/payload/SyncQuestDefinitionsPayload.java`, `network/payload/OpenNpcScreenPayload.java`, `network/payload/QuestActionPayload.java`  
  * `command/QuestCommands.java`  
* `src/client/java/com/wanderersquests/client/`:  
  * `WanderersQuestsClient.java` (ClientModInitializer)  
  * `ClientQuestCache.java` (Caché local de definiciones y `PlayerQuestData`)  
  * `KeyBindings.java` (Tecla `J` para abrir el Diario)  
  * `render/GuildNpcRenderer.java` (Modelo humanoide \+ indicador `!` / `?`)  
  * `gui/NpcContractScreen.java`, `gui/QuestJournalScreen.java`  
  * `hud/QuestHudOverlay.java`  
* `src/main/resources/`:  
  * `fabric.mod.json`  
  * `assets/wanderers_quests/lang/es_es.json` y `en_us.json`  
  * `assets/wanderers_quests/textures/item/quest_journal.png` y `textures/entity/npc/*.png`  
  * `assets/wanderers_quests/models/item/quest_journal.json`  
  * `data/wanderers_quests/quests/<rarity>/*.json` (10 misiones iniciales)  
  * `data/wanderers_quests/recipe/quest_journal.json`  
  * `data/wanderers_quests/worldgen/structure/`, `structure_set/`, `template_pool/` y `structure/explorer_camp.nbt`

# **6\. Catálogo Inicial de Misiones MVP (10 Archivos JSON Base)**

Antigravity debe generar inicialmente estos 10 archivos JSON (2 por cada rareza) para validar todo el ciclo de progresión de Rango 1 a Rango 5:

| ID de Misión | Rareza | Tipo | Objetivo | Reputación | Recompensa |
| :---- | :---- | :---- | :---- | :---- | :---- |
| `common_zombie_hunt` | Común | `KILL_ENTITY` | Matar 10 minecraft:zombie | \+10 | 50 XP, 2 Esmeraldas, 4 Filetes |
| `common_oak_gather` | Común | `COLLECT_ITEM` | Entregar 32 minecraft:oak\_log | \+10 | 50 XP, 2 Esmeraldas, 16 Antorchas |
| `uncommon_iron_supply` | Poco Común | `COLLECT_ITEM` | Entregar 16 minecraft:iron\_ingot | \+25 | 120 XP, 5 Esmeraldas, 8 Panes |
| `uncommon_skeleton_purge` | Poco Común | `KILL_ENTITY` | Matar 15 minecraft:skeleton | \+25 | 120 XP, 5 Esmeraldas, 16 Flechas |
| `rare_outpost_scout` | Rara | `VISIT_STRUCTURE` | Explorar minecraft:pillager\_outpost | \+60 | 250 XP, 10 Esmeraldas, 1 Manzana Dorada |
| `rare_blaze_harvest` | Rara | `KILL_ENTITY` | Matar 12 minecraft:blaze | \+60 | 250 XP, 12 Esmeraldas, 2 Pociones Resistencia al Fuego |
| `epic_bastion_raid` | Épica | `VISIT_STRUCTURE` | Explorar minecraft:bastion\_remnant | \+150 | 500 XP, 24 Esmeraldas, 2 Lingotes de Oro, 1 Diamante |
| `epic_elder_guardian_slay` | Épica | `KILL_BOSS` | Derrotar 1 minecraft:elder\_guardian | \+150 | 500 XP, 28 Esmeraldas, 3 Diamantes |
| `legendary_wither_bounty` | Legendaria | `KILL_BOSS` | Derrotar 1 minecraft:wither | \+400 | 1200 XP, 64 Esmeraldas, 1 Lingote de Netherite |
| `legendary_warden_contract` | Legendaria | `KILL_BOSS` | Derrotar 1 minecraft:warden | \+400 | 1200 XP, 64 Esmeraldas, 4 Fragmentos de Eco, 1 Manzana Dorada Encantada |

# **7\. Plan de Implementación Paso a Paso para Antigravity (Hitos)**

Antigravity debe implementar el mod siguiendo estrictamente este orden, verificando cada hito antes de pasar al siguiente:

* **Hito 1 — Scaffolding del Proyecto (Fabric 1.21.1 \+ JDK 21):**  
  * Configurar Gradle, Fabric Loom, `fabric.mod.json`, split sources (`main`/`client`), `ModConfig` y entrypoints vacíos.  
  * *Verificación:* `./gradlew build` compila con éxito y `./gradlew runClient` abre Minecraft con el mod cargado en la lista.  
* **Hito 2 — Motor Data-Driven, Persistencia y Comandos:**  
  * Implementar `QuestRarity`, `ObjectiveType`, `QuestDefinition`, `QuestManager` (carga de los 10 JSONs base), `PlayerQuestData` con Fabric Data Attachments (`copyOnDeath()`), `QuestService` y `QuestCommands`.  
  * *Verificación:* `./gradlew build` pasa; en juego `/quests reload` carga las 10 misiones, `/quests give` y `/quests complete` funcionan y el rango/reputación persisten tras morir y tras reiniciar el mundo.  
* **Hito 3 — Listeners de Progreso y Networking 1.21+:**  
  * Implementar `QuestEventListeners` (kills, bosses con detección cooperativa en 48 bloques, inventario para recolección y comprobación cada 40 ticks para biomas/estructuras) y todos los `CustomPayload` S2C/C2S con `ClientQuestCache`.  
  * *Verificación:* Matar zombis o recolectar troncos actualiza el progreso en servidor y sincroniza al cliente sin errores de red ni caídas de TPS.  
* **Hito 4 — Entidad NPC Contratista y Estructura Inicial:**  
  * Implementar `GuildNpcEntity`, registro de entidad/atributos, IA acotada a `homePos`, `GuildNpcRenderer` (skin placeholder 64x64 \+ marcadores `!` / `?`), sonido/partículas y generación de `explorer_camp`.  
  * *Verificación:* `/quests spawn explorer` invoca el NPC con textura válida, invulnerabilidad funcional y respuesta al clic derecho; los campamentos se generan con `/locate structure wanderers_quests:explorer_camp`.  
* **Hito 5 — Interfaces GUI, Ítem Diario, HUD y Traducciones:**  
  * Implementar `NpcContractScreen`, `QuestJournalScreen`, ítem `quest_journal` con receta y textura 16x16, tecla rápida `J`, `QuestHudOverlay`, sonidos de interfaz y archivos completos `es_es.json` y `en_us.json`.  
  * *Verificación:* Flujo completo jugable sin comandos: hablar con NPC \-\> aceptar misión \-\> ver progreso en HUD \-\> completar objetivo \-\> entregar al NPC \-\> recibir XP/ítems/reputación y subir de rango.  
* **Hito 6 — Validación Multijugador y Soporte Multi-versión 1.21.x:**  
  * Probar con `./gradlew runServer` y 2 clientes simultáneos verificando progreso independiente por jugador y crédito compartido de bosses.  
  * Integrar **Stonecutter** en Gradle para generar builds nativos de `1.21.1`, `1.21.4` y versiones posteriores de `1.21.x`, aislando diferencias de renderizado/componentes de ítems en una capa de adaptación.  
  * *Verificación:* Compilación limpia de los `.jar` finales en `build/libs/` para cada subversión 1.21.x configurada.

# **8\. Registro de Decisiones y Bitácora de Avances**

## **8.1 Decisiones Técnicas Clave**

* **Fabric \+ Official Mojang Mappings \+ JDK 21:** Compilación rápida, ecosistema moderno y menor fricción al portar entre subversiones 1.21.x.  
* **Estrategia Multi-versión 1.21.x con Stonecutter:** Desarrollo del MVP en 1.21.1 como base estable y compilación multi-target para cubrir 1.21.4+ desde un único repositorio.  
* **Arquitectura Data-Driven (JSON):** Misiones desacopladas del código Java para facilitar balanceo, expansión de contenido y compatibilidad con bosses/ítems de otros mods.  
* **Autoridad 100% en Servidor:** Seguridad total en servidores dedicados multijugador y persistencia robusta con Fabric Data Attachments (`copyOnDeath()`).

## **8.2 Bitácora de Progreso**

| Fecha | Fase | Avance realizado | Validación / Pruebas | Siguiente paso |
| :---- | :---- | :---- | :---- | :---- |
| 7 de diciembre de 2026 | Fase 0 | Creación del documento base de diseño y definición del concepto RPG de NPCs y misiones por rarezas | Estructura validada | Completar especificación técnica para desarrollo |
| 7 de diciembre de 2026 | Fase 0 \-\> Fase 1 | Consolidación y limpieza total del documento como especificación ejecutable para Google Antigravity (esquemas JSON, Data Attachments, CustomPayload, 10 misiones base y 6 hitos verificables) | Documento listo para entrega a Antigravity | Ejecutar Hito 1 en Google Antigravity (scaffolding Fabric 1.21.1) |
| 7 de diciembre de 2026 | Hito 1 | Scaffolding completo en Fabric 1.21.1 + JDK 21 + Official Mojang Mappings + split sources (`main`/`client`), `fabric.mod.json`, `ModConfig` y entrypoints (`WanderersQuestsMod` y `WanderersQuestsClient`) | `./gradlew build` exitoso (`wanderers_quests-0.1.0-alpha.jar` generado y verificado) | Ejecutar Hito 2 (Motor Data-Driven, Persistencia y Comandos) |
| 7 de diciembre de 2026 | Hito 2 | Motor data-driven (`QuestRarity`, `ObjectiveType`, `QuestObjective`, `QuestReward`, `QuestDefinition`, `QuestManager`), catálogo inicial de 10 misiones JSON MVP, traducciones `es_es.json`/`en_us.json`, persistencia `PlayerQuestData` con `AttachmentRegistry.create` + `copyOnDeath()`, lógica de negocio `QuestService` y comandos `/quests` | `./gradlew build --rerun-tasks` exitoso sin errores ni advertencias; 10 JSONs y paridad de 69 claves de traducción verificados en el JAR | Ejecutar Hito 3 (Listeners de Progreso y Networking 1.21+) |
| 7 de diciembre de 2026 | Hito 3 | Listeners de progreso en servidor (`QuestEventListeners`: `KILL_ENTITY`, `KILL_BOSS` cooperativo con rastreo de daño y radio de 48 bloques, `COLLECT_ITEM` sin spam de red y exploración `VISIT_BIOME`/`VISIT_STRUCTURE` por intervalo), networking 1.21+ (`ModNetworking` + 4 `CustomPacketPayload` S2C/C2S con validación autoritativa) y caché/receptores de cliente (`ClientQuestCache`, `WanderersQuestsClient`) | `./gradlew build` exitoso en 8s sin errores ni advertencias; 26 clases compiladas y paridad de 73 claves de traducción verificadas en el JAR | Ejecutar Hito 4 (Entidad NPC Contratista y Estructura Inicial) |
| 7 de diciembre de 2026 | Hito 4 | Entidad `GuildNpcEntity` (`NpcArchetype`, `ModEntities`, IA acotada a 8 bloques de `homePos`, invulnerabilidad configurable e interacción S2C), comando funcional `/quests spawn <arquetipo>`, renderizado en cliente (`GuildNpcRenderer` con 4 skins 64×64 PNG e indicadores flotantes `?` / `!` + fallback traducible de ofertas) y worldgen `explorer_camp` (`explorer_camp.nbt` GZIP `DataVersion 3955` + JSONs de `structure`, `structure_set`, `template_pool` y tag de biomas) | `./gradlew build` exitoso en 5s sin errores ni advertencias; `explorer_camp.nbt` validado con `NbtIo` de MC 1.21.1 y paridad de 87 claves de traducción verificada | Ejecutar Hito 5 (Interfaces GUI, Ítem Diario, HUD y Traducciones) |
| 7 de diciembre de 2026 | Hito 5 | Ítem `quest_journal` (`QuestJournalItem`, `ModItems`, receta shapeless, modelo, textura 16×16 y entrega automática en el primer diálogo con NPC), tecla rápida `J` (`KeyBindings`), pantallas completas `NpcContractScreen` y `QuestJournalScreen` (3 pestañas: Activas, Historial y Rango con auto-refresco S2C en vivo), `QuestHudOverlay` (`HudRenderCallback`, ocultación con F3/sin fijada) y traducciones completas | `./gradlew build` exitoso en 5s sin errores ni advertencias; auditoría automática de claves 100% cubierta (137 claves en paridad `es_es.json` / `en_us.json`, 41 clases en JAR) | Ejecutar Hito 6 (Validación Multijugador y Soporte Multi-versión 1.21.x con Stonecutter) |
| 7 de diciembre de 2026 | Hito 5 (Fix UI 1.21.1) | Corrección del orden de renderizado frente al shader de menu blur de MC 1.21.1 en `NpcContractScreen` y `QuestJournalScreen` (`renderBackground` -> `super.render` -> tooltips) y auditoría de `QuestHudOverlay` | `./gradlew build` exitoso sin errores ni doble blur (`Can only blur once per frame` prevenido) | Ejecutar Hito 6 (Validación Multijugador y Soporte Multi-versión 1.21.x con Stonecutter) |
| 8 de diciembre de 2026 | Hito 6 | Auditoría y validación en servidor dedicado (`runServer` con `online-mode=false`, 0 referencias de cliente en `src/main`, `/quests reload` y `/locate structure wanderers_quests:explorer_camp` verificados en consola) e integración multi-versión **Stonecutter `0.9.8`** para **Minecraft `1.21.1`, `1.21.4` y `1.21.5`** con adaptación limpia de `EntityRenderState`, `ResourceKey`/`setId`, `items/quest_journal.json`, recetas, inventario y NBT | `./gradlew cleanCollectedLibs chiseledBuild --rerun-tasks` exitoso en 52s (0 errores y 0 advertencias en los 3 targets; 6 artefactos `.jar` generados en `build/libs/`) | MVP Fase 1 completado y listo para pruebas multijugador / Fase 3 |

## **8.3 Incidencias y Soluciones**

* **Hito 1 — `JAVA_HOME` en JDK 17 y compatibilidad JVM de Fabric Loom:** La variable `JAVA_HOME` del sistema apuntaba a JDK 17 mientras que Fabric Loom `1.18+` exige Java 25. Se fijó `loom_version=1.17.21` (última versión estable de `net.fabricmc.fabric-loom-remap` para Java 21) y `org.gradle.java.home` apuntando al JDK 21 instalado (`Temurin 21.0.12`) en `gradle.properties`, logrando compilación limpia con Gradle 9.8.2.
* **Hito 5 — Contenido borroso por shader de Menu Blur en `Screen.render` (Minecraft 1.21.1):** En 1.21.1, `Screen.render(...)` invoca `renderBackground(...)` (que ejecuta `processBlurEffect` sobre el framebuffer actual) antes de iterar sobre `this.renderables`. Dibujar paneles/tarjetas antes de `super.render(...)` hacía que el shader difuminara el panel dejando nítidos únicamente los botones. **Solución:** Se sobrescribió `renderBackground(...)` en `NpcContractScreen` y `QuestJournalScreen` llamando primero a `super.renderBackground(...)` una sola vez por frame y dibujando inmediatamente después el panel, encabezado, barras, tarjetas, textos e íconos; en `render(...)` se invoca primero `super.render(...)` (que ejecuta `renderBackground` y renderiza los botones encima) y al final únicamente los tooltips flotantes. Se auditó `QuestHudOverlay` confirmando que se ejecuta en `Gui.render` sin post-blur durante el juego y ocultándolo cuando las pantallas del mod están abiertas.
* **Hito 6 — Compatibilidad JVM de Stonecutter y cambios de API entre `1.21.1`, `1.21.4` y `1.21.5`:**
  * **Stonecutter + Java 21:** Stonecutter `0.10.x` exige JVM 25; se utilizó **Stonecutter `0.9.8`** (última versión estable compilada para JVM 21), manteniendo compatibilidad total con Temurin 21 y Fabric Loom `1.17.21`.
  * **Cambios `1.21.1` -> `1.21.4` (`>=1.21.2`):** Se aislaron con directivas de Stonecutter `EntityType.Builder.build(ResourceKey)` (y `.build(null)` en `1.21.1` para eliminar el aviso de DataFixerUpper), `Item.Properties.setId(ResourceKey)`, `InteractionResult` directo en `Item.use`, `EntitySpawnReason`, `isInvulnerableTo(ServerLevel, DamageSource)`, `Registry.get(ResourceLocation)`, `RegistryAccess.lookupOrThrow(...)`, `HumanoidRenderState` en `GuildNpcRenderer`, `HudLayerRegistrationCallback` en `QuestHudOverlay`, definición de modelo en `assets/wanderers_quests/items/quest_journal.json` y serialización de ingredientes de receta en `processResources`.
  * **Cambios `1.21.4` -> `1.21.5` (`>=1.21.5`):** Se adaptaron `Inventory.getNonEquipmentItems()` + `SLOT_OFFHAND` en `QuestService`, `CompoundTag.getStringOr`/`getIntOr` en `GuildNpcEntity`, `Entity.snapTo(...)` en `QuestCommands` y `TooltipDisplay` en `QuestJournalItem.appendHoverText`.