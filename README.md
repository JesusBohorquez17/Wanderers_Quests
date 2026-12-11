# Wanderer's Quests

**Wanderer's Quests** (`wanderers_quests`) es un mod RPG ligero para **Minecraft: Java Edition (Fabric 1.21.x)** que introduce el **Gremio de Aventureros**: contratistas NPC repartidos por el mundo, encargos dinámicos clasificados en 5 niveles de rareza y un sistema de progresión por reputación y rangos con autoridad 100 % en servidor.

### Características principales

- **Nómadas de la Frontera — 5 Climas Universales, Skins 2 Capas y Accesorios 3D Nativos (v1.4.0):** Clasificación climática automática (`cold`, `arid`, `humid`, `temperate`, `dark`) compatible con biomas Vanilla y mods externos (*Terralith*, *Biomes O' Plenty*, etc.). Los NPCs lucen escala imponente (`1.06` especialistas, `1.10` Cazador/Jefe), 20 combinaciones de skins rústicas en 2 capas, accesorios geométricos 3D puros sin GeckoLib (manto animado y corona, mochila con manta, carcaj con flechas, tubo porta-mapas, capuchas y cuellos climáticos), manos limpias y placas de nombre con color por especialidad y subtítulo `[Rol • Clima]`.
- **Contratistas Especializados del Gremio y Jefe de la Aldea (`wanderers_quests:guild_npc`):** 3 especialistas con filtrado estricto (`hunter`, `explorer`, `gatherer`) repartidos de forma equilibrada en cabañas, más el raro **Jefe de la Aldea (`village_chief`)** con aparición del **8 %** en aldeas (`#minecraft:village`) y decretos exclusivos `SPECIAL`, invulnerabilidad configurable, deambulación acotada a `homePos` e indicadores flotantes (`!` / `?`).
- **Chozas-Cabañas Nómadas Adaptables y Salón del Jefe (*Chief's Hall*):** Estructuras `wanderers_quests:explorer_camp` rediseñadas como cabañas rústicas (11×11) con 5 paletas climáticas, chimenea humeante, mástil con estandarte, interior temático por rol y cimentación automática. En aldeas donde aparece el Jefe, se construye automáticamente el monumental **Salón del Jefe** (13×15, campanario con campana, braseros, trono y mesa de consejo) mediante un buscador inteligente de solares en 2 pasadas que protege las casas existentes.
- **Misiones Data-Driven, Crafteo (`CRAFT_ITEM`) y Motor Dinámico (`SPECIAL` + Mods Externos):** Catálogo base de **65 misiones** (incluyendo **15 misiones de crafteo** con detección exacta de clic normal y *Shift + Clic* sin consumir los ítems fabricados), contratos automáticos para mods externos (reparto `50/50`, insignia `[Mod]`, 5–8 ofertas diarias según rango) y contratos **`SPECIAL` 100 % dinámicos** (Tier I–III, estética carmesí `#FF2E63`) con recompensas *God-Roll* y **Sets Completos Encantados de 4 piezas** con tooltips nativos completos.
- **Progresión de Aventurero persistente:** 5 rangos (Novato a Maestro) que desbloquean contratos de mayor rareza, amplían el límite de misiones activas (`3` a `5`) y aumentan las ofertas simultáneas de cada NPC (`5` a `8`); los datos del jugador persisten entre sesiones y tras morir (`copyOnDeath()`).
- **Multijugador cooperativo:** Progreso individual por `UUID` de jugador y crédito compartido en contratos de jefes (`KILL_BOSS`) para todos los participantes cercanos o que hayan infligido daño reciente.
- **Diario de Encargos, GUI y HUD en tiempo real:** Ítem `wanderers_quests:quest_journal` (entregado en tu primer diálogo o crafteable), tecla rápida configurable (`J`), interfaz de contratos del NPC, Diario con 3 pestañas (*Activas*, *Historial* y *Rango*), widget HUD para la misión fijada y traducciones completas en Español (`es_es`) e Inglés (`en_us`).

---

## Requisitos, dependencias e instalación

El mod declara `"environment": "*"` en `fabric.mod.json`, por lo que **debe instalarse tanto en el cliente como en el servidor**. Actualmente se compila de forma nativa mediante Stonecutter para **Minecraft `1.21.1`**, **`1.21.4`** y **`1.21.5`**.

### Dependencias obligatorias

| Componente | Versión requerida por subversión de Minecraft | Lado de instalación | Enlaces oficiales |
| :--- | :--- | :--- | :--- |
| **Minecraft: Java Edition** | `~1.21.1` · `~1.21.4` · `~1.21.5` (según el `.jar` descargado) | Ambos lados (Cliente y Servidor) | [minecraft.net](https://www.minecraft.net/) |
| **Java (JDK / JRE)** | `>= 21` (Java 21) | Ambos lados (Cliente y Servidor) | [Adoptium Temurin 21](https://adoptium.net/temurin/releases/?version=21) |
| **Fabric Loader** | `>= 0.16.9` *(compilado con `0.20.1`)* | Ambos lados (Cliente y Servidor) | [Instalador oficial de Fabric](https://fabricmc.net/use/installer/) |
| **Fabric API** | • **MC 1.21.1:** `>= 0.116.0` *(ref. `0.116.19+1.21.1`)*<br>• **MC 1.21.4:** `>= 0.119.0` *(ref. `0.119.4+1.21.4`)*<br>• **MC 1.21.5:** `>= 0.128.0` *(ref. `0.128.2+1.21.5`)* | Ambos lados (Cliente y Servidor) | [Modrinth](https://modrinth.com/mod/fabric-api) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

### Opcionales y compatibles

| Componente | Uso | Lado de instalación | Notas |
| :--- | :--- | :--- | :--- |
| **Librerías externas adicionales** | *Ninguna requerida* | — | `fabric.mod.json` no exige `recommends`, `suggests` ni librerías de terceros; la configuración usa Gson integrado. |
| **Datapacks de misiones JSON** | Añadir o modificar contratos en `data/<namespace>/quests/**/*.json` | Servidor / Carpeta `datapacks` del mundo | El servidor sincroniza automáticamente las definiciones al cliente al iniciar sesión o ejecutar `/quests reload` / `/reload`. |

> [!WARNING]
> **Errores frecuentes al iniciar el juego o servidor:**
> - **Falta Fabric API:** Olvidar colocar el `.jar` de `fabric-api` dentro de la carpeta `mods/` impedirá que Fabric Loader inicie el mod.
> - **Subversión incorrecta de Fabric API o del mod:** Cada subversión de Minecraft requiere su archivo exacto (por ejemplo, **no** uses `wanderers_quests-1.4.0+1.21.4.jar` ni `fabric-api-...+1.21.4.jar` sobre Minecraft `1.21.1`).
> - **Versión antigua de Java:** Ejecutar el servidor dedicado o lanzador con Java 17 provocará un error de versión de bytecode; asegúrate de usar **Java 21**.
> - **Instalación en un solo lado en multijugador:** Como el mod registra entidades (`wanderers_quests:guild_npc`), ítems (`wanderers_quests:quest_journal`) y canales de red `CustomPayload`, debe estar presente tanto en el servidor como en todos los clientes que se conecten.

### Instalación en Un Jugador (Cliente)

1. Instala **Fabric Loader** (`>= 0.16.9`) para tu versión exacta de Minecraft (`1.21.1`, `1.21.4` o `1.21.5`).
2. Descarga la versión correspondiente de **Fabric API** y colócala en la carpeta `mods` de tu instalación de Minecraft (`.minecraft/mods`).
3. Copia el archivo `wanderers_quests-1.4.0+<versión_mc>.jar` (sin el sufijo `-sources`) dentro de la misma carpeta `mods`.
4. Inicia Minecraft con el perfil de Fabric.

### Instalación en Servidor Multijugador

1. Instala **Fabric Server** (`>= 0.16.9`) con **Java 21** para la versión elegida (`1.21.1`, `1.21.4` o `1.21.5`).
2. Coloca en la carpeta `mods/` del servidor tanto **Fabric API** como `wanderers_quests-1.4.0+<versión_mc>.jar`.
3. Asegúrate de que todos los jugadores instalen esa misma versión de Fabric Loader, Fabric API y Wanderer's Quests en sus clientes antes de conectarse.

---

## Cómo empezar a jugar (paso a paso)

1. **Encuentra una Choza-Cabaña Nómada (`explorer_camp`) o un Salón del Jefe en Aldeas:**
   Explora el Overworld (llanuras, bosques, taigas, desiertos, badlands, sabanas, junglas, pantanos o bosques oscuros) siguiendo las columnas de humo alto y mástiles con estandarte para ubicar las **Chozas-Cabañas Nómadas** adaptadas al clima local, cada una atendida por un especialista (`hunter`, `explorer` o `gatherer`) con su indicador **`!`** amarillo. En un **8 %** de las aldeas también encontrarás el imponente **Salón del Jefe (*Chief's Hall*)** custodiado por el **Jefe de la Aldea** con decretos `SPECIAL`.
2. **Habla con el Contratista y recibe tu Diario:**
   Haz clic derecho sobre el NPC. Si es tu primera interacción (sin reputación, sin misiones previas y sin un diario en el inventario), te entregará automáticamente un **Diario de Encargos** (`wanderers_quests:quest_journal`) y se abrirá la pantalla de contratos.
3. **Acepta un encargo y síguelo en el HUD:**
   Cada NPC ofrece entre **5 y 8 misiones** simultáneas según tu rango actual (con lista desplazable mediante rueda del ratón o barra de scroll), las cuales rotan cada día del juego (`24000` ticks). Pulsa **Aceptar** en la tarjeta deseada. Si no tenías ninguna misión fijada, se fijará automáticamente en el panel superior derecho de tu pantalla (**HUD**), mostrando el progreso de cada objetivo en tiempo real (el HUD se oculta solo si abres `F3`, si no hay misión fijada o si desactivas `hudEnabled`).
4. **Completa los objetivos y entrega la misión:**
   Al completar todos los requisitos, recibirás una notificación en pantalla/chat con sonido y el marcador sobre el NPC cambiará a **`?`** dorado. Regresa con el contratista, haz clic derecho y pulsa **Entregar** (en encargos de recolección `COLLECT_ITEM`, los objetos solicitados se consumen del inventario al entregar). Recibirás experiencia, objetos y puntos de reputación para subir de rango.
5. **Usa el Diario de Encargos:**
   - **Tecla rápida:** Presiona **`J`** en cualquier momento (configurable en *Opciones → Controles → Asignación de teclas → Wanderer's Quests*) o haz clic derecho sosteniendo el ítem `wanderers_quests:quest_journal`.
   - **Receta de crafteo (sin forma / shapeless):** `1 Libro` (`minecraft:book`) + `1 Pluma` (`minecraft:feather`) + `1 Cuero` (`minecraft:leather`) → `1 Diario de Encargos` (`wanderers_quests:quest_journal`). También se encuentra en la pestaña creativa *Herramientas y utilidades*.
   - **Pestañas del Diario:**
     - **Activas:** Consulta el avance, usa **Fijar en HUD** / **Quitar HUD** o **Abandonar** una misión (aplicando un tiempo de espera antes de volver a aceptarla).
     - **Historial:** Revisa todos los contratos que has completado y cuántas veces.
     - **Rango:** Consulta tu título actual, barra de reputación hacia el siguiente ascenso, límite de misiones activas, cupo de ofertas por NPC desbloqueadas, probabilidades de rareza y el escalafón completo.

---

## Mecánicas y progresión

### Niveles de rareza (`QuestRarity`)

| Rareza | ID en JSON | Color Hex | Rango mínimo | Reputación base | XP base |
| :--- | :--- | :--- | :---: | :---: | :---: |
| **Común** | `COMMON` | `#B0B0B0` (Gris) | 1 | +10 | 50 |
| **Poco Común** | `UNCOMMON` | `#55FF55` (Verde) | 2 | +25 | 120 |
| **Rara** | `RARE` | `#5555FF` (Azul) | 3 | +60 | 250 |
| **Épica** | `EPIC` | `#AA00AA` (Morado) | 4 | +150 | 500 |
| **Legendaria** | `LEGENDARY` | `#FFAA00` (Dorado) | 5 | +400 | 1200 |
| **Especial** *(Jefe de la Aldea)* | `SPECIAL` | `#FF2E63` (Carmesí Real) | 1 *(Tier I–III)* | +200 a +450 | 1200 a 4500 |

### Rangos de Aventurero (`AdventurerRank`)

| Rango | Título | Reputación requerida | Máx. misiones activas | Ofertas por NPC | Probabilidad de rareza en ofertas del NPC |
| :---: | :--- | :---: | :---: | :---: | :--- |
| **1** | Novato (`novice`) | `0` | 3 | 5 | Común 100 % |
| **2** | Bronce (`bronze`) | `100` | 3 | 6 | Común 60 %, Poco Común 40 % |
| **3** | Plata (`silver`) | `350` | 4 | 7 | Común 30 %, Poco Común 40 %, Rara 30 % |
| **4** | Oro (`gold`) | `900` | 4 | 7 | Común 10 %, Poco Común 25 %, Rara 35 %, Épica 30 % |
| **5** | Maestro (`master`) | `2000` | 5 | 8 | Poco Común 15 %, Rara 30 %, Épica 35 %, Legendaria 20 % |

### Tipos de objetivos (`ObjectiveType`) y especialistas del Gremio

| Tipo de objetivo | Funcionamiento en servidor | Especialista asignado (estricto) |
| :--- | :--- | :--- |
| `KILL_ENTITY` | Cuenta bajas causadas por el jugador (ataque directo, proyectiles o mascotas domesticadas) por ID exacto (ej. `minecraft:zombie`) o etiqueta `#namespace:tag`. | `hunter` *(Cazador del Gremio)* |
| `KILL_BOSS` | Otorga progreso cooperativo al morir el jefe a todo jugador con la misión activa que le haya hecho daño en los últimos `6000` ticks (5 min) o esté a `<= 48` bloques en la misma dimensión. | `hunter` *(Cazador del Gremio)* |
| `VISIT_BIOME` | Comprueba periódicamente en servidor si el jugador ha entrado al bioma objetivo (ID exacto o `#tag`). | `explorer` *(Cartógrafo del Gremio)* |
| `VISIT_STRUCTURE` | Comprueba periódicamente mediante `StructureManager` si el jugador está dentro del área (`StructureStart`) de la estructura objetivo (ID o `#tag`). | `explorer` *(Cartógrafo del Gremio)* |
| `COLLECT_ITEM` | Verifica unidades en el inventario principal (`36` ranuras) y mano secundaria por ID o `#tag`. Los ítems **se consumen** únicamente al pulsar **Entregar**. | `gatherer` *(Intendente del Gremio)* |
| `CRAFT_ITEM` | Detecta fabricación exacta en servidor mediante `ResultSlotMixin` (clic normal y *Shift + Clic*) por ID o `#tag`. **No consume** los ítems fabricados al entregar. | `gatherer` *(Intendente del Gremio)* |
| **Decretos `SPECIAL`** *(100 % dinámicos)* | Contratos únicos generados en memoria (Jefes Apex, Purgas de Élite, Expediciones Ultra-Raras, Maestría Artesanal Extrema) con recompensas *God-Roll* y Sets Completos Encantados. Entrega exclusiva en el Jefe emisor. | `village_chief` *(Jefe de la Aldea, 8 % en `#minecraft:village`)* |

---

## Comandos disponibles (`/quests`)

| Sintaxis exacta | Descripción | Permiso requerido |
| :--- | :--- | :---: |
| `/quests status` | Muestra tu propio rango, reputación, misiones activas (con progreso y estado) y total de encargos completados. | Todos (Nivel `0`, sin OP) |
| `/quests status <player>` | Consulta el estado completo del Gremio de otro jugador conectado. | Operador nivel `2` (`OP 2`) |
| `/quests reload` | Recarga `config/wanderers_quests.json`, los JSON estáticos y el generador de mods externos, renueva los tablones de ofertas, purga contratos huérfanos y sincroniza todos los clientes conectados mostrando el desglose `base + dinámicas`. | Operador nivel `2` (`OP 2`) |
| `/quests refresh` | Fuerza la rotación inmediata de las ofertas de todos los contratistas del Gremio sin recargar datapacks. | Operador nivel `2` (`OP 2`) |
| `/quests compat info` | Muestra el estado de compatibilidad dinámica, mods externos detectados, conteo por categoría (`mobs`, `bosses`, `biomas`, `estructuras`), rarezas y si se alcanzaron los topes configurados. | Operador nivel `2` (`OP 2`) |
| `/quests compat list [mod_id]` | Lista los contratos dinámicos generados (ID, rareza, tipo y target), con filtro opcional y autocompletado por `mod_id`. | Operador nivel `2` (`OP 2`) |
| `/quests compat special [preview]` | Muestra el desglose de candidatos `SPECIAL` (Vanilla vs. Mods en las 4 familias); con `preview`, simula un lote de 3 contratos `SPECIAL` en chat. | Operador nivel `2` (`OP 2`) |
| `/quests compat rewards [mod_id]` | Lista armas raras, piezas de armadura, sets completos de 4 piezas y reliquias externas detectadas por `DynamicRewardScanner`. | Operador nivel `2` (`OP 2`) |
| `/quests rank set <player> <rank>` | Fija el rango del jugador (`1` a `5`) ajustando su reputación al umbral mínimo de ese rango. | Operador nivel `2` (`OP 2`) |
| `/quests reputation add <player> <amount>` | Suma (o resta si es negativo, con piso en `0`) puntos de reputación al jugador y recalcula su rango. | Operador nivel `2` (`OP 2`) |
| `/quests give <player> <quest_id>` | Asigna directamente una misión por su `ResourceLocation` (con autocompletado, omitiendo restricciones de rango, límite o cooldown). | Operador nivel `2` (`OP 2`) |
| `/quests complete <player> <quest_id>` | Marca como completada una misión activa del jugador y le entrega inmediatamente sus recompensas de XP, objetos y reputación. | Operador nivel `2` (`OP 2`) |
| `/quests reset <player>` | Reinicia a cero la reputación, el rango (`1`), las misiones activas, el historial, los cooldowns y la misión fijada del jugador. | Operador nivel `2` (`OP 2`) |
| `/quests spawn <hunter\|explorer\|gatherer\|village_chief> [cold\|arid\|humid\|temperate\|dark]` | Invoca un `wanderers_quests:guild_npc` del especialista o Jefe de la Aldea indicado en tu posición actual, autodetectando el clima del bioma o forzando el especificado. | Operador nivel `2` (`OP 2`) |
| `/quests spawn cabin <hunter\|explorer\|gatherer> [cold\|arid\|humid\|temperate\|dark]` | Construye una **Choza-Cabaña Nómada** adaptable frente al jugador (con cimentación automática y especialista en el porche). | Operador nivel `2` (`OP 2`) |
| `/quests spawn chief_hall [cold\|arid\|humid\|temperate\|dark]` | Erige el **Salón del Jefe (*Chief's Hall*)** frente al jugador con la paleta del clima elegido e invoca al Jefe de la Aldea en el estrado. | Operador nivel `2` (`OP 2`) |

---

## Configuración y personalización

### Archivo `config/wanderers_quests.json`

Se genera automáticamente al iniciar el mod por primera vez y puede recargarse en caliente con `/quests reload`:

| Opción | Tipo | Valor por defecto | Validación / Rango | Descripción |
| :--- | :---: | :---: | :---: | :--- |
| `npcInvulnerable` | `boolean` | `true` | `true` / `false` | Hace invulnerables a los NPCs del Gremio salvo ante `/kill` o daño que ignore invulnerabilidad (`GENERIC_KILL` / `BYPASSES_INVULNERABILITY`). |
| `questRotationTicks` | `int` | `24000` | `>= 1` | Intervalo en ticks de día (`getDayTime()`) para rotar las ofertas de cada NPC (`24000` = 1 día de Minecraft; avanza al dormir o con `/time add 24000`). |
| `completionCooldownTicks` | `int` | `24000` | `>= 0` | Tiempo de espera en ticks tras completar una misión antes de que pueda volver a ofrecerse (mínimo efectivo de `24000` ticks al entregar). |
| `abandonCooldownTicks` | `int` | `6000` | `>= 0` | Penalización en ticks antes de poder volver a aceptar una misión abandonada (`6000` = 5 min). |
| `reputationMultiplier` | `double` | `1.0` | `>= 0.0` | Multiplicador global aplicado a la reputación otorgada al completar misiones. |
| `rewardXpMultiplier` | `double` | `1.0` | `>= 0.0` | Multiplicador global aplicado a los puntos de experiencia otorgados al completar misiones. |
| `explorationCheckIntervalTicks` | `int` | `40` | `>= 1` | Frecuencia en ticks con la que el servidor verifica objetivos `VISIT_BIOME` y `VISIT_STRUCTURE` (`40` = cada 2 segundos). |
| `allowTurnInAtAnyNpc` | `boolean` | `true` | `true` / `false` | Permite entregar contratos normales en cualquier especialista (los contratos `SPECIAL` siempre exigen su Jefe emisor). |
| `strictNpcSpecialization` | `boolean` | `true` | `true` / `false` | Activa el filtrado estricto de `hunter`, `explorer` y `gatherer` sin mezclar categorías. |
| `hudEnabled` | `boolean` | `true` | `true` / `false` | Activa o desactiva el renderizado en cliente del widget HUD de misión fijada. |
| `enableBiomeAdaptation` | `boolean` | `true` | `true` / `false` | Adapta automáticamente las skins, accesorios 3D y paletas de estructuras al clima del bioma (`cold`, `arid`, `humid`, `temperate`, `dark`). |
| `enableNpcImposingScale` | `boolean` | `true` | `true` / `false` | Aplica la escala nativa `Attributes.SCALE` a los contratistas y al Jefe de la Aldea. |
| `npcSpecialistScale` / `npcImposingScale` | `double` | `1.06` / `1.10` | `0.5` – `2.0` | Escala base aplicada a `explorer`/`gatherer` (`1.06`) y a `hunter`/`village_chief` (`1.10`). |
| `enableNpc3dAccessories` | `boolean` | `true` | `true` / `false` | Activa el renderizado de accesorios geométricos 3D nativos (manto, corona, mochila, carcaj, tubo porta-mapas, capuchas y cuellos). |
| `enableNomadCabinStructures` | `boolean` | `true` | `true` / `false` | Genera la Choza-Cabaña Nómada adaptable en `wanderers_quests:explorer_camp` (si se desactiva, usa un campamento mínimo de respaldo). |
| `enableVillageChiefHall` | `boolean` | `true` | `true` / `false` | Construye el Salón del Jefe en un solar limpio de las aldeas que aprueben el 8 % (con respaldo en la plaza si el terreno es imposible). |
| `enableNpcCosmeticGear` | `boolean` | `false` | `true` / `false` | Clave heredada mantenida en `false` por retrocompatibilidad (los NPCs mantienen siempre las manos vacías en v1.4.0). |
| `enableVillageChief` | `boolean` | `true` | `true` / `false` | Habilita la aparición automática del Jefe de la Aldea en aldeas del Overworld (`#minecraft:village`). |
| `villageChiefSpawnChance` | `double` | `0.08` | `0.0` – `1.0` | Probabilidad única por aldea de generar un Jefe de la Aldea (`0.08` = 8 %). |
| `villageChiefMinQuests` / `MaxQuests` | `int` | `1` / `3` | `1` – `5` | Número mínimo y máximo de contratos `SPECIAL` fijos por cada Jefe de la Aldea. |
| `villageChiefMinRank` | `int` | `1` | `1` – `5` | Rango mínimo requerido para aceptar decretos `SPECIAL` del Jefe de la Aldea. |
| `enableDynamicRareRewards` | `boolean` | `true` | `true` / `false` | Activa el escáner y reparto de armas, armaduras y sets completos raros de mods externos en contratos `SPECIAL`. |
| `chiefModdedRewardChance` | `double` | `0.75` | `0.0` – `1.0` | Probabilidad de elegir recompensa principal de mods externos cuando existan candidatos válidos. |
| `chiefFullArmorSetChance` | `double` | `0.30` | `0.0` – `1.0` | Probabilidad en Tier II/III de que la recompensa principal sea un Set Completo de 4 piezas encantadas (garantizado en Jefes Apex Tier III). |
| `maxRewardAttackDamage` | `double` | `40.0` | `>= 1.0` | Daño máximo permitido para armas externas candidatas a recompensa (filtra armas desbalanceadas). |
| `chiefRewardBlacklist` / `Whitelist` | `List<String>` | `[]` | `modid:item` | Listas explícitas de exclusión o inclusión de ítems de recompensa (complementan `#wanderers_quests:chief_rare_rewards` y `#wanderers_quests:chief_reward_blacklist`). |
| `specialBossMinHealth` / `EliteMinHealth` | `double` | `200.0` / `45.0` | `>= 20` / `>= 10` | Umbrales mínimos de vida para Jefes Apex y Purgas de Élite en `DynamicSpecialQuestGenerator`. |
| `specialStructureMinSpacing` | `int` | `36` | `>= 1` | Espaciado mínimo (`StructureSet`) para estructuras ultra-raras en contratos `SPECIAL`. |
| `enableExternalModQuests` | `boolean` | `true` | `true` / `false` | Interruptor maestro del generador dinámico de misiones para mods externos. |
| `enableExternalMobQuests` | `boolean` | `true` | `true` / `false` | Habilita contratos automáticos de mobs hostiles y bosses de otros mods. |
| `enableExternalBiomeQuests` | `boolean` | `true` | `true` / `false` | Habilita contratos automáticos de exploración de biomas de otros mods. |
| `enableExternalStructureQuests` | `boolean` | `true` | `true` / `false` | Habilita contratos automáticos de estructuras de otros mods presentes en un `StructureSet`. |
| `requireNaturalSpawnOrEgg` | `boolean` | `true` | `true` / `false` | Exige huevo generador o spawn natural en bioma para mobs no-boss, evitando entidades técnicas. |
| `maxExternalQuestsPerMod` | `int` | `30` | `>= 0` | Límite máximo de contratos autogenerados por cada mod externo. |
| `maxTotalExternalQuests` | `int` | `300` | `>= 0` | Límite global de contratos autogenerados para proteger memoria y red. |
| `maxExternalOfferRatio` | `double` | `0.80` | `0.0` – `1.0` | Porcentaje máximo de los 5–8 espacios del NPC que pueden ocupar contratos externos (con reparto `50/50` por ranura entre base y dinámicas). |
| `compatBlacklistMods` | `List<String>` | `[]` | `mod_id` | Lista de mods ignorados completamente (`minecraft` y `wanderers_quests` siempre están excluidos). |
| `compatBlacklistEntities` | `List<String>` | `[]` | `modid:entity` | Entidades externas excluidas (también puedes usar el tag `#wanderers_quests:compat_blacklist`). |
| `compatBlacklistBiomes` | `List<String>` | `[]` | `modid:biome` | Biomas externos excluidos del generador dinámico. |
| `compatBlacklistStructures` | `List<String>` | `[]` | `modid:structure` | Estructuras externas excluidas del generador dinámico. |

### Añadir misiones personalizadas mediante Datapack

`QuestManager` carga automáticamente cualquier archivo JSON ubicado bajo `data/<namespace>/quests/**/*.json` dentro de un datapack del mundo o servidor.

1. Crea un datapack con `pack.mcmeta` en `<mundo>/datapacks/mi_pack_misiones/`.
2. Crea tu misión en `data/<tu_namespace>/quests/<rareza>/<nombre_mision>.json` siguiendo el esquema de `QuestDefinition`:

```json
{
  "id": "mi_pack:rare_cherry_expedition",
  "rarity": "RARE",
  "min_rank": 3,
  "archetype": "cartographer",
  "title_key": "quest.mi_pack.rare_cherry_expedition.title",
  "description_key": "quest.mi_pack.rare_cherry_expedition.desc",
  "objectives": [
    {
      "type": "VISIT_BIOME",
      "target": "minecraft:cherry_grove",
      "count": 1
    },
    {
      "type": "COLLECT_ITEM",
      "target": "minecraft:cherry_log",
      "count": 16
    }
  ],
  "rewards": {
    "xp": 250,
    "reputation": 60,
    "items": [
      {
        "id": "minecraft:emerald",
        "count": 10
      },
      {
        "id": "minecraft:potion",
        "count": 1,
        "potion": "minecraft:swiftness"
      }
    ],
    "loot_table": "minecraft:chests/simple_dungeon"
  }
}
```

- **Campos válidos:**
  - `rarity`: `"COMMON"`, `"UNCOMMON"`, `"RARE"`, `"EPIC"` o `"LEGENDARY"`.
  - `min_rank`: entero de `1` a `5`.
  - `archetype`: `"any"` (por defecto), `"explorer"`, `"hunter"`, `"cartographer"` o `"merchant"`.
  - `objectives`: lista con al menos 1 objetivo (`type`, `target` como `namespace:id` o `#namespace:tag`, y `count >= 1`).
  - `rewards`: `xp` (opcional, default `0`), `reputation` (opcional, default `0`), `items` (lista opcional de `{ "id", "count", "potion" (opcional) }`) y `loot_table` (`ResourceLocation` opcional).
- Ejecuta `/quests reload` (o `/reload`) en el servidor para cargar y sincronizar las nuevas misiones. Para mostrar textos traducidos de `title_key` y `description_key`, acompaña el datapack con un resource pack en el cliente que incluya esas claves en `assets/<tu_namespace>/lang/es_es.json` y `en_us.json`.

---

## Compilación desde código fuente (para desarrolladores)

El proyecto utiliza **Gradle 9.8.2**, **Fabric Loom `1.17.21`**, **Official Mojang Mappings** y **Stonecutter `0.9.8`** sobre **JDK 21** con conjuntos de fuentes separados (`src/main` y `src/client`).

> [!NOTE]
> Si tu variable de entorno `JAVA_HOME` apunta a otra versión de Java, revisa o ajusta la propiedad `org.gradle.java.home` en `gradle.properties` para que apunte a tu instalación local de **JDK 21** (o elimínala si `JAVA_HOME` ya apunta a JDK 21).

### Comandos de Gradle

*(En Windows PowerShell usa `.\gradlew.bat`; en Linux/macOS usa `./gradlew`.)*

```powershell
# Compilar TODAS las versiones configuradas en Stonecutter (1.21.1, 1.21.4 y 1.21.5)
.\gradlew.bat chiseledBuild

# Limpiar la carpeta build/libs/ central y recompilar todos los targets
.\gradlew.bat cleanCollectedLibs chiseledBuild

# Compilar únicamente una subversión específica
.\gradlew.bat :1.21.1:build
.\gradlew.bat :1.21.4:build
.\gradlew.bat :1.21.5:build

# Lanzar el cliente de desarrollo (puedes cambiar :1.21.1 por :1.21.4 o :1.21.5)
.\gradlew.bat :1.21.1:runClient

# Lanzar el cliente con un nombre de usuario específico (útil para probar 2 clientes locales)
.\gradlew.bat :1.21.1:runClient --args="--username Aventurero1"

# Lanzar el servidor dedicado de desarrollo (usa la carpeta compartida run/)
.\gradlew.bat :1.21.1:runServer --args="--nogui"
```

### Ruta de los archivos `.jar` generados

Al ejecutar `chiseledBuild` (o `build` en cualquier subversión), la tarea `buildAndCollect` copia automáticamente todos los artefactos finales remapeados a la carpeta raíz **`build/libs/`**:

- `build/libs/wanderers_quests-1.4.0+1.21.1.jar` *(y `-sources.jar`)*
- `build/libs/wanderers_quests-1.4.0+1.21.4.jar` *(y `-sources.jar`)*
- `build/libs/wanderers_quests-1.4.0+1.21.5.jar` *(y `-sources.jar`)*

*(También se conservan individualmente en `versions/<versión>/build/libs/`.)*

---

## Licencia

Este proyecto se distribuye bajo la licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para ver el texto completo.
