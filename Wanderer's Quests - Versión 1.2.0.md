# **Wanderer's Quests — Versión 1.2.0 (Compatibilidad Dinámica con Mods Externos)**

Especificación técnica y guía de implementación del motor de generación automática de misiones a partir de mods externos instalados (mobs, bosses, biomas y estructuras) para Wanderer's Quests en Fabric 1.21.x.

# **1\. Ficha de la Actualización (v1.2.0)**

| Campo | Valor |
| :---- | :---- |
| Mod | Wanderer's Quests (`wanderers_quests`) |
| Versión objetivo | `1.2.0` |
| Compatibilidad | Fabric Loader \+ Fabric API — Minecraft 1.21.x (1.21.1, 1.21.4 y demás targets en Stonecutter) |
| Tipo de actualización | Nueva funcionalidad mayor (Motor de compatibilidad automática con mods externos \+ sistema híbrido de overrides JSON \+ controles para modpacks) |
| Catálogo base conservado | Las 50 misiones nativas de la v1.0.1 y el tablón escalable de 5 a 8 ofertas con scroll de la v1.1.0 permanecen intactos |
| Categorías externas soportadas | Mobs hostiles (`KILL_ENTITY`), Jefes (`KILL_BOSS`), Biomas (`VISIT_BIOME`) y Estructuras (`VISIT_STRUCTURE`) |
| Autoridad y sincronización | Generación 100% en servidor tras la carga de registros/datapacks y sincronización al cliente mediante `SyncQuestDefinitionsPayload` |
| Resiliencia en modpacks | IDs determinísticos, límites anti-saturación y manejo seguro si un mod externo es desinstalado |

# **2\. Reglas Obligatorias de Implementación para Google Antigravity**

1. **Cero dependencias obligatorias de terceros:** El sistema debe funcionar con cualquier mod de Fabric/datapack sin añadir dependencias en `build.gradle` ni código hardcodeado para mods concretos, leyendo únicamente los registros nativos de Minecraft (`BuiltInRegistries` y `RegistryAccess`).  
2. **Enfoque híbrido (Curado \> Dinámico):** Los archivos JSON en `data/*/quests/**/*.json` (incluyendo misiones de compatibilidad condicionadas con `fabric:load_conditions`) tienen siempre prioridad. Si ya existe una misión estática con el mismo ID o apuntando al mismo `ObjectiveType` \+ `target`, `DynamicModQuestGenerator` omite autogenerarla.  
3. **IDs 100% determinísticos:** Toda misión autogenerada debe usar un identificador estable derivado de su categoría y del `ResourceLocation` externo (`wanderers_quests:compat_mob_<modid>_<path>`, `compat_biome_<modid>_<path>`, `compat_structure_<modid>_<path>`, reemplazando `/` por `_`). Nunca usar UUIDs ni contadores aleatorios para no romper `PlayerQuestData` al reiniciar el mundo.  
4. **Resiliencia ante mods desinstalados:** Si un jugador tiene en `activeQuests`, `completedCounts`, `cooldowns` o `pinnedQuestId` una misión `compat_*` perteneciente a un mod que ya no está instalado, el servidor y el cliente nunca deben crashear: el servidor debe purgar o ignorar de forma segura los contratos huérfanos inexistentes al cargar/sincronizar dejando un aviso informativo en el log.  
5. **Protección de red y memoria:** Respetar los topes `maxExternalQuestsPerMod` y `maxTotalExternalQuests` antes de registrar y enviar `SyncQuestDefinitionsPayload` para evitar desbordar el tamaño máximo de paquetes en modpacks grandes.  
6. **Compatibilidad multi-versión 1.21.x (Stonecutter):** Aislar cualquier diferencia de API entre 1.21.1 y 1.21.4+ (por ejemplo `registryOrThrow` vs `lookupOrThrow`, obtención de `DefaultAttributes` y `SpawnEggItem`) en la capa de compatibilidad de Stonecutter, manteniendo 0 errores y 0 advertencias en todos los targets.  
7. **Traducciones dinámicas sin texto hardcodeado:** Todas las plantillas de título, descripción, etiquetas de mod, mensajes de comandos y tooltips deben estar en `es_es.json` y `en_us.json` con 100% de paridad.

# **3\. Arquitectura y Ciclo de Vida del Generador (`com.wanderersquests.compat`)**

## **3.1 Estructura del Paquete**

El subsistema de compatibilidad dinámica reside íntegramente en el paquete `com.wanderersquests.compat` y consta de tres clases principales:

* **`DynamicModQuestGenerator.java`:** Motor central en servidor que ejecuta la inspección de registros externos, orquesta las llamadas al clasificador, aplica las cuotas configuradas (`maxExternalQuestsPerMod`, `maxTotalExternalQuests`) y retorna la colección de instancias `QuestDefinition` autogeneradas.  
* **`ExternalQuestClassifier.java`:** Componente funcional puro y libre de estado que descarta entidades técnicas mediante predicados, clasifica cada elemento según estadísticas reales (HP, damage, tags, espaciado de estructuras) y asigna determinísticamente rareza, arquetipo, objetivos y tablas de recompensa escaladas.  
* **`CompatTags.java`:** Contenedor centralizado de `TagKey` para tipos de entidad: `#wanderers_quests:compat_bosses`, `#wanderers_quests:compat_blacklist`, `#c:bosses` y `#fabric:bosses`.

## **3.2 Flujo de Ejecución en Servidor**

1. **Carga estática base:** Al iniciar el servidor o iniciar la recarga de datapacks, `QuestManager` analiza y carga todas las definiciones estáticas serializadas en `data/*/quests/**/*.json` (las 50 misiones vanilla del mod más cualquier archivo proveído por datapacks activos).  
2. **Invocación del generador:** Al despacharse `ServerLifecycleEvents.SERVER_STARTED` o `ServerLifecycleEvents.END_DATA_PACK_RELOAD` (o tras ejecutar `/quests reload`), cuando `MinecraftServer` y su `RegistryAccess` ya están completamente consolidados, se invoca:  
   `DynamicModQuestGenerator.generate(server, staticQuests, ModConfig.get())`.  
3. **Consolidación de catálogos:** `QuestManager` indexa las misiones estáticas y añade las dinámicas no duplicadas dentro de un mapa inmutable. Cada definición generada retiene su metadato `sourceModId` y el indicador `isExternalCompat` para auditorías internas y control de cuotas en el tablón de contratos.  
4. **Sincronización a red:** `ModNetworking` serializa el catálogo combinado y lo transmite a los clientes conectados a través del paquete `SyncQuestDefinitionsPayload`.

# **4\. Reglas de Detección, Filtrado y Clasificación Automática**

## **4.1 Mobs Hostiles y Bosses Externos (`KILL_ENTITY` / `KILL_BOSS`)**

* **Fuente:** `BuiltInRegistries.ENTITY_TYPE` (excluyendo namespaces `minecraft`, `wanderers_quests`, `compatBlacklistMods` y entidades en `compatBlacklistEntities`).  
* **Filtros de calidad anti-entidades técnicas:**  
  1. Debe tener atributos registrados en `DefaultAttributes.hasSupplier(entityType)`.  
  2. Debe pertenecer a la categoría `MobCategory.MONSTER` o estar contenido en `#c:bosses`, `#fabric:bosses` o `#wanderers_quests:compat_bosses`.  
  3. Descarte total si la entidad está en `#wanderers_quests:compat_blacklist` o si su path incluye tokens técnicos (`_part`, `_hitbox`, `_dummy`, `_projectile`, `_effect`, `multipart`, `segment`), excepto si está explícitamente listada en `#wanderers_quests:compat_bosses`.  
  4. Si `requireNaturalSpawnOrEgg` es `true` y la entidad no es boss: exigir `entityType.canSummon() == true` y que cuente con huevo generador (`SpawnEggItem.byId(entityType) != null`) o presencia confirmada en `MobSpawnSettings` de al menos un bioma registrado.  
* **Arquetipo asignado:** `hunter` (accesible también para `explorer` como arquetipo generalista).  
* **Determinismo de cantidad y daño:** La cantidad requerida se calcula mediante un hash estable del ID (`Math.abs(targetId.hashCode()) % (max - min + 1) + min`). Si el atributo `Attributes.ATTACK_DAMAGE` base de la entidad es mayor o igual a 12 en un mob de rango inferior, su rareza se promueve un nivel (máximo a Épica; solo tags o HP \>= 200 alcanzan Legendaria).

| Condición Detectada | Tipo de Objetivo | Rareza / Rango | Cantidad (determinística) | Reputación y XP | Recompensa Base en Ítems Vanilla |
| :---- | :---- | :---- | :---- | :---- | :---- |
| Vida máxima \<= 25 HP (sin tag boss) | `KILL_ENTITY` | Común (`COMMON`, Rango 1\) | 8 a 12 | \+10 Rep / 50 XP | 2–3 Esmeraldas, 6 Flechas, 3 Filetes cocinados |
| Vida máxima 26 a 50 HP | `KILL_ENTITY` | Poco Común (`UNCOMMON`, Rango 2\) | 6 a 10 | \+25 Rep / 120 XP | 5–6 Esmeraldas, 4 Lingotes de hierro, 4 Zanahorias doradas |
| Vida máxima 51 a 100 HP | `KILL_ENTITY` | Rara (`RARE`, Rango 3\) | 4 a 6 | \+60 Rep / 250 XP | 11–13 Esmeraldas, 1 Manzana dorada, 4 Botellas de experiencia |
| Vida máxima 101 a 199 HP | `KILL_ENTITY` | Épica (`EPIC`, Rango 4\) | 2 a 3 | \+150 Rep / 500 XP | 24–28 Esmeraldas, 2 Diamantes, 8 Botellas de experiencia |
| Tag `#c:bosses` / `#fabric:bosses` / `#wanderers_quests:compat_bosses` o Vida máxima \>= 200 HP | `KILL_BOSS` | Legendaria (`LEGENDARY`, Rango 5\) | 1 | \+400 Rep / 1200 XP | 60 Esmeraldas, 1 Lingote de Netherite, 1 Manzana dorada encantada |

## **4.2 Biomas Externos (`VISIT_BIOME`)**

* **Fuente:** Registro dinámico `Registries.BIOME` desde `server.registryAccess()` (excluyendo namespaces `minecraft`, `wanderers_quests`, `compatBlacklistMods` y biomas en `compatBlacklistBiomes`).  
* **Filtros:** Exclusión automática de biomas cuyo identificador incluya palabras técnicas (`void`, `test`, `debug`, `placeholder`, `empty`).  
* **Arquetipo asignado:** `cartographer`.

| Condición del Bioma | Rareza / Rango | Reputación y XP | Recompensa Base | Arquetipo |
| :---- | :---- | :---- | :---- | :---- |
| Overworld estándar (`#minecraft:is_overworld` / `#c:is_overworld` sin etiquetas extremas) | Poco Común (`UNCOMMON`, Rango 2\) | \+25 Rep / 120 XP | 6 Esmeraldas, 16 Antorchas, 4 Zanahorias doradas | `cartographer` |
| Cuevas/raros del Overworld (`#c:is_cave`, `#c:is_mushroom`, `#c:is_magical`, `#c:is_underground`) o Nether (`#minecraft:is_nether` / `#c:is_nether`) | Rara (`RARE`, Rango 3\) | \+60 Rep / 250 XP | 12 Esmeraldas, 1 Manzana dorada, 4 Botellas de experiencia | `cartographer` |
| End (`#minecraft:is_end` / `#c:is_end`) o biomas de dimensiones externas personalizadas | Épica (`EPIC`, Rango 4\) | \+150 Rep / 500 XP | 24 Esmeraldas, 2 Diamantes, 1 Manzana dorada | `cartographer` |

## **4.3 Estructuras Externas (`VISIT_STRUCTURE`)**

* **Fuente:** Registro dinámico `Registries.STRUCTURE` desde `server.registryAccess()` (excluyendo namespaces `minecraft`, `wanderers_quests`, `compatBlacklistMods` y estructuras en `compatBlacklistStructures`).  
* **Filtro de validez estricto:** La estructura debe pertenecer obligatoriamente a al menos un `StructureSet` registrado en el mundo activo, certificando su capacidad real de generación en partida.  
* **Arquetipos asignados:** `explorer` y `cartographer`.

| Condición de la Estructura | Rareza / Rango | Reputación y XP | Recompensa Base | Arquetipo |
| :---- | :---- | :---- | :---- | :---- |
| Estructura frecuente en Overworld (`spacing <= 24`) | Poco Común (`UNCOMMON`, Rango 2\) | \+25 Rep / 120 XP | 7 Esmeraldas, 4 Lingotes de hierro | `explorer / cartographer` |
| Estructura intermedia (`spacing` 25 a 40\) o ubicada en el Nether | Rara (`RARE`, Rango 3\) | \+60 Rep / 250 XP | 14 Esmeraldas, 1 Manzana dorada, 1 Diamante | `explorer / cartographer` |
| Estructura rara (`spacing > 40`) o en el End / dimensión externa | Épica (`EPIC`, Rango 4\) | \+150 Rep / 500 XP | 26 Esmeraldas, 2 Diamantes, 6 Botellas de experiencia | `explorer / cartographer` |

# **5\. Modelo de Datos, Traducciones Dinámicas y UI**

## **5.1 Extensión Retrocompatible del Modelo**

* **Estructura de `QuestDefinition`:** Se añaden los campos `Optional<String> sourceModId` y `Optional<String> dynamicTitleArg` sin romper la deserialización JSON estándar. En misiones estáticas ambos campos permanecen vacíos (`Optional.empty()`), asegurando que las 50 definiciones existentes en el mod no requieran modificaciones.  
* **Payload de Red:** `SyncQuestDefinitionsPayload` adapta su serializador `PacketCodec` escribiendo un booleano de presencia para cada campo opcional antes de enviar la cadena UTF.

## **5.2 Claves de Localización**

Las plantillas admiten resolución de argumentos dinámicos y están completamente sincronizadas entre idiomas:

* En Español (`assets/wanderers_quests/lang/es_es.json`):  
  * `quest.wanderers_quests.compat.mob.title`: `"Caza Exótica: %s"`  
  * `quest.wanderers_quests.compat.mob.description`: `"Elimina ejemplares de %s reportados en tierras cercanas."`  
  * `quest.wanderers_quests.compat.boss.title`: `"Contrato de Leyenda: %s"`  
  * `quest.wanderers_quests.compat.boss.description`: `"Derrota al formidable jefe %s para demostrar tu maestría en el Gremio."`  
  * `quest.wanderers_quests.compat.biome.title`: `"Expedición: %s"`  
  * `quest.wanderers_quests.compat.biome.description`: `"Explora y cartografía el bioma %s para los archivos del Gremio."`  
  * `quest.wanderers_quests.compat.structure.title`: `"Reconocimiento: %s"`  
  * `quest.wanderers_quests.compat.structure.description`: `"Localiza y adéntrate en la estructura %s."`  
  * `gui.wanderers_quests.mod_source_badge`: `"[%s]"`  
* En Inglés (`assets/wanderers_quests/lang/en_us.json`):  
  * `quest.wanderers_quests.compat.mob.title`: `"Exotic Hunt: %s"`  
  * `quest.wanderers_quests.compat.mob.description`: `"Eliminate %s spotted in nearby lands."`  
  * `quest.wanderers_quests.compat.boss.title`: `"Legendary Bounty: %s"`  
  * `quest.wanderers_quests.compat.boss.description`: `"Defeat the formidable boss %s to prove your mastery to the Guild."`  
  * `quest.wanderers_quests.compat.biome.title`: `"Expedition: %s"`  
  * `quest.wanderers_quests.compat.biome.description`: `"Explore and chart the %s biome for the Guild archives."`  
  * `quest.wanderers_quests.compat.structure.title`: `"Reconnaissance: %s"`  
  * `quest.wanderers_quests.compat.structure.description`: `"Locate and venture into the %s structure."`  
  * `gui.wanderers_quests.mod_source_badge`: `"[%s]"`

## **5.3 Resolución de Nombres y UI en Cliente**

El formateador `QuestTextFormatter` obtiene las etiquetas legibles según la naturaleza del target:

* **Entidades y Bosses:** `BuiltInRegistries.ENTITY_TYPE.get(targetId).getDescription()`, reflejando la traducción nativa instalada por el mod en el idioma actual del cliente.  
* **Biomas:** Consulta la clave `biome.<namespace>.<path>`. Si no está presente mediante `I18n.exists`, aplica una transformación de formato reemplazando guiones bajos y capitalizando palabras (`deep_dark` \-\> `Deep Dark`).  
* **Estructuras:** Consulta la clave `structure.<namespace>.<path>`, recurriendo a fallback de capitalización cuando no exista traducción directa.  
* **Insignia del Mod (`mod_source_badge`):** En `NpcContractScreen` y `QuestJournalScreen`, las tarjetas muestran el nombre legible del contenedor obtenido vía `FabricLoader.getInstance().getModContainer(modId)`. Si el contenedor no está presente o falla, se proyecta el `modId` capitalizado.

# **6\. Control de Saturación y Configuración (`config/wanderers_quests.json`)**

Se incorporan 12 propiedades al deserializador de `ModConfig.java`. Si el archivo de configuración existente carece de alguna clave, el cargador inyecta los valores predeterminados sin sobreescribir el resto del documento:

| Propiedad | Valor por Defecto | Función |
| :---- | :---- | :---- |
| `enableExternalModQuests` | `true` | Interruptor maestro para activar o desactivar la generación dinámica |
| `enableExternalMobQuests` | `true` | Habilita contratos automáticos de mobs y bosses de otros mods |
| `enableExternalBiomeQuests` | `true` | Habilita contratos automáticos de biomas de otros mods |
| `enableExternalStructureQuests` | `true` | Habilita contratos automáticos de estructuras de otros mods |
| `requireNaturalSpawnOrEgg` | `true` | Exige huevo generador o spawn en bioma para mobs no-boss, evitando entidades técnicas |
| `maxExternalQuestsPerMod` | `15` | Límite máximo de misiones autogeneradas por cada mod externo (priorizando bosses y variedad de rarezas) |
| `maxTotalExternalQuests` | `150` | Límite global de misiones autogeneradas para proteger memoria y tamaño de `SyncQuestDefinitionsPayload` |
| `maxExternalOfferRatio` | `0.40` | Porcentaje máximo de los 5–8 espacios de un NPC que pueden ocupar misiones externas (ej. máx. 2 de 5 en Rango 1; máx. 3 de 8 en Rango 5), garantizando siempre presencia de las misiones base |
| `compatBlacklistMods` | `[]` | Lista de `mod_id` ignorados completamente por el generador (`minecraft` y `wanderers_quests` siempre están excluidos internamente) |
| `compatBlacklistEntities` | `[]` | Lista de IDs `modid:entity` excluidos |
| `compatBlacklistBiomes` | `[]` | Lista de IDs `modid:biome` excluidos |
| `compatBlacklistStructures` | `[]` | Lista de IDs `modid:structure` excluidos |

## **6.1 Regulación en Tablón de Contratos (`QuestService.generateOffers`)**

Para resguardar la identidad del mod y asegurar la presencia de contratos principales:

1. Se evalúa el tope admisible de ofertas dinámicas:  
   `int maxExternalSlots = (int) Math.floor(maxOffers * config.maxExternalOfferRatio);`  
2. Si `enableExternalModQuests` es `true` y el catálogo contiene misiones dinámicas aptas para el rango y arquetipo del NPC, se eligen como máximo `maxExternalSlots`.  
3. Las posiciones restantes del tablón se llenan obligatoriamente con misiones nativas o provenientes de datapacks curados.  
4. Las ofertas seleccionadas se intercalan de manera uniforme utilizando un seed determinístico basado en el UUID del NPC y el día del mundo, garantizando variedad estética sin aleatoriedad volátil.

# **7\. Comandos de Diagnóstico y Extensión para Modpacks**

Se amplía la jerarquía de comandos en `QuestCommands.java` bajo el nivel de permisos 2 (operador del servidor):

* `/quests compat info`: Despliega en chat el estado general del subsistema: estado de `enableExternalModQuests`, recuento de mods detectados, contratos generados desglosados por categoría (`mobs`, `bosses`, `biomas`, `estructuras`), recuento por rango de rareza e indicación de si se alcanzaron los límites (`maxExternalQuestsPerMod` o `maxTotalExternalQuests`).  
* `/quests compat list [mod_id]`: Muestra la relación detallada de contratos dinámicos generados, indicando ID interno, target, rareza y tipo de objetivo. El argumento opcional `mod_id` filtra el catálogo por mod y ofrece autocompletado nativo mediante Brigadier.  
* `/quests reload`: Fuerza el reanálisis de archivos JSON estáticos, ejecuta nuevamente `DynamicModQuestGenerator`, purga de forma segura estados huérfanos de misiones removidas, resincroniza todos los clientes conectados e imprime en consola y chat el resultado consolidado (ejemplo: `50 misiones base + 64 dinámicas cargadas exitosamente`).

## **7.1 Tags de Datapack Incluidas por Defecto**

El mod incluye dos etiquetas JSON con soporte de sobreescritura limpia para autores de modpacks:

* `src/main/resources/data/wanderers_quests/tags/entity_type/compat_bosses.json`: Contenedor inicialmente vacío para que modpacks declaren como jefe entidades que carezcan de `#c:bosses` o `#fabric:bosses`.  
* `src/main/resources/data/wanderers_quests/tags/entity_type/compat_blacklist.json`: Contenedor inicialmente vacío para suprimir entidades no deseadas sin requerir modificaciones en la configuración general.

# **8\. Plan de Implementación y Checklist de Verificación (v1.2.0)**

1. **Configuración y Tags:** Extender `ModConfig.java` con los 12 parámetros de control, incorporar validación matemática en deserializadores (clampeo de `maxExternalOfferRatio` entre `0.0` y `1.0`), y situar los archivos base de etiquetas en `data/wanderers_quests/tags/entity_type/`.  
2. **Modelo y Red:** Incorporar los campos opcionales `sourceModId` y `dynamicTitleArg` en `QuestDefinition` y `SyncQuestDefinitionsPayload`. Verificar que la deserialización de las 50 misiones nativas existentes conserve 100% de compatibilidad binaria y funcional.  
3. **Lógica de Clasificación y Generación:** Desarrollar `ExternalQuestClassifier` y `DynamicModQuestGenerator` integrando la resolución de atributos vivos, comprobación de `StructureSet`, discriminación por HP y tags de boss, y asignación determinística de rarezas y drops.  
4. **Ciclo de Vida y Limpieza:** Acoplar la ejecución en `SERVER_STARTED`, `END_DATA_PACK_RELOAD` y `/quests reload`. Implementar la regla de descarte silencioso en `PlayerQuestData` cuando un contrato activo pertenezca a un mod externo removido.  
5. **Capa Visual y Lenguaje:** Actualizar `QuestTextFormatter`, `NpcContractScreen`, `QuestJournalScreen` y `QuestHudOverlay` para procesar variables dinámicas e imprimir la insignia `[Mod]`. Comprobar paridad total en `es_es.json` y `en_us.json`.  
6. **Validación y Diagnóstico:** Implementar comandos `/quests compat info` y `/quests compat list`. Ejecutar pruebas en entorno limpio (0 mods externos, confirmando 50 misiones base) y en entorno mixto (con mods de entidades, biomas y dimensiones externas, verificando topes y ratios).  
7. **Compilación Multi-Target y Publicación:** Elevar la versión a `1.2.0` en `gradle.properties`, ejecutar `./gradlew chiseledBuild` asegurando compilación sin advertencias en todos los subentornos de Stonecutter (1.21.1 a 1.21.4+), registrar cambios en `CHANGELOG.md` y `README.md`, y consolidar el release `v1.2.0`.

