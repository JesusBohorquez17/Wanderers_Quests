# **Documento de Diseño Técnico — Wanderer's Quests v1.4.0**

* **Nombre clave:** Nómadas de la Frontera (Actualización Visual y Estructural)  
* **Compatibilidad:** Minecraft Fabric 1.21.1, 1.21.4 y 1.21.5 (Stonecutter multi-versión)  
* **Base técnica:** Extiende la arquitectura v1.3.0 (especialistas estrictos hunter/explorer/gatherer, Jefe de la Aldea al 8%, contratos SPECIAL dinámicos y recompensas God-Roll), 100% retrocompatible con mundos existentes y sin dependencias externas (sin GeckoLib).

# **Sección 1\. Objetivos de la Actualización v1.4.0**

* **Sistema universal de climas (BiomeClimate):** Adaptar automáticamente el aspecto de los NPCs y de sus estructuras al bioma en el que aparecen, funcionando de forma nativa tanto en biomas Vanilla como en biomas de mods externos (Terralith, Biomes O' Plenty, Regions Unexplored, etc.).  
* **NPCs con presencia imponente y estética nómada rústica:** Elevar el porte visual de los NPCs del Gremio y del Jefe de la Aldea combinando escala nativa (Attributes.SCALE), equipamiento cosmético en mano y una arquitectura de skins 64x64 en dos capas con relieve 3D.  
* **De carpa básica a Choza-Cabaña Nómada llamativa:** Sustituir y evolucionar la tienda de campaña sencilla por un puesto avanzado estilo choza-cabaña rústica (9x9 a 11x11 bloques) con techo a dos aguas, chimenea con humo real, mástil con estandarte, iluminación nocturna cálida, decoración según especialista y cimentación automática adaptable al terreno.  
* **Facilidad de personalización artística:** Utilizar texturas estándar humanoide 64x64 con capa exterior 3D para que cualquier skin pueda ser retocada o sustituida fácilmente mediante Blockbench, Aseprite o Resource Packs sin tocar código Java.

# **Sección 2\. Sistema Universal de Climas (BiomeClimate)**

En lugar de vincular texturas a identificadores de biomas individuales (lo que rompería la compatibilidad con dimensiones y biomas personalizados), un clasificador central denominado `BiomeClimate.fromBiome(Holder<Biome>)` procesa las propiedades del bioma y determina uno de los 5 climas universales evaluando en orden estricto de prioridad:

1. **Etiquetas convencionales y vanilla:** Evaluación de tags registradas en el registro de biomas:  
   * Frío: `#c:is_cold`, `#c:is_snowy`, `#minecraft:is_mountain`.  
   * Árido: `#c:is_desert`, `#c:is_badlands`, `#c:is_savanna`.  
   * Húmedo: `#c:is_jungle`, `#c:is_swamp`.  
   * Oscuro / Sombrío: `#c:is_spooky`, `#c:is_dark_forest`.  
2. **Respaldo dinámico universal (Vanilla y Mods externos):** Si el bioma no posee tags concluyentes, se evalúan sus parámetros termodinámicos y de precipitación nativos:  
   * `cold`: Temperatura base \$\\le 0.15\$ o precipitación clasificada como nieve (`Biome.Precipitation.SNOW`).  
   * `arid`: Temperatura base \$\\ge 1.0\$ y régimen sin precipitación (`Biome.Precipitation.NONE`).  
   * `humid`: Temperatura base \$\\ge 0.8\$ con humedad alta comprobada (asociado a pantano, selva tropical o manglar).  
   * `dark`: Bosques con baja transmitancia de luz de dosel o biomas sombríos/profundos (incluyendo pale garden).  
   * `temperate`: Estado predeterminado (fallback) para cualquier rango templado estándar.

| Clima (ID) | Biomas Típicos (Vanilla y Mods) | Vestimenta Nómada Rústica | Paleta Arquitectónica de Cabaña |
| :---- | :---- | :---- | :---- |
| `cold` | Taiga nevada, llanuras nevadas, picos helados, biomas árticos de mods | Abrigo grueso con cuello y hombros de piel, capucha forrada, guantes y botas altas; tonos hueso, gris lobo y azul pizarra | Troncos de abeto, adoquín/pizarra, nieve en tejado, fogata activa y estandartes azul hielo/blanco |
| `arid` | Desierto, sabana, badlands/mesetas, cañones secos de mods | Túnica ligera de lino desgastado, pañuelo/turbante contra tormentas de arena, cinturones de cuero; tonos arena, ocre y terracota | Arenisca cincelada o acacia, ladrillos de barro/terracota, toldo de sombra y braseros |
| `humid` | Jungla, pantano, manglar, bosques tropicales/húmedos de mods | Poncho impermeable gastado, vendas en antebrazos, amuletos de hueso/madera, sombrero ancho o capucha de hojas; tonos oliva, barro y musgo | Madera de manglar o jungla, ladrillos de barro, techo con musgo/hojas y faroles colgantes con cadenas |
| `temperate` | Llanuras, bosques, prados, abedules, taiga normal | Capa de viajero raída, peto de cuero curtido con correas, botas embarradas; tonos cuero viejo, verde bosque y lana cruda | Roble y roble oscuro, adoquín musgoso, chimenea con humo real, barriles y faroles cálidos |
| `dark` | Bosque oscuro, biomas sombríos, pale garden o biomas tétricos de mods | Abrigo largo color carbón, máscara o capucha cerrada, hebillas de bronce/cobre oxidado y detalles oscuros | Pizarra profunda (deepslate), roble oscuro, rejas de hierro y linternas cálidas o de almas |

# **Sección 3\. Rediseño de NPCs Imponentes y Nómadas (GuildNpcEntity)**

La entidad `GuildNpcEntity` aprovecha las APIs nativas de entidades vivas de Fabric 1.21.x para proyectar autoridad visual sin romper la navegación dentro de estructuras.

## **1\. Escala Nativa Controlada (Attributes.SCALE)**

* **Especialistas (`explorer`, `gatherer`):** Escala configurada en `1.06`. Proporciona una silueta ligeramente más robusta y alta que el jugador estándar y los aldeanos, permitiendo transitar puertas convencionales de 2 bloques sin colisiones atascadas.  
* **Fuerza y Autoridad (`hunter`, `village_chief`):** Escala configurada en `1.10`. Otorga una presencia visiblemente imponente en campamentos y plazas de aldea.  
* **Control:** Valores centralizados y parametrizables vía `ModConfig`, con bypass de desactivación global.

## **2\. Arquitectura de Renderizado en 2 Capas (RenderLayer Humanoide 64x64)**

* **Capa 1 (Base Climática — 5 texturas PNG):** Renderiza la malla humanoide completa, representando el físico curtido y el abrigo base dictado por el `BiomeClimate`. Explota sistemáticamente la segunda capa (outer layer) del modelo humanoide estándar (sombrero, chaqueta, mangas y pantalones) para generar volumen físico 3D real (capuchas, solapas de piel, bufandas y dobladillos de botas).  
* **Capa 2 (Overlay de Rol — 4 texturas PNG con canal alfa):** Se implementa mediante un `FeatureRenderer` dedicado registrado en la pipeline del renderizador de la entidad. Superpone con transparencia estricta los arreos y distintivos gremiales sobre la base climática, sin alterar ni ocultar el abrigo.  
* **Matriz de Combinatoria:** 5 bases climáticas \$\\times\$ 4 roles funcionales producen **20 variantes únicas** a partir de únicamente 9 archivos de textura. Esto asegura que un Jefe de la Aldea generado en una tundra vista el manto carmesí sobre un abrigo de pieles ártico, o sobre una túnica de lino en el desierto.

## **3\. Equipamiento Visual Cosmético**

Los ítems se configuran con `dropChance = 0.0f` en todos los slots de inventario (`EquipmentSlot`). Son netamente estéticos, inmutables ante la muerte y conservan la condición de inmunidad a daño convencional del NPC:

* `hunter`: Hacha de hierro/netherite o ballesta en mano principal (`MAINHAND`); escudo o trofeo decorativo opcional en mano secundaria (`OFFHAND`).  
* `explorer`: Espada corta o mapa cartográfico en mano principal; catalejo, brújula o linterna en mano secundaria.  
* `gatherer`: Pico de hierro o fardo de provisiones (`bundle`) en mano principal; linterna rústica en mano secundaria.  
* `village_chief`: Espada ceremonial con brillo de encantamiento cosmético en mano principal; estandarte heráldico carmesí/dorado en mano secundaria.

## **4\. Persistencia NBT, Sincronización y Comandos**

* **Persistencia y Sincronización:** La propiedad `biomeVariant` se almacena como `String` en el NBT de la entidad y se registra mediante `SynchedEntityData` para garantizar consistencia cliente-servidor inmediata al cargar chunks.  
* **Fijación de Clima:** Durante el spawn procedural, la entidad evalúa el bloque de apoyo una sola vez y almacena el resultado permanentemente; el NPC no transmuta su indumentaria si es empujado a otro bioma. Los NPCs preexistentes de versiones v1.3.0 sin tag NBT asignada ejecutan la autodetección geográfica una única vez al iniciar el tick de carga.  
* **Comando Administrativo (OP Nivel 2):**  
  `/quests spawn <hunter|explorer|gatherer|village_chief> [cold|arid|humid|temperate|dark]`  
  Si se omite el parámetro opcional de clima, se computa el `BiomeClimate` actual del jugador; si se explicita, fuerza la variante indicada para propósitos de depuración o construcción personalizada.

# **Sección 4\. Especificación del Pack de Skins Nómadas Rústicas (64x64)**

Estructura de archivos bajo el directorio de recursos `assets/wanderers_quests/textures/entity/`:

## **Bases Climáticas (5 archivos)**

* `nomad_base_cold.png`: Parka nórdica con cuello y hombreras gruesas de piel de lobo, capucha térmica, mitones de cuero pesado y botas forradas; paleta hueso, gris ceniza y azul pizarra.  
* `nomad_base_arid.png`: Túnica ligera con remiendos de lino, tagelmust/turbante protector contra polvo, tahalí y correajes de cuero agrietado; paleta arena, ocre tostado y terracota.  
* `nomad_base_humid.png`: Poncho de fibra vegetal encerada, tiras de vendaje en antebrazos, collares de cuentas y madera tallada; paleta verde oliva apagado, fango y corteza húmeda.  
* `nomad_base_temperate.png`: Capote de paño rústico gastado, peto de cuero endurecido con hebillas de hierro, calzas y botas salpicadas de lodo; paleta cuero curtido, musgo y lana cruda.  
* `nomad_base_dark.png`: Abrigo largo cruzado color carbón, cuello alzado, pasamontañas sombrío y remaches de bronce envejecido; paleta negro hollín, gris pizarra y bronce pátina.

## **Overlays de Rol (4 archivos con transparencia estricta)**

* `role_overlay_hunter.png`: Hombrera con colmillos/hueso tallado, bandolera con dardos/cuchillo de desuello y pañuelo carmesí oscuro.  
* `role_overlay_explorer.png`: Tahalí con estuches de pergaminos/mapas de cuero, brújula metálica fijada al cinto y fular añil/ámbar.  
* `role_overlay_gatherer.png`: Mandil de faena con refuerzos de cuero, alforjas de recolección y cinchas para mochila dorsal.  
* `role_overlay_village_chief.png`: Manto señorial carmesí (`#FF2E63`) ribeteado con bordados en hilo de oro, fíbula heráldica y tiara de hierro repujado.

## **Requisitos Técnicos de Arte**

* **Dimensiones:** Formato estándar 64x64 RGBA.  
* **Técnica Textil:** Sombreado pixel art manual que represente desgaste, fibras e imperfecciones, suprimiendo colores planos saturados.  
* **Volumetría:** Empleo exhaustivo de la segunda capa de la textura (UV de Hat, Jacket, Sleeves, Pants) para proyectar relieve tridimensional en hombreras, capuchas y cinturones.  
* **Compatibilidad Abierta:** Totalmente editable mediante Blockbench, Aseprite o reemplazable vía Resource Packs externos sin recompilación de binarios.

# **Sección 5\. Nueva Estructura: Choza-Cabaña Nómada Adaptable**

La cabaña sustituye a la tienda provisional previa mediante una presencia arquitectónica permanente y robusta en el mundo.

## **Arquitectura y Puntos Focales**

* **Dimensiones:** Huella de 9x9 a 11x11 bloques con planta estructural de troncos verticales en las esquinas, vigas de enlace horizontales y techumbre a dos aguas con aleros pronunciados (voladizo de escaleras y losas). Dispone de un porche frontal cubierto donde el especialista atiende junto al tablón de contratos del Gremio.  
* **Mástil de Reconocimiento:** Poste vertical central de 7 a 9 bloques de elevación coronado con el estandarte representativo del Gremio, codificado según el clima y la especialidad.  
* **Chimenea Funcional:** Estructura de mampostería lateral con hoguera activa (`CampfireBlock`), incorporando un bloque de heno inferior (`HayBlock`) para cuadruplicar la altura de la columna de humo de partículas, actuando como faro de señalización diurna.  
* **Iluminación Nocturna:** Faroles suspendidos por cadenas de hierro bajo el porche frontal y fogata exterior comunitaria flanqueada por troncos horizontales a modo de bancos rústicos.

## **Ambientación Específica por Especialista**

* `hunter`: Soporte para armadura con restos de cuero/malla, piedra de afilar, barriles con suministros y calaveras o astas decorativas en la viga frontal.  
* `explorer`: Mesa de cartografía, atril con libro de bitácora, faroles de navegación adicionales y fardos de viaje apilados.  
* `gatherer`: Mesa de trabajo, alto horno o yunque rústico, estantes de almacenamiento y barriles con productos botánicos/minerales.

## **Cimentación Automática Inteligente**

Durante la generación sobre terreno escarpado, la lógica de emplazamiento traza vectores descendentes desde el perímetro exterior del piso de la cabaña hasta contactar con el primer bloque sólido (`#minecraft:inside_step_sound_blocks`), rellenando los huecos con pilares estructurales de piedra y madera para eliminar cualquier suspensión aérea de la estructura.

| Clima | Troncos / Estructura | Paredes / Techo | Piedra / Cimiento | Iluminación y Detalles |
| :---- | :---- | :---- | :---- | :---- |
| `cold` | Abeto (`spruce_log`) | Tablones y escaleras de abeto con capas de nieve en los aleros | Adoquín y ladrillos de piedra | Fogata exterior viva, linternas cálidas, estandarte azul hielo y blanco |
| `arid` | Acacia o roble descortezado | Arenisca lisa y cincelada, ladrillos de barro, terracota y toldo de lana ocre | Arenisca y terracota compacta | Braseros abiertos, linternas protegidas, estandarte terracota y arena |
| `humid` | Manglar o jungla | Madera de manglar/jungla, ladrillos de fango y enredaderas/hojas integradas | Adoquín musgoso y barro empaquetado | Linternas suspendidas con cadenas, estandarte verde musgo y ámbar |
| `temperate` | Roble y roble oscuro | Muros de roble con tejado de roble oscuro a dos aguas | Adoquín y adoquín musgoso | Chimenea de leña humeante, barriles, faroles cálidos, estandarte verde y crema |
| `dark` | Roble oscuro (`dark_oak_log`) | Tablones oscuros y tejas de pizarra profunda | Adoquín de pizarra profunda (`cobbled_deepslate`) | Rejas de hierro, linternas de almas o cálidas, estandarte carbón y carmesí |

# **Sección 6\. Configuración Retrocompatible (config/wanderers\_quests.json)**

El archivo de configuración preserva la totalidad de claves existentes de la v1.3.0 e introduce los nuevos parámetros visuales y arquitectónicos con valores por defecto equilibrados:

```
{
  "contractCooldownTicks": 24000,
  "specialContractMaxActive": 1,
  "villageChiefSpawnChance": 0.08,
  "enableBiomeAdaptation": true,
  "enableNpcImposingScale": true,
  "enableNpcCosmeticGear": true,
  "npcSpecialistScale": 1.06,
  "npcImposingScale": 1.10,
  "enableNomadCabinStructures": true
}
```

# **Sección 7\. Plan de Implementación por Hitos (Optimizado para Google Antigravity)**

| Hito | Alcance Técnico | Criterio de Aceptación y Validación |
| :---- | :---- | :---- |
| **Hito 1** | **Climas, Presencia Imponente y Render Multicapa**\* Clasificador `BiomeClimate` (evaluación tags \+ fallback dinámico).\* Sincronización `SynchedEntityData` y NBT de `biomeVariant`.\* Inyección de `Attributes.SCALE` en la creación de la entidad.\* Asignación de equipo cosmético (`dropChance = 0.0f`).\* Implementación del `FeatureRenderer` de 2 capas (base \+ overlay temporal).\* Registro del comando `/quests spawn <rol> [clima]`. | Ejecutar `/quests spawn hunter cold` y `/quests spawn village_chief arid`. Verificar la escala diferenciada (1.06 vs 1.10), ítems en mano sin caída al interactuar o eliminar, retención del clima tras guardar/recargar el mundo y renderizado multicapa libre de artefactos. |
| **Hito 2** | **Pack de Skins Nómadas Rústicas (64x64)**\* Modelado 2D/3D y exportación de 5 texturas `nomad_base_<clima>.png`.\* Exportación de 4 overlays transparentes `role_overlay_<rol>.png`.\* Calibración de profundidades en capas secundarias del modelo humanoide.\* Validación visual de renderizado en cliente. | Inspeccionar en entorno de ejecución las 20 permutaciones posibles (4 roles \$\\times\$ 5 climas). Validar el volumen tridimensional de solapas y capuchas, la visibilidad de los complementos de rol sobre abrigos árticos y la correcta visibilidad de las etiquetas de nombre. |
| **Hito 3** | **Choza-Cabaña Nómada Adaptable y Build Multi-Versión**\* Generador procedural de estructura de cabaña (huella 9x9 a 11x11).\* Lógica de cimentación automática en pendientes escarpadas.\* Ensamblado de chimenea de alto tiro y mástil con estandarte.\* Decoración dinámica según el rol del especialista asignado.\* Factoría de paletas por `BiomeClimate`.\* Compilación en Stonecutter para Fabric 1.21.1, 1.21.4 y 1.21.5. | Generar estructuras en biomas polares, llanuras, selvas, desiertos y bosques oscuros. Comprobar que ninguna cabaña quede suspendida en el aire, que los materiales y el NPC concuerden con el entorno y verificar ejecución limpia de `./gradlew chiseledBuild` en los 3 targets. |

