# Instrucciones del Agente / Agent Instructions

## Incremento de Versión (MANDATORIO)
Cada vez que realices cambios en el código o compiles una nueva versión para el usuario, debes **incrementar obligatoriamente** la versión de la aplicación en el archivo `/app/build.gradle.kts` para permitir actualizaciones continuas sin problemas:
1. Incrementa el valor de `versionCode` por 1 (ej. de `3` a `4`).
2. Incrementa el valor de `versionName` correspondiente (ej. de `1.2` a `1.3`).

---

## Font Scale & Aesthetic Safety
- Siempre fuerza la escala de fuente a `1.0f` mediante un `CompositionLocalProvider` que provea un `Density` personalizado para la escala de fuentes de Jetpack Compose, garantizando que el diseño y el texto de la app permanezcan legibles y no se distorsionen si el usuario del dispositivo tiene una escala de fuentes extremadamente grande configurada en Android.

---

## Estándar Visual y Estético Unificado (Material Design 3)
Para todos los desarrollos y modificaciones estéticas posteriores, debes cumplir estrictamente los siguientes principios de diseño:

1. **Tema Centralizado Consistente**:
   - Nunca uses colores hexadecimales rígidos o inventados en pantallas individuales. Todos los colores deben provenir estrictamente de `MaterialTheme.colorScheme` (por ejemplo, `primary`, `secondaryContainer`, `surface`, `onSurfaceVariant`).
   - Mantén un contraste de alta visibilidad para que la información se lea fácilmente en cualquier condición de luz.

2. **Diseño Responsivo, Adaptativo y Dinámico**:
   - **Evita Tamaños Fijos**: Nunca definas anchos o altos en valores estáticos en píxeles absolutos para componentes de diseño estructural. Utiliza `fillMaxWidth()`, combinándolo con `widthIn(max = 600.dp)` y centrado horizontal (`align(Alignment.CenterHorizontally)`) en pantallas anchas o tablets para evitar estiramientos antiestéticos.
   - **Relleno y Márgenes Generosos (Espaciado de Rejilla de 8dp)**: Asegura que todas las tarjetas, listas y bordes de la pantalla tengan un espaciado uniforme y respiren con márgenes consistentes de `8.dp`, `12.dp` o `16.dp`.
   - **Dimensionamiento Elástico**: Emplea modificadores de peso (`weight`) en filas y columnas dinámicas para distribuir el espacio disponible de manera proporcional sin importar el tamaño o resolución de pantalla del dispositivo.

3. **Elementos de Interacción Seguros (Accesibilidad)**:
   - **Áreas de Toque Mínimas**: Todos los botones, iconos de menú y elementos táctiles interactivos de la aplicación deben tener un tamaño físico de toque mínimo de **48.dp x 48.dp** (`minimumInteractiveComponentSize` de Material 3).
   - **Retroalimentación Visual**: Incorpora efectos visuales instantáneos (efectos de onda o *ripple effect*, transiciones suaves de color y cambios de elevación sutiles en tarjetas) al ser presionados o tocados.

4. **Visualización Ordenada y Contenedores con Estilo**:
   - Agrupa la información relacionada en tarjetas (`Card` o `OutlinedCard`) utilizando esquinas redondeadas elegantes (`shape = RoundedCornerShape(12.dp)` o superiores) y bordes sutiles para dar profundidad visual limpia y estructurada sin saturar visualmente al usuario.

