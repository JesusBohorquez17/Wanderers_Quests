# **Documento de Diseño Técnico — Wanderer's Quests v1.3.0**

* Nombre clave: Gremio Especializado, Contratos Especiales Dinámicos y Jefe de la Aldea  
* Compatibilidad: Minecraft Fabric 1.21.x (Stonecutter 1.21.1 / 1.21.4+)  
* Base técnica: Extiende la arquitectura v1.2.1 (JSON data-driven, motor dinámico com.wanderersquests.compat, rotación diaria con getDayTime(), reemplazo puntual de ofertas y paridad es\_es / en\_us).

# **1\. Objetivos de la Actualización v1.3.0**

1. Especialización estricta de NPCs del Gremio: Dividir las misiones normales entre especialistas temáticos donde cada NPC otorga únicamente contratos de su disciplina sin mezclar categorías bajo ninguna circunstancia.  
2. Nuevo tipo de objetivo CRAFT\_ITEM: Incorporar contratos de fabricación y artesanía con detección precisa a nivel de inventario de salida (incluyendo soporte integral para Shift \+ Clic) y catálogo base distribuido por rangos para el intendente.  
3. Nuevo NPC raro — Jefe de la Aldea (village\_chief): Generación con probabilidad fija del 8% en aldeas del supramundo (evaluada de forma determinística y persistente una única vez por aldea) y oferta de contratos fijos e intransferibles sin rotación diaria ni reemplazo.  
4. Misiones Especiales (SPECIAL) 100% dinámicas y de dificultad extrema: Introducir una categoría completamente separada de LEGENDARY, de asignación exclusiva al Jefe de la Aldea y sin archivos JSON base predefinidos en disco; cada contrato se sintetiza proceduralmente en tiempo de ejecución a partir de los registros vivos del servidor (Vanilla \+ mods externos) con métricas de desafío superlativas.  
5. Sistema dinámico de recompensas variables: Implementar un motor procedural que ensambla paquetes masivos y equilibrados de recompensas escaladas por dificultad para cada contrato especial, combinando artefactos y armas de mods externos, tesoros endgame de Vanilla, botín secundario valioso y rangos dinámicos de experiencia y reputación.

# **2\. Especialización Estricta de NPCs del Gremio**

En versiones previas, los NPCs rellenaban sus cupos vacíos utilizando misiones fuera de su área cuando el catálogo resultaba insuficiente. En la versión 1.3.0, los intermediarios del gremio adoptan una especialización cerrada: no aceptan ni publican misiones ajenas a su taxonomía técnica asignada.

| ID interno (role) | Nombre visible (es\_es / en\_us) | Objetivos permitidos (estricto) | Misiones dinámicas de mods que hereda | Ubicación / Generación |
| :---- | :---- | :---- | :---- | :---- |
| hunter | Cazador del Gremio / Guild Hunter | KILL\_ENTITY, KILL\_BOSS | Mobs hostiles y jefes detectados en registros de mods | Campamentos de explorador y `/quests spawn hunter` |
| explorer | Cartógrafo del Gremio / Guild Cartographer | VISIT\_BIOME, VISIT\_STRUCTURE | Biomas registrados y estructuras activas de mods | Campamentos de explorador y `/quests spawn explorer` |
| gatherer | Intendente del Gremio / Guild Quartermaster | GATHER\_ITEM, CRAFT\_ITEM | Ítems de recolección y recetas de mods externos | Campamentos de explorador y `/quests spawn gatherer` |
| village\_chief | Jefe de la Aldea / Village Chief | Exclusivo categoría SPECIAL (100% dinámica) | Jefes Apex extremos, élites masivas, estructuras ultra-raras y crafteos de élite (Vanilla \+ mods) | Aldeas (`#minecraft:village`, 8%) y `/quests spawn village_chief` |

## **Reglas de comportamiento de los especialistas**

* Filtrado estricto sin mezcla: `QuestService` aplica un filtro de predicado sobre el pool base y el dinámico utilizando el `role` asignado al NPC. Si no existen suficientes contratos elegibles para cubrir los 5–8 cupos asociados al rango del gremio, la interfaz renderizará únicamente las ofertas disponibles en lugar de recurrir a la mezcla transversal de categorías.  
* Conservación del pipeline v1.2.1: Los tres especialistas del gremio (`hunter`, `explorer`, `gatherer`) mantienen el ratio probabilístico 50/50 entre misiones base y dinámicas de mods, el ciclo de rotación sincronizado mediante `getDayTime()`, el reemplazo puntual sobre el slot exacto tras la entrega y el refresco forzado vía `/quests refresh`.  
* Diversificación en campamentos del gremio: La lógica de generación procedural de campamentos reparte equitativamente los roles entre `hunter`, `explorer` y `gatherer` para evitar monopolios de una sola disciplina dentro de la misma estructura.  
* Identidad visual diferenciada: Cada rol cuenta con una capa de textura distintiva en su modelo de entidad, un color hexadecimal temático en su placa de nombre (NameTag) y el subtítulo representativo de su disciplina integrado en la cabecera de `NpcContractScreen`.

# **3\. Nuevo Tipo de Objetivo: Misiones de Crafteo (CRAFT\_ITEM)**

## **Detección técnica en Fabric 1.21.x**

La detección del evento de crafteo se implementa mediante un Mixin de baja sobrecarga inyectado en `ResultSlot#checkTakeAchievements(ItemStack)` o interceptando la invocación de `ItemStack#onCraftedBy`. La intercepción extrae el contexto del jugador (`ServerPlayer`) y el volumen transferido, despachando inmediatamente el evento a `QuestProgressEvents.onItemCrafted(ServerPlayer, ItemStack, int count)`.

## **Soporte para Shift \+ Clic**

A diferencia de los monitores de inventario que iteran pasivamente sobre los slots del jugador, la captura en `ResultSlot` calcula con precisión matemática la cantidad neta fabricada durante operaciones por lotes (`Quick Move` / Shift \+ Clic), previniendo desincronizaciones de conteo sin recurrir a escaneos periódicos en el tick del jugador.

## **Soporte de identificadores concretos y Tags**

El evaluador de objetivos valida el resultado contrastando tanto IDs exactos de ítems (`minecraft:blast_furnace`) como etiquetas del registro (`#c:chests/wooden`, `#minecraft:beds`), permitiendo que variantes incorporadas por mods completen la misma meta si comparten contrato funcional.

## **Retención de objetos**

A diferencia de los contratos de tipo `GATHER_ITEM`, que extraen del inventario los recursos solicitados al cobrar la recompensa, el objetivo `CRAFT_ITEM` verifica únicamente la acción de manufactura. El jugador conserva íntegramente los objetos fabricados en su inventario al momento de liquidar la misión.

## **Esquema JSON de referencia (CRAFT\_ITEM)**

```
{
  "id": "wanderers_quests:uncommon_craft_blast_furnace",
  "name": "quests.gatherer.craft_blast_furnace.title",
  "description": "quests.gatherer.craft_blast_furnace.desc",
  "category": "BASE",
  "rarity": "UNCOMMON",
  "min_rank": 2,
  "archetype": "gatherer",
  "objective": {
    "type": "CRAFT_ITEM",
    "target": "minecraft:blast_furnace",
    "amount": 3
  },
  "rewards": {
    "xp": 350,
    "reputation": 45,
    "items": [
      {
        "id": "minecraft:emerald",
        "count": 12
      }
    ]
  }
}
```

## **Catálogo base inicial de crafteo (15 misiones para gatherer)**

| Rango de Gremio | Rareza | Contratos Base Implementados | Requisitos Técnicos |
| :---- | :---- | :---- | :---- |
| Rango 1 | COMMON | Ensamblaje de Contenedores | 4 cofres (`#c:chests/wooden`) |
| Rango 1 | COMMON | Defensas Iniciales | 2 escudos (`minecraft:shield`) |
| Rango 1 | COMMON | Luminaria Forestal | 16 antorchas de carbón vegetal (`minecraft:torch`) |
| Rango 1 | COMMON | Campamento Base | 4 hogueras (`minecraft:campfire`) |
| Rango 2 | UNCOMMON | Fundición Avanzada | 3 altos hornos (`minecraft:blast_furnace`) |
| Rango 2 | UNCOMMON | Metalurgia Pesada | 2 yunques (`minecraft:anvil`) |
| Rango 2 | UNCOMMON | Estudios Arcanos | 1 mesa de encantamientos (`minecraft:enchanting_table`) |
| Rango 2 | UNCOMMON | Instrumentación de Navegación | 1 brújula (`minecraft:compass`) y 1 reloj (`minecraft:clock`) |
| Rango 3 | RARE | Mecanismos de Precisión | 4 pistones pegajosos (`minecraft:sticky_piston`) |
| Rango 3 | RARE | Preparación Alquímica | 1 soporte de pociones (`brewing_stand`) y 8 ojos de ender |
| Rango 3 | RARE | Logística de Vacío | 2 cajas de shulker (`#c:shulker_boxes`) |
| Rango 4 | EPIC | Iluminación de las Profundidades | 1 conducto (`minecraft:conduit`) |
| Rango 4 | EPIC | Carga Dimensional | 4 cristales del End (`minecraft:end_crystal`) |
| Rango 4 | EPIC | Riqueza Consolidada | 1 bloque de diamantes (`minecraft:diamond_block`) |
| Rango 5 | LEGENDARY | Metalurgia de Netherite | 1 bloque de Netherite (`minecraft:netherite_block`) |
| Rango 5 | LEGENDARY | Armamento de Vanguardia | 1 pieza de armadura de Netherite o 1 maza (`minecraft:mace`) |

# **4\. Nuevo NPC Raro: Jefe de la Aldea (village\_chief)**

## **Mecánica de aparición (8% por aldea)**

* Detección universal desacoplada: El servidor ejecuta una verificación espacial en un bucle programado (cada 60–100 ticks) cuando un jugador se desplaza por el mundo. El sistema consulta si la posición corresponde a una estructura categorizada bajo el tag `#minecraft:village`. Al no modificar estructuras Jigsaw en disco, el sistema opera de forma agnóstica ante modificadores de terreno como Towns and Towers, CTOV, Structory o Terralith.  
* Persistencia única por aldea (`VillageChiefSavedData`): Cada aldea es identificada a través del `ChunkPos` de origen de su `StructureStart`. Dicho punto se evalúa una sola vez en el ciclo de vida del mundo frente a la directiva configurable `villageChiefSpawnChance = 0.08` (8%). Los estados resultantes (aprobado o descartado) se guardan en el almacenamiento NBT del mundo (`SavedData`).  
* Generación protegida: De resultar positiva la tirada, se invoca una única entidad `village_chief` en una coordenada segura dentro del área central de la aldea, priorizando la vecindad inmediata de la campana comunal (`minecraft:bell`). El NPC posee atributos de invulnerabilidad a daño convencional, persistencia nativa (no ejecuta despawn) y un radio acotado de patrullaje.

## **Ciclo de vida de contratos limitados por NPC**

* Lote determinístico e inmutable: Cada instancia del Jefe de la Aldea genera una colección de 1 a 3 contratos especiales (`villageChiefMinQuests: 1`, `villageChiefMaxQuests: 3`). La generación se alimenta del `npcUuid` como semilla criptográfica, garantizando la consistencia del lote entre reinicios.  
* Inmunidad al ciclo de rotación: Los contratos del Jefe no se reinician al transcurrir la noche, no responden al incremento de ticks por comandos de tiempo (`/time add 24000`), no reaccionan a `/quests refresh` y no generan contratos sucesores al ser liquidados.  
* Persistencia por jugador: El estado de interacción se preserva en `PlayerQuestData` mediante un mapeo de tipo `Map<UUID, Set<ResourceLocation>> completedChiefContracts`. En entornos multijugador, cada usuario dispone de una única oportunidad para reclamar y completar el lote asignado a ese cacique específico.  
* Estado de contratos agotados: Una vez que el jugador completa la totalidad de los contratos vinculados al `npcUuid`, la interfaz bloquea nuevos accesos emitiendo una notificación honorífica: *"Los decretos de este líder comunal han sido satisfechos. Busca nuevas aldeas para asumir mayores desafíos"*.

# **5\. Misiones Especiales (SPECIAL) — 100% Dinámicas y Dificultad Extrema**

## **Principio de diseño fundamental**

* Ausencia absoluta de plantillas estáticas: No existen archivos JSON predefinidos para la categoría `SPECIAL`. Todo contrato es sintetizado en tiempo de ejecución por `DynamicSpecialQuestGenerator`, inspeccionando en tiempo real las instancias vivas de los registros de Vanilla y de los mods vinculados en el entorno de ejecución.  
* Aislamiento visual y de categoría: Las misiones `SPECIAL` operan fuera de la escala tradicional de rangos (1 a 5\) y de la categoría `LEGENDARY`. En `NpcContractScreen`, estas misiones implementan un marco carmesí real (`#FF2E63`), borde perimetral dorado doble, una etiqueta identificativa `[ESPECIAL]` (o `[ESPECIAL • Mod]` si el contenido nuclear proviene de un namespace externo) y un aviso de advertencia visual de Peligro Extremo si el jugador no cumple con un rango de experiencia sugerido (`minRank: 1` por defecto).

## **Generación procedural de retos (Vanilla \+ Mods Externos)**

| Familia de Misión | Criterios de Escaneo de Registros | Escalado de Dificultad Extrema |
| :---- | :---- | :---- |
| Jefes Apex (`KILL_BOSS`) | Escanea `BuiltInRegistries.ENTITY_TYPE` localizando entidades en `#c:bosses`, `#wanderers_quests:compat_bosses` o con HP base \$\\ge 200\$. Abarca Vanilla (Warden, Wither, Ender Dragon) y mods (Cataclysm, Bosses of Mass Destruction, AdventureZ). | HP entre 200 y 300: 1 a 2 bajas requeridas.HP \> 300 o jefe dimensional: 1 baja garantizada (2 bajas en Tier III). |
| Purgas de Élite (`KILL_ENTITY`) | Escanea entidades de `MobCategory.MONSTER` con HP base \$\\ge 45\$ o modificadores de daño sustanciales (Piglin Brute, Ravager, Evoker, Wither Skeleton, Breeze, Elder Guardian, y élites externas). Descarta proyectiles y entidades auxiliares. | Escalado volumétrico masivo: exige entre 12 y 40 bajas, calculadas de forma inversamente proporcional a la salud unitaria de la entidad. |
| Expediciones Ultra-Raras (`VISIT_STRUCTURE`) | Escanea `Registries.STRUCTURE` sobre `StructureSets` activos cuyo valor de espaciado sea \$\\ge 36\$. Localiza estructuras remotas Vanilla (Ancient City, Trial Chambers) y megamazmorras de mods externos. | Exige incursión profunda y geolocalización en coordenadas extremas. |
| Maestría Artesanal Extrema (`CRAFT_ITEM`) | Escanea recetas en `RecipeManager` cuyo resultado posea rareza `RARE` o `EPIC`, o coste de componentes hiper-denso. Filtra bloques de comando y componentes técnicos. | Demanda manufactura de 1 a 2 ítems míticos (ej. Faro, Maza, Bloque de Netherite, reliquias modulares de mods). |

## **Variabilidad y puntuación de dificultad (Difficulty Score)**

* Ensamblaje determinístico por slot: Cada contrato se estructura sobre la fórmula de dispersión pseudoaleatoria `Hash(npcUuid + slotIndex)`, asignando IDs técnicos consistentes bajo el formato `special_dyn_<npcShortId>_<slot>`.  
* Difficulty Score: El generador evalúa las propiedades del objetivo y asigna un rango de dificultad clasificado en:  
  * Tier I: Muy Difícil  
  * Tier II: Extremo  
  * Tier III: Pesadilla  
* Plantillas semánticas: Los títulos y glosas descriptivas se construyen a partir de literales dinámicos localizados en `es_es.json` y `en_us.json` (ejemplo: `"quest.special.kill_boss.title": "Decreto Comunal: Aniquilación de %s"` o `"quest.special.craft.desc": "El Jefe exige forjar un artefacto sin precedentes: %s"`).

# **6\. Motor Dinámico de Recompensas Variables**

Las recompensas de los contratos `SPECIAL` se generan mediante un cálculo algorítmico individual que garantiza la no repetición de paquetes entre misiones distintas y su inmutabilidad durante la inspección del contrato.

## **Estructura del paquete de recompensas (3 Capas)**

```
[ Paquete de Recompensas SPECIAL ]
  ├── Capa 1: Recompensa Principal Rara (Garantizada, 1 ítem de alto impacto)
  │     ├── 75% Mods Externos (DynamicRewardScanner: daño >= 7.5, armadura >= 4, etc.)
  │     └── 25% Vanilla Endgame (Núcleo pesado, Elitros, Armadura Netherite épica, etc.)
  ├── Capa 2: Botín Secundario Masivo (1 a 3 lotes variables ponderados por Tier)
  │     └── Netherite, diamantes, esmeraldas, frascos de XP, libros encantados nivel máx.
  └── Capa 3: Progresión Numérica Dinámica (Escalada según Difficulty Score)
        ├── Experiencia: 800 - 2800 XP
        └── Reputación: 150 - 350 puntos
```

## **Capa 1: Recompensa Principal Rara**

* DynamicRewardScanner: Durante el inicio del servidor o al invocar `/quests reload`, el escáner audita `BuiltInRegistries.ITEM` sobre namespaces ajenos a `minecraft`. Extrae ítems que cumplan con:  
  * Componente `DataComponents.RARITY` configurado en `RARE` o `EPIC`.  
  * Equipamiento bélico (`#minecraft:swords`, `#minecraft:axes`, `#c:tools/melee_weapon`, `#c:tools/ranged_weapon`, `#c:armors`) con atributos: `ATTACK_DAMAGE >= 7.5`, `ARMOR >= 4` o `ARMOR_TOUGHNESS >= 2`.  
  * Asignación explícita en la lista blanca de configuración o en el tag `#wanderers_quests:chief_rare_rewards`.  
* Filtros de seguridad e integridad: Se excluyen automáticamente armas con daño anómalo (`ATTACK_DAMAGE > maxRewardAttackDamage`, configurado en 40.0), huevos generadores (`SpawnEggItem`), bloques de operador (`GameMasterBlockItem`), estructuras técnicas y objetos cuyo identificador contenga cadenas reservadas (`debug`, `creative`, `admin`, `test`, `dev`, `placeholder`, `icon`, `dummy`, `trophy`, `key`). Asimismo, se respeta la exclusión forzada de `chiefRewardBlacklist` y del tag `#wanderers_quests:chief_reward_blacklist`.  
* Ponderación Vanilla vs Mods: Si el registro arroja elementos externos válidos, se aplica un factor probabilístico de selección (`chiefModdedRewardChance: 0.75`). El porcentaje residual (o el 100% en instalaciones Vanilla) recurre al inventario selecto endgame: Núcleo Pesado (`heavy_core`), Tridente, Manzana Dorada Encantada, Tótem de la Inmortalidad, Plantillas de Herrería raras (Silence, Ward, Spire, Eye), Élitros (exclusivos de Tier III) o equipo de Netherite con encantamientos de nivel máximo generados dinámicamente.

## **Capa 2: Botín Secundario Variable**

Cada misión complementa el artefacto principal sorteando de 1 a 3 lotes auxiliares basados en su Tier de dificultad:

* Lingotes de Netherite (1–3 unidades)  
* Fragmentos de Netherite (2–6 unidades)  
* Diamantes en bruto o refinados (6–16 unidades)  
* Bloques o gemas de Esmeralda (16–48 unidades)  
* Bloques compactos de Oro / Esmeralda (2–6 unidades)  
* Frascos de Experiencia concentrada (16–32 unidades)  
* Libros de Encantamiento con niveles tope (Reparación, Filo V, Protección IV, Fortuna III, Saqueo III, Eficiencia V, Irrompibilidad III)

## **Capa 3: Experiencia y Reputación Dinámicas**

Se aplican asignaciones lineales ajustadas con factores de dispersión pseudoaleatoria:

* Tier I: 800 – 1,400 XP \| 150 – 200 Reputación  
* Tier II: 1,401 – 2,100 XP \| 201 – 280 Reputación  
* Tier III: 2,101 – 2,800 XP \| 281 – 350 Reputación

## **Interfaz gráfica y diagnósticos**

* Renderizado nativo del ItemStack: `NpcContractScreen` instancia directamente el stack real en memoria, permitiendo el despliegue del halo de encantamiento, balance de durabilidad y visualización completa del tooltip de componentes al pasar el cursor (atributos de daño, armadura, efectos de poción e información de mods).  
* Comandos de control administrativo (Nivel de permiso OP 2):  
  * `/quests spawn <hunter|explorer|gatherer|village_chief>`: Invoca al especialista seleccionado en las coordenadas del ejecutor.  
  * `/quests compat rewards [mod_id]`: Imprime en la consola/chat los ítems calificados por `DynamicRewardScanner`, detallando atributos evaluados y rarezas asignadas.  
  * `/quests compat special`: Genera un volcados de depuración con los objetivos activos categorizados por el generador dinámico (Apex Bosses, Élites, Estructuras y Recetas de Crafteo).

# **7\. Configuración Retrocompatible (config/wanderers\_quests.json)**

```
{
  "strictNpcSpecialization": true,
  "enableVillageChief": true,
  "villageChiefSpawnChance": 0.08,
  "villageChiefMinQuests": 1,
  "villageChiefMaxQuests": 3,
  "villageChiefMinRank": 1,
  "enableDynamicRareRewards": true,
  "chiefModdedRewardChance": 0.75,
  "maxRewardAttackDamage": 40.0,
  "chiefRewardBlacklist": [],
  "chiefRewardWhitelist": [],
  "specialBossMinHealth": 200.0,
  "specialEliteMinHealth": 45.0,
  "specialStructureMinSpacing": 36
}
```

# **8\. Plan de Implementación por Hitos (Optimizado para Google Antigravity)**

El desarrollo se divide en cuatro fases modulares estructuradas para el motor de ejecución Gemini 4 Neon (Medium), manteniendo los cambios de código compactos, auditables y sin desbordamiento de contexto.

| Hito | Alcance de Implementación | Componentes Técnicos Centrales | Criterios de Aceptación |
| :---- | :---- | :---- | :---- |
| Hito 1 | CRAFT\_ITEM y Especialistas | `ResultSlotMixin`, `QuestProgressEvents`, registros JSON (15 misiones gatherer), filtrado en `QuestService`. | Captura correcta de crafteo con Shift \+ Clic sin consumo de inventario al entregar. Separación estricta de roles sin mezcla. |
| Hito 2 | Motor Dynamic SPECIAL | `DynamicSpecialQuestGenerator`, `SpecialQuestModel`, inyectores visuales carmesí en `NpcContractScreen`, comando `/quests compat special`. | Generación procedural en memoria a partir de registros vivos (Tier I–III). Ausencia de JSONs base en disco. |
| Hito 3 | Entidad Village Chief y Lógica | `VillageChiefEntity`, `VillageChiefSavedData`, inyección en tick de mundo, validación de `#minecraft:village`, seguimiento NBT por jugador. | Tasa de spawn fija al 8% evaluada una vez por aldea. Lote inmutable de 1–3 misiones determinísticas sin refresco. |
| Hito 4 | Recompensas Dinámicas y Build | `DynamicRewardScanner`, `DynamicRewardRoller`, renderizado de tooltips nativos en GUI, comando `/quests compat rewards`, Stonecutter multi-versión. | Filtrado de balance de armas/armaduras (mods y vanilla). Compilación limpia en Stonecutter (`chiseledBuild`) para 1.21.1 y 1.21.4+. |

