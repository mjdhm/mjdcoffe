package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core fallback brand & wheel tokens
val EspressoDark = Color(0xFF291C0E)      // #291C0E Deep Dark Espresso
val MochaBrown = Color(0xFF6E473B)        // #6E473B Rich Mocha Brown
val CreamSand = Color(0xFFE1D4C2)         // #E1D4C2 Soft Cream Sand
val CardWarmWhite = Color(0xFFF3ECE2)

data class BrandThemePalette(
  val id: String,
  val label: String,
  val primaryHex: String,
  val accentHex: String,
  val backgroundHex: String,
  val swatchesHex: List<String>,
)

val BrandThemePalettes: List<BrandThemePalette> =
  listOf(
    BrandThemePalette(
      id = "coffee_sand",
      label = "القهوة المحمصة والرمال",
      primaryHex = "#291C0E",
      accentHex = "#6E473B",
      backgroundHex = "#E1D4C2",
      swatchesHex = listOf("#291C0E", "#6E473B", "#A78D78", "#BEB5A9", "#E1D4C2"),
    ),
    BrandThemePalette(
      id = "forest_sage",
      label = "أخضر الغابة والمريمية",
      primaryHex = "#0F2A1D",
      accentHex = "#375534",
      backgroundHex = "#E3EED4",
      swatchesHex = listOf("#0F2A1D", "#375534", "#6B9071", "#AEC3B0", "#E3EED4"),
    ),
    BrandThemePalette(
      id = "caramel_velvet",
      label = "الكراميل المخملي والذهبي",
      primaryHex = "#5C2C16",
      accentHex = "#B86B2B",
      backgroundHex = "#F6EBDC",
      swatchesHex = listOf("#5C2C16", "#8C4A22", "#B86B2B", "#D9A875", "#F6EBDC"),
    ),
    BrandThemePalette(
      id = "midnight_gold",
      label = "الكحلي الليلي والذهب",
      primaryHex = "#14213D",
      accentHex = "#C28B2A",
      backgroundHex = "#EDF2F7",
      swatchesHex = listOf("#14213D", "#263B66", "#C28B2A", "#D8C39E", "#EDF2F7"),
    ),
    BrandThemePalette(
      id = "burgundy_cream",
      label = "العنابي الفاخر واللؤلؤي",
      primaryHex = "#4A1424",
      accentHex = "#8E2E45",
      backgroundHex = "#F5E9EC",
      swatchesHex = listOf("#4A1424", "#702036", "#8E2E45", "#C79AA5", "#F5E9EC"),
    ),
    BrandThemePalette(
      id = "terracotta_olive",
      label = "الفخار الدافئ والزيتون",
      primaryHex = "#6A2E1E",
      accentHex = "#B35437",
      backgroundHex = "#F4EAE1",
      swatchesHex = listOf("#6A2E1E", "#8E3F2B", "#B35437", "#C6AE9B", "#F4EAE1"),
    ),
    BrandThemePalette(
      id = "plum_lavender",
      label = "البرقوق الملكي واللافندر",
      primaryHex = "#2F1B41",
      accentHex = "#6E4890",
      backgroundHex = "#EFEAF6",
      swatchesHex = listOf("#2F1B41", "#4D2F6A", "#6E4890", "#B9A7CF", "#EFEAF6"),
    ),
    BrandThemePalette(
      id = "teal_copper",
      label = "الفيروز الداكن والنحاسي",
      primaryHex = "#0D3B46",
      accentHex = "#B96A3B",
      backgroundHex = "#E6F1F2",
      swatchesHex = listOf("#0D3B46", "#1F5D6B", "#B96A3B", "#A8C6CB", "#E6F1F2"),
    ),
  )

val AccentColorSwatches: List<String> =
  listOf(
    "#291C0E", "#6E473B", "#A78D78",
    "#0F2A1D", "#375534", "#6B9071",
    "#5C2C16", "#B86B2B", "#C28B2A",
    "#14213D", "#263B66", "#0D3B46",
    "#4A1424", "#8E2E45", "#6A2E1E",
    "#B35437", "#2F1B41", "#6E4890",
  )

val BackgroundColorSwatches: List<String> =
  listOf(
    "#E1D4C2", "#E3EED4", "#F6EBDC", "#EDF2F7", "#F5E9EC",
    "#F4EAE1", "#EFEAF6", "#E6F1F2", "#BEB5A9", "#AEC3B0",
  )

val WheelSliceColorSwatches: List<String> =
  listOf(
    "#291C0E", "#6E473B", "#A78D78", "#E1D4C2",
    "#0F2A1D", "#375534", "#6B9071", "#E3EED4",
    "#5C2C16", "#B86B2B", "#14213D", "#C28B2A",
    "#4A1424", "#8E2E45", "#0D3B46", "#6E4890",
  )

// Semantic status indicators
val ForestOpen = Color(0xFF2E6B42)
val CrimsonClosed = Color(0xFFA6342A)
val CrimsonContainerLight = Color(0xFFF2D6D2)
val CrimsonOnContainerLight = Color(0xFF5E1914)
val CrimsonDark = Color(0xFFE58C83)
val CrimsonContainerDark = Color(0xFF5D211B)
val CrimsonOnContainerDark = Color(0xFFF7DCD9)
val AmberPending = Color(0xFF9E6222)

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

fun isValidHexColor(hex: String): Boolean = HEX_COLOR_REGEX.matches(hex.trim())

fun normalizeHexColorInput(raw: String): String {
  val stripped = raw.trim().removePrefix("#").filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }.take(6).uppercase()
  return "#$stripped"
}

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
  if (hex.isNullOrBlank()) return fallback
  return try {
    val clean = hex.removePrefix("#")
    val parsed = clean.toLong(16)
    when (clean.length) {
      6 -> Color(parsed or 0xFF000000L)
      8 -> Color(parsed)
      else -> fallback
    }
  } catch (_: Exception) {
    fallback
  }
}
