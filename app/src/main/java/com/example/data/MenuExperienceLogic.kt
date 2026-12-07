package com.example.data

import androidx.compose.runtime.Immutable

enum class CustomizationMode {
  DRINK,
  PASTRY,
}

enum class MenuLayoutMode {
  GRID,
  LIST,
}

object MenuLayoutLogic {
  fun columnsForWidthDp(widthDp: Int): Int =
    when {
      widthDp >= 840 -> 4
      widthDp >= 600 -> 3
      else -> 2
    }

  fun <T> chunkForGrid(items: List<T>, columns: Int): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    return items.chunked(columns.coerceAtLeast(1))
  }
}

object DrinkCustomizationLogic {
  const val DEFAULT_SIZE = "عادي"
  const val DOUBLE_SIZE = "دبل"
  val drinkSizes = listOf(DEFAULT_SIZE, DOUBLE_SIZE)
  val drinkSugarLevels = listOf("بدون سكر", "سكر خفيف", "سكر وسط", "سكر زيادة")
  val drinkExtras = listOf("حليب خالي الدسم", "شوت إضافي", "مثلج", "بدون ثلج")
  val pastryOptions = listOf("عادي", "ساخن", "صوص إضافي")

  const val DEFAULT_SUGAR = "سكر وسط"
  const val DEFAULT_PASTRY_OPTION = "عادي"

  fun isDoubleSize(customizationSummary: String): Boolean {
    if (customizationSummary.isBlank()) return false
    return customizationSummary
      .split('،', ',')
      .any { it.trim() == DOUBLE_SIZE }
  }

  fun sizePriceMultiplier(customizationSummary: String): Double =
    if (isDoubleSize(customizationSummary)) 2.0 else 1.0

  fun effectiveUnitPrice(basePrice: Double, customizationSummary: String): Double =
    basePrice * sizePriceMultiplier(customizationSummary)

  fun modeForCategory(
    category: String,
    menuCategories: List<MenuCategory> = emptyList(),
  ): CustomizationMode {
    val normalized = category.trim()
    val configured =
      menuCategories.firstOrNull { it.name.trim().equals(normalized, ignoreCase = true) }
    if (configured != null) {
      return if (configured.customizationMode == CustomizationMode.PASTRY.name) {
        CustomizationMode.PASTRY
      } else {
        CustomizationMode.DRINK
      }
    }
    return if (
      normalized.contains("معجنات") ||
        normalized.contains("حلويات") ||
        normalized.contains("كيك") ||
        normalized.contains("مخبوزات")
    ) {
      CustomizationMode.PASTRY
    } else {
      CustomizationMode.DRINK
    }
  }

  fun buildDrinkSummary(
    size: String,
    sugar: String,
    extras: Set<String>,
    customNote: String = "",
  ): String {
    val parts = buildList {
      val cleanSize = size.trim()
      if (cleanSize.isNotEmpty() && cleanSize != DEFAULT_SIZE) {
        add(cleanSize)
      }
      val cleanSugar = sugar.trim()
      if (cleanSugar.isNotEmpty()) {
        add(cleanSugar)
      }
      drinkExtras.forEach { extra ->
        if (extra in extras) add(extra)
      }
      val cleanNote = customNote.trim().replace(Regex("\\s+"), " ")
      if (cleanNote.isNotEmpty()) {
        add(cleanNote)
      }
    }
    return parts.joinToString("، ").take(90)
  }

  fun buildPastrySummary(
    servingOption: String,
    extras: Set<String> = emptySet(),
    customNote: String = "",
  ): String {
    val parts = buildList {
      val cleanOption = servingOption.trim()
      if (cleanOption.isNotEmpty() && cleanOption != DEFAULT_PASTRY_OPTION) {
        add(cleanOption)
      }
      extras.map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
      val cleanNote = customNote.trim().replace(Regex("\\s+"), " ")
      if (cleanNote.isNotEmpty()) {
        add(cleanNote)
      }
    }
    return parts.joinToString("، ").take(90)
  }

  fun extractCustomizationFromOrderItemName(orderItemName: String): Pair<String, String> {
    val trimmed = orderItemName.trim()
    val openIdx = trimmed.lastIndexOf(" (")
    val closeIdx = trimmed.lastIndexOf(')')
    if (openIdx > 0 && closeIdx == trimmed.lastIndex && closeIdx > openIdx + 2) {
      val baseName = trimmed.substring(0, openIdx).trim()
      val customization = trimmed.substring(openIdx + 2, closeIdx).trim()
      return baseName to customization
    }
    return trimmed to ""
  }

  data class ParsedCustomization(
    val size: String = DEFAULT_SIZE,
    val sugar: String = DEFAULT_SUGAR,
    val extras: Set<String> = emptySet(),
    val pastryOption: String = DEFAULT_PASTRY_OPTION,
    val customNote: String = "",
  )

  fun parseSummary(
    summary: String,
    mode: CustomizationMode,
  ): ParsedCustomization {
    val trimmed = summary.trim()
    if (trimmed.isEmpty()) return ParsedCustomization()
    val tokens =
      trimmed.split('،', ',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (mode == CustomizationMode.PASTRY) {
      var pastryOption = DEFAULT_PASTRY_OPTION
      val noteTokens = mutableListOf<String>()
      tokens.forEach { token ->
        if (token in pastryOptions) {
          pastryOption = token
        } else {
          noteTokens.add(token)
        }
      }
      return ParsedCustomization(
        pastryOption = pastryOption,
        customNote = noteTokens.joinToString("، ").take(50),
      )
    }

    var size = DEFAULT_SIZE
    var sugar = DEFAULT_SUGAR
    val extras = linkedSetOf<String>()
    val noteTokens = mutableListOf<String>()
    tokens.forEach { token ->
      when {
        token in drinkSizes -> size = token
        token in drinkSugarLevels -> sugar = token
        token in drinkExtras -> extras.add(token)
        else -> noteTokens.add(token)
      }
    }
    return ParsedCustomization(
      size = size,
      sugar = sugar,
      extras = extras,
      customNote = noteTokens.joinToString("، ").take(50),
    )
  }
}

@Immutable
data class QuickDrinkRecommendation(
  val item: MenuItem,
  val isFavorite: Boolean,
  val orderCount: Int,
)

object MenuRecommendationLogic {
  fun filterMenuItems(
    items: List<MenuItem>,
    selectedCategory: String,
    allCategoryLabel: String,
    query: String,
    hiddenCategories: Set<String> = emptySet(),
  ): List<MenuItem> {
    val cleanQuery = query.trim()
    val normalizedHidden = hiddenCategories.map { it.trim().lowercase() }.toSet()
    return items.filter { item ->
      val itemCatNorm = item.category.trim().lowercase()
      val notHidden = itemCatNorm !in normalizedHidden
      val categoryMatches =
        selectedCategory == allCategoryLabel ||
          item.category.trim().equals(selectedCategory.trim(), ignoreCase = true)
      val queryMatches =
        cleanQuery.isEmpty() ||
          item.name.contains(cleanQuery, ignoreCase = true) ||
          item.description.contains(cleanQuery, ignoreCase = true) ||
          item.category.contains(cleanQuery, ignoreCase = true)
      notHidden && categoryMatches && queryMatches
    }
  }

  fun buildRecommendedItems(
    menuItems: List<MenuItem>,
    orders: List<CafeOrder>,
    favoriteIds: Set<String>,
    limit: Int = 8,
  ): List<QuickDrinkRecommendation> {
    if (menuItems.isEmpty()) return emptyList()

    val (countsById, countsByName) = countNonCancelledOrderItems(orders)

    return menuItems
      .asSequence()
      .filter { it.available }
      .map { item ->
        val isFav = item.id in favoriteIds
        val count = countsById[item.id] ?: countsByName[item.name.trim()] ?: 0
        QuickDrinkRecommendation(
          item = item,
          isFavorite = isFav,
          orderCount = count,
        )
      }
      .filter { it.isFavorite || it.orderCount > 0 }
      .sortedWith(
        compareByDescending<QuickDrinkRecommendation> { it.isFavorite }
          .thenByDescending { it.orderCount }
          .thenBy { it.item.sortOrder }
      )
      .take(limit)
      .toList()
  }
}

@Immutable
data class ReorderResolution(
  val entriesToAdd: List<CartEntry>,
  val unavailableNames: List<String>,
)

object ReorderLogic {
  fun resolveReorderEntries(
    order: CafeOrder,
    menuItems: List<MenuItem>,
  ): ReorderResolution {
    if (order.items.isEmpty()) {
      return ReorderResolution(emptyList(), emptyList())
    }
    val byId = menuItems.associateBy { it.id }
    val byName = menuItems.associateBy { it.name.trim() }

    val resolvedEntries = mutableListOf<CartEntry>()
    val unavailable = mutableListOf<String>()

    order.items.forEach { orderItem ->
      val (baseName, customization) =
        DrinkCustomizationLogic.extractCustomizationFromOrderItemName(orderItem.name)
      val matchedItem = byId[orderItem.menuItemId] ?: byName[baseName]
      if (matchedItem != null && matchedItem.available) {
        resolvedEntries +=
          CartEntry(
            menuItem = matchedItem,
            quantity = orderItem.quantity.toInt().coerceIn(1, 20),
            customizationSummary = customization,
          )
      } else {
        unavailable += orderItem.name.ifBlank { baseName }
      }
    }

    return ReorderResolution(
      entriesToAdd = resolvedEntries,
      unavailableNames = unavailable,
    )
  }
}

object MenuCategoryLogic {
  fun hiddenCategoryNames(menuCategories: List<MenuCategory>): Set<String> =
    menuCategories
      .asSequence()
      .filter { !it.active && it.name.isNotBlank() }
      .map { it.name.trim() }
      .toSet()

  fun effectiveCategoriesForAdmin(
    menuCategories: List<MenuCategory>,
    items: List<MenuItem>,
  ): List<MenuCategory> {
    val base =
      (if (menuCategories.isNotEmpty()) menuCategories else CafeConfig.defaultMenuCategories())
        .filter { it.name.isNotBlank() }
        .sortedBy { it.sortOrder }
    val seenNames = base.map { it.name.trim().lowercase() }.toMutableSet()
    val extras = mutableListOf<MenuCategory>()
    var nextOrder = (base.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
    items.forEach { item ->
      val catName = item.category.trim()
      val key = catName.lowercase()
      if (catName.isNotEmpty() && key !in seenNames) {
        seenNames += key
        extras +=
          MenuCategory(
            id = "cat_extra_${extras.size + 1}",
            name = catName,
            active = true,
            customizationMode = DrinkCustomizationLogic.modeForCategory(catName).name,
            sortOrder = nextOrder++,
          )
      }
    }
    return base + extras
  }

  fun resolveAdminCategoryOptions(
    menuCategories: List<MenuCategory>,
    items: List<MenuItem>,
  ): List<String> =
    effectiveCategoriesForAdmin(menuCategories, items).map { it.name }

  fun resolveCustomerCategories(
    menuCategories: List<MenuCategory>,
    items: List<MenuItem>,
    allCategoryLabel: String = "الكل",
  ): List<String> {
    val sortedConfigured =
      menuCategories
        .filter { it.name.isNotBlank() }
        .sortedBy { it.sortOrder }

    if (sortedConfigured.isEmpty()) {
      return listOf(allCategoryLabel) + items.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    val itemCatsLower = items.map { it.category.trim().lowercase() }.toSet()
    val hiddenLower = sortedConfigured.filter { !it.active }.map { it.name.trim().lowercase() }.toSet()
    val configuredLower = sortedConfigured.map { it.name.trim().lowercase() }.toSet()

    val visibleConfigured =
      sortedConfigured
        .filter { it.active && (it.name.trim().lowercase() in itemCatsLower) }
        .map { it.name.trim() }

    val extraItemCats =
      items
        .asSequence()
        .map { it.category.trim() }
        .filter { it.isNotEmpty() }
        .filter { lowerKey ->
          val k = lowerKey.lowercase()
          k !in configuredLower && k !in hiddenLower
        }
        .distinct()
        .toList()

    return listOf(allCategoryLabel) + (visibleConfigured + extraItemCats).distinctBy { it.lowercase() }
  }

  fun sortMenuItemsByCategoryOrder(
    items: List<MenuItem>,
    menuCategories: List<MenuCategory>,
  ): List<MenuItem> {
    if (menuCategories.isEmpty()) return items.sortedBy { it.sortOrder }
    val orderMap =
      menuCategories
        .sortedBy { it.sortOrder }
        .mapIndexed { idx, cat -> cat.name.trim().lowercase() to idx }
        .toMap()
    return items.sortedWith(
      compareBy<MenuItem>(
        { orderMap[it.category.trim().lowercase()] ?: Int.MAX_VALUE },
        { it.sortOrder },
        { it.name },
      )
    )
  }
}
