package com.example

import com.example.data.CafeOrder
import com.example.data.CartEntry
import com.example.data.CustomizationMode
import com.example.data.DrinkCustomizationLogic
import com.example.data.FavoriteDrinksStore
import com.example.data.MenuItem
import com.example.data.MenuItemsCache
import com.example.data.MenuRecommendationLogic
import com.example.data.OrderItem
import com.example.data.OrderStatus
import com.example.data.ReorderLogic
import com.example.ui.CartViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuUxFeaturesTest {
  private val latte =
    MenuItem(
      id = "latte",
      name = "سبانيش لاتيه",
      description = "إسبريسو مع حليب مكثف",
      category = "لاتيه",
      price = 180.0,
      available = true,
      sortOrder = 2L,
    )
  private val espresso =
    MenuItem(
      id = "esp",
      name = "إسبريسو دبل",
      description = "قهوة مختصة محمصة داكنة",
      category = "إسبريسو",
      price = 120.0,
      available = true,
      sortOrder = 1L,
    )
  private val croissant =
    MenuItem(
      id = "croissant",
      name = "كرواسون باللوز",
      description = "مخبوز طازج يومياً",
      category = "معجنات",
      price = 140.0,
      available = true,
      sortOrder = 3L,
    )
  private val soldOutMocha =
    MenuItem(
      id = "mocha",
      name = "موكا مثلج",
      description = "شوكولا وإسبريسو",
      category = "مشروبات باردة",
      price = 190.0,
      available = false,
      sortOrder = 4L,
    )

  @Test
  fun cartEntry_separatesSameItemWithDifferentCustomizations() {
    val plain = CartEntry(menuItem = latte, quantity = 1)
    val doubleCustom = CartEntry(menuItem = latte, quantity = 2, customizationSummary = "دبل، سكر خفيف")
    val normalCustom = CartEntry(menuItem = latte, quantity = 1, customizationSummary = "سكر وسط")

    assertEquals("latte", plain.entryKey())
    assertEquals("سبانيش لاتيه", plain.displayName())
    assertEquals("latte|دبل، سكر خفيف", doubleCustom.entryKey())
    assertEquals("سبانيش لاتيه (دبل، سكر خفيف)", doubleCustom.displayName())
    assertEquals(180.0, plain.unitPrice(), 0.001)
    assertEquals(180.0, normalCustom.unitPrice(), 0.001)
    assertEquals(360.0, doubleCustom.unitPrice(), 0.001)
    assertEquals(720.0, doubleCustom.lineTotal(), 0.001)
    assertEquals(1080.0, CartViewModel.calculateSubtotal(listOf(plain, doubleCustom, normalCustom)), 0.001)
  }

  @Test
  fun drinkCustomizationLogic_buildsDrinkAndPastrySummaries() {
    assertEquals(CustomizationMode.DRINK, DrinkCustomizationLogic.modeForCategory("إسبريسو"))
    assertEquals(CustomizationMode.PASTRY, DrinkCustomizationLogic.modeForCategory("معجنات"))

    assertEquals(listOf("عادي", "دبل"), DrinkCustomizationLogic.drinkSizes)
    assertEquals(1.0, DrinkCustomizationLogic.sizePriceMultiplier(""), 0.001)
    assertEquals(1.0, DrinkCustomizationLogic.sizePriceMultiplier("سكر وسط"), 0.001)
    assertEquals(2.0, DrinkCustomizationLogic.sizePriceMultiplier("دبل، سكر وسط"), 0.001)

    val drinkSummary =
      DrinkCustomizationLogic.buildDrinkSummary(
        size = "دبل",
        sugar = "سكر خفيف",
      )
    assertEquals("دبل، سكر خفيف", drinkSummary)
    assertEquals(listOf("بدون سكر", "سكر خفيف", "سكر وسط", "سكر زيادة"), DrinkCustomizationLogic.drinkSugarLevels)

    val pastrySummary = DrinkCustomizationLogic.buildPastrySummary("ساخن")
    assertEquals("ساخن", pastrySummary)
  }

  @Test
  fun menuFilter_searchesAcrossNameDescriptionAndCategory() {
    val all = listOf(espresso, latte, croissant, soldOutMocha)

    val byName = MenuRecommendationLogic.filterMenuItems(all, "الكل", "الكل", "لاتيه")
    assertEquals(listOf("latte"), byName.map { it.id })

    val byDesc = MenuRecommendationLogic.filterMenuItems(all, "الكل", "الكل", "مكثف")
    assertEquals(listOf("latte"), byDesc.map { it.id })

    val byCatAndQuery = MenuRecommendationLogic.filterMenuItems(all, "معجنات", "الكل", "طازج")
    assertEquals(listOf("croissant"), byCatAndQuery.map { it.id })
  }

  @Test
  fun recommendations_prioritizeFavoritesThenFrequentAvailableDrinks() {
    val orders =
      listOf(
        CafeOrder(
          id = "o1",
          status = OrderStatus.COMPLETED.name,
          items =
            listOf(
              OrderItem(menuItemId = "esp", name = "إسبريسو دبل", quantity = 3),
              OrderItem(menuItemId = "mocha", name = "موكا مثلج", quantity = 5), // unavailable
            ),
        ),
        CafeOrder(
          id = "o2",
          status = OrderStatus.CANCELLED.name,
          items = listOf(OrderItem(menuItemId = "croissant", name = "كرواسون باللوز", quantity = 10)),
        ),
      )

    val recs =
      MenuRecommendationLogic.buildRecommendedItems(
        menuItems = listOf(espresso, latte, croissant, soldOutMocha),
        orders = orders,
        favoriteIds = setOf("latte"),
      )

    // Favorite latte first, then completed frequent espresso; cancelled croissant & unavailable mocha excluded
    assertEquals(listOf("latte", "esp"), recs.map { it.item.id })
    assertTrue(recs.first().isFavorite)
    assertEquals(3, recs[1].orderCount)
  }

  @Test
  fun reorderLogic_mapsAvailableItemsWithCustomizationAndFlagsUnavailable() {
    val pastOrder =
      CafeOrder(
        id = "past1",
        status = OrderStatus.COMPLETED.name,
        items =
          listOf(
            OrderItem(
              menuItemId = "latte",
              name = "سبانيش لاتيه (دبل، بدون سكر)",
              unitPrice = 150.0, // older price
              quantity = 2,
            ),
            OrderItem(
              menuItemId = "mocha",
              name = "موكا مثلج",
              unitPrice = 190.0,
              quantity = 1,
            ),
          ),
      )

    val resolution =
      ReorderLogic.resolveReorderEntries(
        order = pastOrder,
        menuItems = listOf(espresso, latte, croissant, soldOutMocha),
      )

    assertEquals(1, resolution.entriesToAdd.size)
    val entry = resolution.entriesToAdd.first()
    assertEquals("latte", entry.menuItem.id)
    assertEquals(180.0, entry.menuItem.price, 0.001) // live menu price used
    assertEquals(360.0, entry.unitPrice(), 0.001) // doubled live price for دبل
    assertEquals(2, entry.quantity)
    assertEquals("دبل، بدون سكر", entry.customizationSummary)
    assertEquals(listOf("موكا مثلج"), resolution.unavailableNames)
  }

  @Test
  fun favoriteDrinksStore_togglesIdsCleanly() {
    val added = FavoriteDrinksStore.toggle(emptySet(), "latte")
    assertEquals(setOf("latte"), added)
    val removed = FavoriteDrinksStore.toggle(added, "latte")
    assertTrue(removed.isEmpty())
  }

  @Test
  fun drinkCustomizationLogic_parsesSummaryForCartEditing() {
    val rawDrink =
      DrinkCustomizationLogic.buildDrinkSummary(
        size = "دبل",
        sugar = "سكر خفيف",
        customNote = "كوب إضافي",
      )
    val parsedDrink = DrinkCustomizationLogic.parseSummary(rawDrink, CustomizationMode.DRINK)
    assertEquals("دبل", parsedDrink.size)
    assertEquals("سكر خفيف", parsedDrink.sugar)
    assertEquals("كوب إضافي", parsedDrink.customNote)

    val parsedEmpty = DrinkCustomizationLogic.parseSummary("", CustomizationMode.DRINK)
    assertEquals(DrinkCustomizationLogic.DEFAULT_SIZE, parsedEmpty.size)
    assertEquals("", DrinkCustomizationLogic.DEFAULT_SUGAR)
    assertEquals("", parsedEmpty.sugar)
    assertEquals("", DrinkCustomizationLogic.buildDrinkSummary(DrinkCustomizationLogic.DEFAULT_SIZE, DrinkCustomizationLogic.DEFAULT_SUGAR))
    assertEquals("دبل", DrinkCustomizationLogic.buildDrinkSummary(DrinkCustomizationLogic.DOUBLE_SIZE, DrinkCustomizationLogic.DEFAULT_SUGAR))
    assertEquals("", parsedEmpty.customNote)

    val rawPastry = DrinkCustomizationLogic.buildPastrySummary("ساخن", customNote = "بدون سمسم")
    val parsedPastry = DrinkCustomizationLogic.parseSummary(rawPastry, CustomizationMode.PASTRY)
    assertEquals("ساخن", parsedPastry.pastryOption)
    assertEquals("بدون سمسم", parsedPastry.customNote)
  }

  @Test
  fun cartViewModel_applyEntryCustomizationUpdatesInPlaceAndMergesDuplicates() {
    val plain = CartEntry(menuItem = latte, quantity = 2, customizationSummary = "")
    val other = CartEntry(menuItem = croissant, quantity = 1, customizationSummary = "")

    // Customize plain latte in place
    val updated =
      CartViewModel.applyEntryCustomization(
        entries = listOf(plain, other),
        entryKey = plain.entryKey(),
        newQuantity = 3,
        newCustomizationSummary = "دبل، سكر خفيف",
      )
    assertEquals(2, updated.size)
    assertEquals("latte|دبل، سكر خفيف", updated[0].entryKey())
    assertEquals(3, updated[0].quantity)
    assertEquals("دبل، سكر خفيف", updated[0].customizationSummary)
    assertEquals("croissant", updated[1].entryKey())

    // Customizing a plain item to match an already-customized item merges quantities cleanly
    val existingCustom =
      CartEntry(menuItem = latte, quantity = 1, customizationSummary = "دبل، سكر خفيف")
    val merged =
      CartViewModel.applyEntryCustomization(
        entries = listOf(existingCustom, plain),
        entryKey = plain.entryKey(),
        newQuantity = 2,
        newCustomizationSummary = "دبل، سكر خفيف",
      )
    assertEquals(1, merged.size)
    assertEquals(3, merged[0].quantity)
    assertEquals("دبل، سكر خفيف", merged[0].customizationSummary)
  }

  @Test
  fun menuItemsCache_roundTripsItemsAndSkipsInvalidEntries() {
    val items = listOf(espresso, latte.copy(featured = true), soldOutMocha)
    val json = MenuItemsCache.serialize(items)
    val decoded = MenuItemsCache.deserialize(json)

    assertEquals(3, decoded.size)
    assertEquals("esp", decoded[0].id)
    assertEquals("إسبريسو دبل", decoded[0].name)
    assertEquals(120.0, decoded[0].price, 0.001)
    assertTrue(decoded[1].featured)
    assertEquals(false, decoded[2].available)

    // Corrupted JSON or null returns empty list safely
    assertTrue(MenuItemsCache.deserialize(null).isEmpty())
    assertTrue(MenuItemsCache.deserialize("{bad_json").isEmpty())
  }
}
