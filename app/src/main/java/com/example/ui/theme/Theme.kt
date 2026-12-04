package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.CafeConfig
import com.example.data.CafeFontStyle

private fun contrastTextFor(background: Color, darkText: Color, lightText: Color): Color =
  if (background.luminance() > 0.42f) darkText else lightText

private fun resolveEffectiveBackgroundHex(
  primaryHex: String,
  accentHex: String,
  configuredBackgroundHex: String,
): String {
  val greenPaletteHexes = setOf("#0F2A1D", "#375534", "#6B9071", "#AEC3B0", "#E3EED4")
  val isGreenSelection =
    primaryHex.uppercase() in greenPaletteHexes || accentHex.uppercase() in greenPaletteHexes
  return if (isGreenSelection && configuredBackgroundHex.equals("#E1D4C2", ignoreCase = true)) {
    "#E3EED4"
  } else {
    configuredBackgroundHex
  }
}

private fun buildLightBrandColorScheme(
  primary: Color,
  accent: Color,
  backgroundBase: Color,
): ColorScheme {
  val deepInk = lerp(primary, Color.Black, 0.35f)
  val crispLight = lerp(backgroundBase, Color.White, 0.85f)
  val isDarkBg = backgroundBase.luminance() < 0.38f

  val effectiveBg = if (isDarkBg) lerp(backgroundBase, Color.White, 0.78f) else backgroundBase
  val cardSurface = lerp(effectiveBg, Color.White, 0.56f)
  val surfaceContainer = lerp(effectiveBg, Color.White, 0.32f)
  val surfaceVariant = lerp(effectiveBg, accent, 0.18f)
  val primaryContainer = lerp(accent, effectiveBg, 0.68f)
  val secondaryContainer = lerp(primary, effectiveBg, 0.78f)
  val tertiaryContainer = lerp(effectiveBg, Color.White, 0.24f)
  val onSurfaceText = contrastTextFor(effectiveBg, deepInk, crispLight)
  val rawVariantInk = lerp(accent, deepInk, 0.42f)
  val onSurfaceVariantInk =
    if (rawVariantInk.luminance() > 0.30f) lerp(rawVariantInk, deepInk, 0.65f) else rawVariantInk

  return lightColorScheme(
    primary = primary,
    onPrimary = contrastTextFor(primary, deepInk, crispLight),
    primaryContainer = primaryContainer,
    onPrimaryContainer = contrastTextFor(primaryContainer, deepInk, crispLight),
    inversePrimary = lerp(primary, Color.White, 0.65f),
    secondary = accent,
    onSecondary = contrastTextFor(accent, deepInk, crispLight),
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = contrastTextFor(secondaryContainer, deepInk, crispLight),
    tertiary = lerp(accent, effectiveBg, 0.38f),
    onTertiary = contrastTextFor(lerp(accent, effectiveBg, 0.38f), deepInk, crispLight),
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = contrastTextFor(tertiaryContainer, deepInk, crispLight),
    background = effectiveBg,
    onBackground = onSurfaceText,
    surface = cardSurface,
    onSurface = contrastTextFor(cardSurface, deepInk, crispLight),
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariantInk,
    surfaceTint = accent,
    inverseSurface = deepInk,
    inverseOnSurface = crispLight,
    error = CrimsonClosed,
    onError = Color(0xFFFDF8F7),
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonOnContainerLight,
    outline = lerp(accent, effectiveBg, 0.40f),
    outlineVariant = lerp(effectiveBg, primary, 0.16f),
    scrim = deepInk,
    surfaceBright = cardSurface,
    surfaceDim = surfaceVariant,
    surfaceContainerLowest = crispLight,
    surfaceContainerLow = cardSurface,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = effectiveBg,
    surfaceContainerHighest = surfaceVariant,
  )
}

private fun buildDarkBrandColorScheme(
  primary: Color,
  accent: Color,
  backgroundBase: Color,
): ColorScheme {
  val darkBg =
    if (primary.luminance() < 0.25f) lerp(primary, Color.Black, 0.35f)
    else lerp(accent, Color.Black, 0.72f)
  val darkCard = lerp(darkBg, accent, 0.20f)
  val darkElevated = lerp(darkBg, accent, 0.30f)
  val darkVariant = lerp(darkBg, accent, 0.42f)
  val luminousPrimary =
    if (backgroundBase.luminance() > 0.55f) backgroundBase
    else lerp(primary, Color.White, 0.76f)
  val secondaryTint = lerp(accent, luminousPrimary, 0.45f)
  val darkInk = lerp(darkBg, Color.Black, 0.4f)
  val lightText = lerp(luminousPrimary, Color.White, 0.35f)

  return darkColorScheme(
    primary = luminousPrimary,
    onPrimary = contrastTextFor(luminousPrimary, darkInk, lightText),
    primaryContainer = accent,
    onPrimaryContainer = contrastTextFor(accent, darkInk, lightText),
    inversePrimary = primary,
    secondary = secondaryTint,
    onSecondary = contrastTextFor(secondaryTint, darkInk, lightText),
    secondaryContainer = darkVariant,
    onSecondaryContainer = lightText,
    tertiary = lerp(secondaryTint, luminousPrimary, 0.5f),
    onTertiary = darkInk,
    tertiaryContainer = darkElevated,
    onTertiaryContainer = lightText,
    background = darkBg,
    onBackground = lightText,
    surface = darkCard,
    onSurface = lightText,
    surfaceVariant = darkVariant,
    onSurfaceVariant = lerp(lightText, secondaryTint, 0.32f),
    surfaceTint = secondaryTint,
    inverseSurface = luminousPrimary,
    inverseOnSurface = darkBg,
    error = CrimsonDark,
    onError = darkBg,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = CrimsonOnContainerDark,
    outline = lerp(secondaryTint, darkBg, 0.35f),
    outlineVariant = lerp(accent, darkBg, 0.45f),
    scrim = lerp(darkBg, Color.Black, 0.5f),
    surfaceBright = darkElevated,
    surfaceDim = lerp(darkBg, Color.Black, 0.25f),
    surfaceContainerLowest = lerp(darkBg, Color.Black, 0.25f),
    surfaceContainerLow = darkBg,
    surfaceContainer = darkCard,
    surfaceContainerHigh = darkElevated,
    surfaceContainerHighest = darkVariant,
  )
}

internal fun buildCafeColorScheme(
  primaryHex: String,
  accentHex: String,
  backgroundHex: String,
  darkTheme: Boolean,
): ColorScheme {
  val rawPrimaryHex =
    if (primaryHex.equals("#4E2A1E", ignoreCase = true)) "#291C0E" else primaryHex
  val rawAccentHex =
    if (accentHex.equals("#D49B35", ignoreCase = true)) "#6E473B" else accentHex
  val rawBgHex =
    resolveEffectiveBackgroundHex(
      primaryHex = rawPrimaryHex,
      accentHex = rawAccentHex,
      configuredBackgroundHex = backgroundHex,
    )
  val primary = parseHexColorOrDefault(rawPrimaryHex, EspressoDark)
  val accent = parseHexColorOrDefault(rawAccentHex, MochaBrown)
  val backgroundBase = parseHexColorOrDefault(rawBgHex, CreamSand)
  return if (darkTheme) buildDarkBrandColorScheme(primary, accent, backgroundBase)
  else buildLightBrandColorScheme(primary, accent, backgroundBase)
}

@Composable
fun RoastAndOrderTheme(
  cafeConfig: CafeConfig = CafeConfig(),
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme =
    remember(cafeConfig.primaryColorHex, cafeConfig.accentColorHex, cafeConfig.backgroundColorHex, darkTheme) {
      buildCafeColorScheme(
        primaryHex = cafeConfig.primaryColorHex,
        accentHex = cafeConfig.accentColorHex,
        backgroundHex = cafeConfig.backgroundColorHex,
        darkTheme = darkTheme,
      )
    }

  val selectionColors =
    remember(colorScheme.primary) {
      TextSelectionColors(
        handleColor = colorScheme.primary,
        backgroundColor = colorScheme.primary.copy(alpha = 0.28f),
      )
    }

  val fontStyle = CafeFontStyle.fromRaw(cafeConfig.fontStyle)
  val typography = remember(fontStyle) { buildCafeTypography(fontStyle) }

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Rtl,
    LocalTextSelectionColors provides selectionColors,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = RoastAndOrderShapes,
      content = content,
    )
  }
}
