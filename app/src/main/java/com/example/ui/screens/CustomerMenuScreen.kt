package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.CafeOrder
import com.example.data.CartEntry
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategoryLogic
import com.example.data.MenuItem
import com.example.data.MenuLayoutLogic
import com.example.data.MenuLayoutMode
import com.example.data.MenuRecommendationLogic
import com.example.data.PromoBannerAd
import com.example.data.PromoLinkType
import com.example.data.QuickDrinkRecommendation
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.CafeClosedStatusBanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import com.example.ui.components.CafeImage
import com.example.ui.components.CafeStatusPill
import com.example.ui.components.CafeWorkingHoursPill
import com.example.ui.components.DrinkCustomizationSheet
import com.example.ui.components.RealTimeOrderTrackingSection

private const val ALL_CATEGORY_LABEL = "الكل"

@Composable
fun CustomerMenuScreen(
  cafeConfig: CafeConfig,
  userProfile: UserProfile?,
  loyaltyCoupon: LoyaltyCoupon?,
  menuState: UiState<List<MenuItem>>,
  cart: List<CartEntry>,
  cartSubtotal: Double,
  activeOrderState: UiState<CafeOrder?> = UiState.Success(null),
  customerOrders: List<CafeOrder> = emptyList(),
  favoriteIds: Set<String> = emptySet(),
  popularItemIds: Set<String> = emptySet(),
  layoutMode: MenuLayoutMode = MenuLayoutMode.GRID,
  onPromoAdClick: (PromoBannerAd) -> Unit = {},
  onLayoutModeChange: (MenuLayoutMode) -> Unit = {},
  onToggleFavorite: (String) -> Unit = {},
  onAddToCart: (MenuItem, Int, String) -> Unit,
  onUpdateCartQuantity: ((menuItemId: String, delta: Int) -> Unit)? = null,
  onOpenCart: () -> Unit,
  onTrackOrder: (String) -> Unit = {},
  onCancelOrder: (String) -> Unit = {},
  cancellingOrderIds: Set<String> = emptySet(),
) {
  var selectedCategory by remember { mutableStateOf(ALL_CATEGORY_LABEL) }
  var searchQuery by remember { mutableStateOf("") }
  var activeLayoutMode by remember(layoutMode) { mutableStateOf(layoutMode) }
  var selectedProductForDetails by remember { mutableStateOf<MenuItem?>(null) }

  val totalCartCount = remember(cart) { cart.sumOf { it.quantity } }
  val cartQuantitiesByItemId =
    remember(cart) {
      cart.groupBy { it.menuItem.id }.mapValues { (_, entries) -> entries.sumOf { it.quantity } }
    }
  val hasActiveRewards =
    remember(userProfile, loyaltyCoupon) {
      CafeFormatters.effectiveDiscountPercent(userProfile) > 0L ||
        CafeFormatters.effectiveReferralDiscountPercent(userProfile) > 0L ||
        (loyaltyCoupon?.freeDrinksAvailable ?: 0L) > 0L ||
        (userProfile?.freeDrinkCredits ?: 0L) > 0L
    }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val gridColumns = remember(maxWidth) {
      MenuLayoutLogic.columnsForWidthDp(maxWidth.value.toInt())
    }
    when (menuState) {
      is UiState.Loading -> {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(
            text = menuState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      }
      is UiState.Success -> {
        val items = menuState.data
        val hiddenCategories =
          remember(cafeConfig.menuCategories) {
            MenuCategoryLogic.hiddenCategoryNames(cafeConfig.menuCategories)
          }
        val hiddenLower = remember(hiddenCategories) { hiddenCategories.map { it.lowercase() }.toSet() }
        val visibleItems =
          remember(items, cafeConfig.menuCategories, hiddenLower) {
            MenuCategoryLogic.sortMenuItemsByCategoryOrder(
              items = items.filter { it.category.trim().lowercase() !in hiddenLower },
              menuCategories = cafeConfig.menuCategories,
            )
          }
        val categories =
          remember(items, cafeConfig.menuCategories) {
            MenuCategoryLogic.resolveCustomerCategories(
              menuCategories = cafeConfig.menuCategories,
              items = items,
              allCategoryLabel = ALL_CATEGORY_LABEL,
            )
          }
        val categoryImageMap =
          remember(cafeConfig.menuCategories) {
            cafeConfig.menuCategories.associate { it.name.trim().lowercase() to it.imageUrl }
          }
        val effectiveSelectedCategory =
          if (categories.any { it.equals(selectedCategory, ignoreCase = true) }) selectedCategory
          else ALL_CATEGORY_LABEL
        val recommended =
          remember(visibleItems, customerOrders, favoriteIds) {
            MenuRecommendationLogic.buildRecommendedItems(
              menuItems = visibleItems,
              orders = customerOrders,
              favoriteIds = favoriteIds,
            )
          }
        val filtered =
          remember(visibleItems, effectiveSelectedCategory, searchQuery, hiddenCategories) {
            MenuRecommendationLogic.filterMenuItems(
              items = visibleItems,
              selectedCategory = effectiveSelectedCategory,
              allCategoryLabel = ALL_CATEGORY_LABEL,
              query = searchQuery,
              hiddenCategories = hiddenCategories,
            )
          }
        val itemRows =
          remember(filtered, gridColumns) {
            MenuLayoutLogic.chunkForGrid(filtered, gridColumns)
          }
        val activePromoAds =
          remember(cafeConfig.promoAds) {
            cafeConfig.promoAds.filter {
              it.active &&
                (it.title.isNotBlank() ||
                  it.discountBadge.isNotBlank() ||
                  it.subtitle.isNotBlank() ||
                  it.imageUrl.isNotBlank())
            }
          }
        val hasLiveOrderTrackerContent =
          remember(activeOrderState) {
            (activeOrderState as? UiState.Success)?.data != null ||
              !(activeOrderState as? UiState.Error)?.message.isNullOrBlank()
          }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = if (totalCartCount > 0) 104.dp else 24.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item(key = "menu_hero_banner", contentType = "hero_banner") {
            val heroGradient =
              remember {
                Brush.verticalGradient(
                  listOf(
                    Color.Black.copy(alpha = 0.18f),
                    Color.Black.copy(alpha = 0.78f),
                  )
                )
              }
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 176.dp)
                  .clip(RoundedCornerShape(24.dp))
            ) {
              CafeImage(
                imageKey = cafeConfig.bannerImageKey,
                contentDescription = "صورة ${cafeConfig.cafeName}",
                targetSizePx = 768,
                modifier = Modifier.matchParentSize(),
              )
              Box(
                modifier =
                  Modifier.matchParentSize()
                    .background(heroGradient)
              )
              Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
              ) {
                if (cafeConfig.statusNoticeVisible) {
                  CafeStatusPill(
                    isOpen = cafeConfig.open,
                    modifier = Modifier.testTag("menu_cafe_status_pill"),
                  )
                  Spacer(Modifier.height(8.dp))
                }
                Text(
                  text = cafeConfig.cafeName,
                  style = MaterialTheme.typography.headlineMedium,
                  color = Color.White,
                )
                if (!cafeConfig.open && cafeConfig.statusNoticeVisible) {
                  Text(
                    text = cafeConfig.closedStatusMessage.ifBlank {
                      "تصفح القائمة فقط — يُستأنف استقبال الطلبات عند الافتتاح."
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.94f),
                  )
                } else if (cafeConfig.open) {
                  if (cafeConfig.statusNoticeVisible &&
                    cafeConfig.workingHoursVisible &&
                    cafeConfig.workingHoursText.isNotBlank()
                  ) {
                    Spacer(Modifier.height(6.dp))
                    CafeWorkingHoursPill(
                      workingHoursText = cafeConfig.workingHoursText,
                      modifier = Modifier.testTag("menu_working_hours_pill"),
                    )
                  }
                  if (hasActiveRewards) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                      text = "لديك مكافأة أو حسم فعّال جاهز للتطبيق على طلبك التالي!",
                      style = MaterialTheme.typography.labelLarge,
                      color = Color.White.copy(alpha = 0.95f),
                    )
                  }
                }
              }
            }
          }

          if (!cafeConfig.open && cafeConfig.statusNoticeVisible) {
            item(key = "closed_status_banner", contentType = "closed_notice") {
              CafeClosedStatusBanner(
                closedMessage = cafeConfig.closedStatusMessage,
                workingHoursText = cafeConfig.workingHoursText,
                showWorkingHours = cafeConfig.workingHoursVisible,
                modifier = Modifier.testTag("customer_closed_notice_card"),
              )
            }
          }

          if (activePromoAds.isNotEmpty() && searchQuery.isBlank()) {
            item(key = "wide_promo_ads_banner", contentType = "promo_ads") {
              WidePromoAdsSection(
                ads = activePromoAds,
                onPromoAdClick = onPromoAdClick,
              )
            }
          }

          if (hasLiveOrderTrackerContent) {
            item(key = "live_order_tracker", contentType = "order_tracker") {
              RealTimeOrderTrackingSection(
                activeOrderState = activeOrderState,
                currencyLabel = cafeConfig.currencyLabel,
                onTrackDetails = onTrackOrder,
                onCancelOrder = onCancelOrder,
                cancellingOrderIds = cancellingOrderIds,
              )
            }
          }

          if (recommended.isNotEmpty() && searchQuery.isBlank()) {
            item(key = "recommended_drinks_strip", contentType = "recommended_strip") {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Favorite,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = "مشروباتك المعتادة والمفضّلة",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                  }
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "إضافة سريعة",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.testTag("favorites_recommendations_row"),
                ) {
                  items(
                    items = recommended,
                    key = { it.item.id },
                    contentType = { "recommended_card" },
                  ) { rec ->
                    QuickRecommendationItem(
                      recommendation = rec,
                      currencyLabel = cafeConfig.currencyLabel,
                      cafeOpen = cafeConfig.open,
                      onOpenProduct = { selectedProductForDetails = rec.item },
                      onAddToCart = onAddToCart,
                      onToggleFavorite = onToggleFavorite,
                    )
                  }
                }
              }
            }
          }

          item(key = "menu_search_bar", contentType = "search_bar") {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("ابحث عن مشروب، قهوة، أو معجنات...") },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Search,
                  contentDescription = "بحث في القائمة",
                )
              },
              trailingIcon = {
                if (searchQuery.isNotBlank()) {
                  IconButton(
                    onClick = { searchQuery = "" },
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .testTag("clear_menu_search_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Clear,
                      contentDescription = "مسح البحث",
                    )
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = MaterialTheme.colorScheme.surface,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
              modifier = Modifier.fillMaxWidth().testTag("menu_search_input"),
            )
          }

          item(key = "category_cards_row", contentType = "category_row") {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              contentPadding = PaddingValues(horizontal = 2.dp),
              modifier = Modifier.testTag("category_cards_row"),
            ) {
              items(
                items = categories,
                key = { it },
                contentType = { "category_chip" },
              ) { category ->
                val isSelected = effectiveSelectedCategory.equals(category, ignoreCase = true)
                val catImage =
                  if (category == ALL_CATEGORY_LABEL) {
                    cafeConfig.signatureImageKey.ifBlank { "preset:signature" }
                  } else {
                    categoryImageMap[category.trim().lowercase()] ?: "preset:signature"
                  }
                CategoryCardItem(
                  categoryName = category,
                  imageUrl = catImage,
                  isSelected = isSelected,
                  onSelectCategory = { selectedCategory = it },
                )
              }
            }
          }

          if (filtered.isEmpty()) {
            item(key = "empty_menu_state_card", contentType = "empty_state") {
              Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("empty_menu_state_card"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Icon(
                    imageVector =
                      if (items.isNotEmpty()) Icons.Filled.Search else Icons.Filled.LocalCafe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(42.dp),
                  )
                  Spacer(Modifier.height(10.dp))
                  if (items.isNotEmpty()) {
                    Text(
                      text = "لا توجد أصناف مطابقة لبحثك",
                      style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                      text = "جرّب كلمة بحث أخرى أو اختر تصنيف «الكل».",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                      onClick = {
                        searchQuery = ""
                        selectedCategory = ALL_CATEGORY_LABEL
                      },
                      modifier = Modifier.minimumInteractiveComponentSize().testTag("reset_menu_filter_button"),
                    ) {
                      Text("إعادة ضبط البحث والفلاتر")
                    }
                  } else {
                    Text(
                      text = "جاري تجهيز أصناف القائمة",
                      style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                      text = "يمكن للإدارة إضافة المشروبات والمعجنات من لوحة التحكم.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          } else {
            item(key = "menu_layout_toggle_header", contentType = "layout_toggle") {
              MenuLayoutToggleHeader(
                itemCount = filtered.size,
                layoutMode = activeLayoutMode,
                onSelectLayout = { mode ->
                  activeLayoutMode = mode
                  onLayoutModeChange(mode)
                },
              )
            }

            if (activeLayoutMode == MenuLayoutMode.GRID) {
              items(
                items = itemRows,
                key = { row -> "grid_row_${row.joinToString("_") { it.id }}" },
                contentType = { "menu_grid_row" },
              ) { rowItems ->
                Row(
                  modifier = Modifier.fillMaxWidth().testTag("menu_grid_row_${rowItems.first().id}"),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  rowItems.forEach { menuItem ->
                    val qtyInCart = cartQuantitiesByItemId[menuItem.id] ?: 0
                    val isPopular = menuItem.id in popularItemIds
                    MenuGridItemWrapper(
                      item = menuItem,
                      currencyLabel = cafeConfig.currencyLabel,
                      cafeOpen = cafeConfig.open,
                      quantityInCart = qtyInCart,
                      isFavorite = menuItem.id in favoriteIds,
                      isPopular = isPopular,
                      onOpenProduct = { selectedProductForDetails = menuItem },
                      onToggleFavorite = onToggleFavorite,
                      onAddToCart = onAddToCart,
                      onUpdateCartQuantity = onUpdateCartQuantity,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  repeat(gridColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            } else {
              items(
                items = filtered,
                key = { it.id },
                contentType = { "menu_list_item" },
              ) { menuItem ->
                val qtyInCart = cartQuantitiesByItemId[menuItem.id] ?: 0
                val isPopular = menuItem.id in popularItemIds
                MenuListItemWrapper(
                  item = menuItem,
                  currencyLabel = cafeConfig.currencyLabel,
                  cafeOpen = cafeConfig.open,
                  quantityInCart = qtyInCart,
                  isFavorite = menuItem.id in favoriteIds,
                  isPopular = isPopular,
                  onOpenProduct = { selectedProductForDetails = menuItem },
                  onToggleFavorite = onToggleFavorite,
                  onAddToCart = onAddToCart,
                  onUpdateCartQuantity = onUpdateCartQuantity,
                )
              }
            }
          }
        }
      }
    }

    CartBottomBar(
      totalItemCount = totalCartCount,
      subtotal = cartSubtotal,
      currencyLabel = cafeConfig.currencyLabel,
      onClick = onOpenCart,
      modifier = Modifier.align(Alignment.BottomCenter),
    )

    val activeProduct = selectedProductForDetails
    if (activeProduct != null) {
      DrinkCustomizationSheet(
        item = activeProduct,
        menuCategories = cafeConfig.menuCategories,
        currencyLabel = cafeConfig.currencyLabel,
        cafeOpen = cafeConfig.open,
        statusNoticeVisible = cafeConfig.statusNoticeVisible,
        confirmActionLabel = "إضافة للسلة",
        onConfirmAdd = { qty, summary ->
          onAddToCart(activeProduct, qty, summary)
        },
        onDismiss = { selectedProductForDetails = null },
      )
    }
  }
}

@Composable
private fun CategoryCardItem(
  categoryName: String,
  imageUrl: String,
  isSelected: Boolean,
  onSelectCategory: (String) -> Unit,
) {
  val clickAction = remember(categoryName, onSelectCategory) { { onSelectCategory(categoryName) } }
  CategoryRectangleCard(
    categoryName = categoryName,
    imageUrl = imageUrl,
    isSelected = isSelected,
    onClick = clickAction,
  )
}

@Composable
fun CategoryRectangleCard(
  categoryName: String,
  imageUrl: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(16.dp)
  val overlayBrush =
    remember(isSelected) {
      Brush.verticalGradient(
        colors = listOf(
          Color.Black.copy(alpha = if (isSelected) 0.30f else 0.40f),
          Color.Black.copy(alpha = if (isSelected) 0.88f else 0.80f),
        )
      )
    }
  Card(
    shape = shape,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp),
    modifier =
      modifier
        .width(116.dp)
        .height(74.dp)
        .clip(shape)
        .clickable(onClick = onClick)
        .then(
          if (isSelected) {
            Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, shape)
          } else {
            Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape)
          }
        )
        .testTag("category_card_$categoryName"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      CafeImage(
        imageKey = imageUrl,
        contentDescription = categoryName,
        targetSizePx = 240,
        modifier = Modifier.fillMaxSize(),
      )
      // Dark gradient overlay for clear Arabic text contrast
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(overlayBrush)
      )
      Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        if (isSelected) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.TopEnd).size(8.dp),
          ) {}
        }
        Text(
          text = categoryName,
          style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
            shadow = Shadow(
              color = Color.Black.copy(alpha = 0.85f),
              offset = Offset(0f, 1.5f),
              blurRadius = 0f,
            )
          ),
          color = Color.White,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.align(Alignment.Center),
        )
      }
    }
  }
}

@Composable
private fun WidePromoAdsSection(
  ads: List<PromoBannerAd>,
  onPromoAdClick: (PromoBannerAd) -> Unit = {},
) {
  val pagerState = rememberPagerState(pageCount = { ads.size })

  LaunchedEffect(ads.size) {
    if (ads.isNotEmpty() && pagerState.currentPage >= ads.size) {
      pagerState.scrollToPage(ads.lastIndex)
    }
    if (ads.size > 1) {
      while (currentCoroutineContext().isActive) {
        if (pagerState.isScrollInProgress) {
          snapshotFlow { pagerState.isScrollInProgress }.first { !it }
        }
        delay(3500L)
        if (ads.size > 1 && !pagerState.isScrollInProgress) {
          val nextPage = (pagerState.currentPage + 1) % ads.size
          try {
            pagerState.animateScrollToPage(
              page = nextPage,
              animationSpec = tween(durationMillis = 520),
            )
          } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
          }
        }
      }
    }
  }

  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
  val promoBrush =
    remember(primaryContainer, secondaryContainer) {
      Brush.horizontalGradient(listOf(primaryContainer, secondaryContainer))
    }
  val cardShape = remember { RoundedCornerShape(22.dp) }
  val imageShape = remember { RoundedCornerShape(16.dp) }
  val pillShape = remember { RoundedCornerShape(999.dp) }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("wide_promo_ads_section"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    HorizontalPager(
      state = pagerState,
      pageSpacing = 12.dp,
      beyondViewportPageCount = 0,
      modifier = Modifier.fillMaxWidth(),
    ) { page ->
      val ad = ads.getOrNull(page) ?: return@HorizontalPager
      val linkType = PromoLinkType.fromRaw(ad.linkType)
      val isClickable = linkType != PromoLinkType.NONE && ad.linkTarget.isNotBlank()
      val ctaLabel =
        when (linkType) {
          PromoLinkType.MENU_ITEM -> "اطلب المنتج"
          PromoLinkType.APP_PAGE -> "انتقل للعرض"
          PromoLinkType.EXTERNAL_URL -> "افتح الرابط"
          PromoLinkType.NONE -> ""
        }
      val hasTextContent =
        ad.discountBadge.isNotBlank() ||
          ad.title.isNotBlank() ||
          ad.subtitle.isNotBlank() ||
          (isClickable && ctaLabel.isNotBlank())
      Card(
        shape = cardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 148.dp)
            .clip(cardShape)
            .then(
              if (isClickable) Modifier.clickable { onPromoAdClick(ad) }
              else Modifier
            )
            .testTag("wide_promo_ad_card_${ad.id.ifBlank { page.toString() }}"),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(promoBrush)
              .padding(if (hasTextContent) 12.dp else 0.dp),
        ) {
          if (!hasTextContent) {
            CafeImage(
              imageKey = ad.imageUrl.ifBlank { "preset:signature" },
              contentDescription = "إعلان عرض خاص",
              targetSizePx = 720,
              modifier = Modifier.fillMaxWidth().height(152.dp).clip(cardShape),
            )
          } else {
            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 124.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              CafeImage(
                imageKey = ad.imageUrl.ifBlank { "preset:signature" },
                contentDescription = ad.title.ifBlank { "إعلان عرض خاص" },
                targetSizePx = 360,
                modifier =
                  Modifier.size(width = 104.dp, height = 116.dp)
                    .clip(imageShape),
              )

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (ad.discountBadge.isNotBlank()) {
                  Surface(
                    shape = pillShape,
                    color = MaterialTheme.colorScheme.primary,
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.LocalOffer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                      )
                      Text(
                        text = ad.discountBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }

                if (ad.title.isNotBlank()) {
                  Text(
                    text = ad.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (ad.subtitle.isNotBlank()) {
                  Text(
                    text = ad.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (isClickable && ctaLabel.isNotBlank()) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = ctaLabel,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    if (ads.size > 1) {
      val currentPage = pagerState.currentPage
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(ads.size) { index ->
          val active = currentPage == index
          val dotWidth by
            animateDpAsState(
              targetValue = if (active) 18.dp else 7.dp,
              animationSpec = tween(durationMillis = 220),
              label = "promo_dot_width",
            )
          Box(
            modifier =
              Modifier.padding(horizontal = 3.dp)
                .size(width = dotWidth, height = 7.dp)
                .clip(CircleShape)
                .background(
                  if (active) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant
                )
          )
        }
      }
    }
  }
}

@Composable
private fun QuickRecommendationItem(
  recommendation: QuickDrinkRecommendation,
  currencyLabel: String,
  cafeOpen: Boolean,
  onOpenProduct: () -> Unit,
  onAddToCart: (MenuItem, Int, String) -> Unit,
  onToggleFavorite: (String) -> Unit,
) {
  val quickAddClick = remember(recommendation.item, onAddToCart) { { onAddToCart(recommendation.item, 1, "") } }
  val favClick = remember(recommendation.item.id, onToggleFavorite) { { onToggleFavorite(recommendation.item.id) } }
  QuickRecommendationCard(
    recommendation = recommendation,
    currencyLabel = currencyLabel,
    cafeOpen = cafeOpen,
    onOpenProduct = onOpenProduct,
    onQuickAdd = quickAddClick,
    onToggleFavorite = favClick,
  )
}

@Composable
private fun QuickRecommendationCard(
  recommendation: QuickDrinkRecommendation,
  currencyLabel: String,
  cafeOpen: Boolean,
  onOpenProduct: () -> Unit,
  onQuickAdd: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val item = recommendation.item
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier =
      Modifier.width(172.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onOpenProduct)
        .testTag("quick_rec_card_${item.id}"),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
        CafeImage(
          imageKey = item.imageUrl,
          contentDescription = item.name,
          targetSizePx = 300,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
        )
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 6.dp, end = 48.dp),
        ) {
          Text(
            text =
              when {
                recommendation.isFavorite && recommendation.orderCount > 0 ->
                  "مفضل • ×${recommendation.orderCount}"
                recommendation.isFavorite -> "مفضّلك"
                else -> "طلبته ×${recommendation.orderCount}"
              },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        IconButton(
          onClick = onToggleFavorite,
          modifier =
            Modifier.align(Alignment.TopEnd)
              .minimumInteractiveComponentSize()
              .testTag("quick_favorite_toggle_${item.id}"),
        ) {
          Icon(
            imageVector =
              if (recommendation.isFavorite) Icons.Filled.Favorite
              else Icons.Outlined.FavoriteBorder,
            contentDescription =
              if (recommendation.isFavorite) "إزالة ${item.name} من المفضلة"
              else "إضافة ${item.name} إلى المفضلة",
            tint =
              if (recommendation.isFavorite) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.surface,
          )
        }
      }

      Text(
        text = item.name,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      MenuPriceText(
        price = item.price,
        currencyLabel = currencyLabel,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      )

      FilledTonalButton(
        onClick = onQuickAdd,
        enabled = cafeOpen && item.available,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("quick_favorite_add_${item.id}"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
          text = "أضف سريعاً",
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuLayoutToggleHeader(
  itemCount: Int,
  layoutMode: MenuLayoutMode,
  onSelectLayout: (MenuLayoutMode) -> Unit,
) {
  FlowRow(
    modifier = Modifier.fillMaxWidth().testTag("menu_layout_toggle_bar"),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "الأصناف ($itemCount)",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.align(Alignment.CenterVertically),
    )

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      modifier = Modifier.align(Alignment.CenterVertically),
    ) {
      Row(
        modifier = Modifier.padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val gridSelected = layoutMode == MenuLayoutMode.GRID
        Surface(
          onClick = { onSelectLayout(MenuLayoutMode.GRID) },
          shape = RoundedCornerShape(10.dp),
          color =
            if (gridSelected) MaterialTheme.colorScheme.primary
            else Color.Transparent,
          contentColor =
            if (gridSelected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .semantics { selected = gridSelected }
              .testTag("menu_layout_grid_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.GridView,
              contentDescription = "عرض كمربعات متجاورة",
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "مربعات",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        val listSelected = layoutMode == MenuLayoutMode.LIST
        Surface(
          onClick = { onSelectLayout(MenuLayoutMode.LIST) },
          shape = RoundedCornerShape(10.dp),
          color =
            if (listSelected) MaterialTheme.colorScheme.primary
            else Color.Transparent,
          contentColor =
            if (listSelected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .semantics { selected = listSelected }
              .testTag("menu_layout_list_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ViewList,
              contentDescription = "عرض تحت بعض",
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "قائمة",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MenuGridItemWrapper(
  item: MenuItem,
  currencyLabel: String,
  cafeOpen: Boolean,
  quantityInCart: Int,
  isFavorite: Boolean,
  isPopular: Boolean,
  onOpenProduct: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToCart: (MenuItem, Int, String) -> Unit,
  onUpdateCartQuantity: ((String, Int) -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val favClick = remember(item.id, onToggleFavorite) { { onToggleFavorite(item.id) } }
  val addClick = remember(item, onAddToCart) { { onAddToCart(item, 1, "") } }
  val updateQty: ((Int) -> Unit)? =
    remember(item.id, onUpdateCartQuantity) {
      onUpdateCartQuantity?.let { cb -> { delta -> cb(item.id, delta) } }
    }
  MenuGridItemCard(
    item = item,
    currencyLabel = currencyLabel,
    cafeOpen = cafeOpen,
    quantityInCart = quantityInCart,
    isFavorite = isFavorite,
    isPopular = isPopular,
    onOpenProduct = onOpenProduct,
    onToggleFavorite = favClick,
    onAddToOrder = addClick,
    onUpdateQuantity = updateQty,
    modifier = modifier,
  )
}

@Composable
private fun MenuListItemWrapper(
  item: MenuItem,
  currencyLabel: String,
  cafeOpen: Boolean,
  quantityInCart: Int,
  isFavorite: Boolean,
  isPopular: Boolean,
  onOpenProduct: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToCart: (MenuItem, Int, String) -> Unit,
  onUpdateCartQuantity: ((String, Int) -> Unit)?,
) {
  val favClick = remember(item.id, onToggleFavorite) { { onToggleFavorite(item.id) } }
  val addClick: (Int) -> Unit = remember(item, onAddToCart) { { qty -> onAddToCart(item, qty, "") } }
  val updateQty: ((Int) -> Unit)? =
    remember(item.id, onUpdateCartQuantity) {
      onUpdateCartQuantity?.let { cb -> { delta -> cb(item.id, delta) } }
    }
  MenuItemCard(
    item = item,
    currencyLabel = currencyLabel,
    cafeOpen = cafeOpen,
    quantityInCart = quantityInCart,
    isFavorite = isFavorite,
    isPopular = isPopular,
    onOpenProduct = onOpenProduct,
    onToggleFavorite = favClick,
    onAddToOrder = addClick,
    onUpdateCartQuantity = updateQty,
  )
}

@Composable
private fun MenuGridItemCard(
  item: MenuItem,
  currencyLabel: String,
  cafeOpen: Boolean,
  quantityInCart: Int,
  isFavorite: Boolean,
  isPopular: Boolean = false,
  onOpenProduct: () -> Unit = {},
  onToggleFavorite: () -> Unit,
  onAddToOrder: () -> Unit,
  onUpdateQuantity: ((delta: Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier =
      modifier
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onOpenProduct)
        .testTag("menu_item_grid_card_${item.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
      ) {
        CafeImage(
          imageKey = item.imageUrl,
          contentDescription = item.name,
          targetSizePx = 360,
          modifier = Modifier.fillMaxSize(),
        )

        if (isPopular || item.featured) {
          Surface(
            color =
              if (isPopular) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
              else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = if (isPopular) "الأكثر طلباً لديك" else "مميز",
                tint = if (isPopular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = if (isPopular) "الأكثر طلباً لديك 🌟" else "مميز",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color =
                  if (isPopular) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
              )
            }
          }
        }

        IconButton(
          onClick = onToggleFavorite,
          modifier =
            Modifier.align(Alignment.TopEnd)
              .minimumInteractiveComponentSize()
              .testTag("favorite_toggle_${item.id}"),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            shape = CircleShape,
          ) {
            Icon(
              imageVector =
                if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription =
                if (isFavorite) "إزالة ${item.name} من المفضلة"
                else "إضافة ${item.name} إلى المفضلة",
              tint =
                if (isFavorite) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(6.dp).size(18.dp),
            )
          }
        }

        if (quantityInCart > 0) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
          ) {
            Text(
              text = "في السلة: $quantityInCart",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          minLines = 2,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        MenuPriceText(
          price = item.price,
          currencyLabel = currencyLabel,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          modifier = Modifier.testTag("menu_item_price_${item.id}"),
        )

        if (!item.available) {
          Text(
            text = "غير متوفر حالياً",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          if (quantityInCart > 0 && onUpdateQuantity != null) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                IconButton(
                  onClick = { onUpdateQuantity(-1) },
                  enabled = cafeOpen,
                  modifier = Modifier.size(36.dp).testTag("grid_qty_minus_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "تقليل كمية ${item.name}",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                  )
                }
                Text(
                  text = "$quantityInCart",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                IconButton(
                  onClick = { onUpdateQuantity(1) },
                  enabled = cafeOpen,
                  modifier = Modifier.size(36.dp).testTag("grid_qty_plus_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "زيادة كمية ${item.name}",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          } else {
            Button(
              onClick = onAddToOrder,
              enabled = cafeOpen,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("add_to_order_${item.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = "أضف للسلة",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuItemCard(
  item: MenuItem,
  currencyLabel: String,
  cafeOpen: Boolean,
  quantityInCart: Int,
  isFavorite: Boolean = false,
  isPopular: Boolean = false,
  onOpenProduct: () -> Unit = {},
  onToggleFavorite: () -> Unit = {},
  onAddToOrder: (Int) -> Unit,
  onUpdateCartQuantity: ((delta: Int) -> Unit)? = null,
) {
  var selectedQty by remember(item.id) { mutableIntStateOf(1) }

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onOpenProduct)
        .testTag("menu_item_card_${item.id}"),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.Top) {
        CafeImage(
          imageKey = item.imageUrl,
          contentDescription = item.name,
          targetSizePx = 300,
          modifier = Modifier.size(88.dp).clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              if (isPopular || item.featured) {
                Icon(
                  imageVector = Icons.Filled.Star,
                  contentDescription = if (isPopular) "الأكثر طلباً لديك" else "مميز",
                  tint = if (isPopular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
              }
              Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = onToggleFavorite,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .testTag("favorite_toggle_${item.id}"),
            ) {
              Icon(
                imageVector =
                  if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription =
                  if (isFavorite) "إزالة ${item.name} من المفضلة"
                  else "إضافة ${item.name} إلى المفضلة",
                tint =
                  if (isFavorite) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          MenuPriceText(
            price = item.price,
            currencyLabel = currencyLabel,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.testTag("menu_list_price_${item.id}"),
          )
          if (item.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = item.description,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (quantityInCart > 0) {
            Spacer(Modifier.height(4.dp))
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = "في السلة: $quantityInCart",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      if (!item.available) {
        Text(
          text = "غير متوفر حالياً",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.align(Alignment.End),
        )
      } else {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { if (selectedQty > 1) selectedQty-- },
                enabled = cafeOpen && selectedQty > 1,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("qty_minus_${item.id}"),
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "إنقاص كمية ${item.name}")
              }
              Text(
                text = "$selectedQty",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 4.dp).testTag("qty_value_${item.id}"),
              )
              IconButton(
                onClick = { if (selectedQty < 20) selectedQty++ },
                enabled = cafeOpen && selectedQty < 20,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("qty_plus_${item.id}"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة كمية ${item.name}")
              }
            }
          }

          Button(
            onClick = {
              onAddToOrder(selectedQty)
              selectedQty = 1
            },
            enabled = cafeOpen,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("add_to_order_${item.id}"),
          ) {
            Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = "أضف إلى السلة",
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MenuPriceText(
  price: Double,
  currencyLabel: String,
  style: androidx.compose.ui.text.TextStyle,
  modifier: Modifier = Modifier,
) {
  val numberText = CafeFormatters.formatPriceNumber(price)
  val resolvedCurrency = CafeFormatters.resolveCurrencyLabel(currencyLabel)
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = numberText,
      style = style,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    Text(
      text = resolvedCurrency,
      style = style,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      softWrap = false,
    )
  }
}
