package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.CartEntry
import com.example.data.CustomizationMode
import com.example.data.DrinkCustomizationLogic
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategory
import com.example.data.OrderPricingCalculator
import com.example.data.PopularDrinkLogic
import com.example.data.UserProfile
import com.example.ui.CartViewModel
import com.example.ui.components.CafeClosedStatusBanner
import com.example.ui.components.CafeImage

@Composable
fun CartBottomBar(
  totalItemCount: Int,
  subtotal: Double,
  currencyLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = totalItemCount > 0,
    modifier = modifier.padding(16.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.primary,
      shadowElevation = 6.dp,
      modifier =
        Modifier.fillMaxWidth()
          .clickable(onClick = onClick)
          .testTag("open_checkout_bar"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Filled.ShoppingBag,
            contentDescription = "السلة",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = "$totalItemCount في السلة",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(8.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = CafeFormatters.formatPriceNumber(subtotal),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
          )
          Text(
            text = "${CafeFormatters.resolveCurrencyLabel(currencyLabel)} • مراجعة",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CartOrderContent(
  cafeConfig: CafeConfig,
  userProfile: UserProfile?,
  loyaltyCoupon: LoyaltyCoupon?,
  cartEntries: List<CartEntry>,
  specialInstructions: String,
  isConfirming: Boolean,
  onSpecialInstructionsChange: (String) -> Unit,
  onQuickInstructionAdd: (String) -> Unit,
  onUpdateQuantity: (menuItemId: String, delta: Int) -> Unit,
  onRemoveItem: (menuItemId: String) -> Unit,
  onClearCart: () -> Unit,
  onCustomizeEntry: (entryKey: String, quantity: Int, customizationSummary: String) -> Unit = { _, _, _ -> },
  onConfirmOrder: (
    customerName: String,
    customerPhone: String,
    shopName: String,
    floor: String,
    note: String,
    payOnTab: Boolean,
    redeemLoyaltyDrink: Boolean,
    redeemWheelFreeDrink: Boolean,
    applyWheelDiscount: Boolean,
    applyReferralDiscount: Boolean,
  ) -> Unit,
  popularItemIds: Set<String> = emptySet(),
  bottomSpacing: Dp = 18.dp,
) {
  var customerName by remember(userProfile?.userId) { mutableStateOf(userProfile?.fullName.orEmpty()) }
  var customerPhone by remember(userProfile?.userId) { mutableStateOf(userProfile?.phone.orEmpty()) }
  var shopName by remember(userProfile?.userId) { mutableStateOf(userProfile?.shopName.orEmpty()) }
  var floor by remember(userProfile?.userId) { mutableStateOf(userProfile?.floor.orEmpty()) }
  var showEditDeliveryDetails by remember(userProfile?.userId) {
    mutableStateOf(userProfile?.isRegistrationComplete() != true)
  }
  LaunchedEffect(
    userProfile?.fullName,
    userProfile?.phone,
    userProfile?.shopName,
    userProfile?.floor,
  ) {
    val profile = userProfile ?: return@LaunchedEffect
    if (customerName.isBlank() && profile.fullName.isNotBlank()) {
      customerName = profile.fullName
    }
    if (customerPhone.isBlank() && profile.phone.isNotBlank()) {
      customerPhone = profile.phone
    }
    if (shopName.isBlank() && profile.shopName.isNotBlank()) {
      shopName = profile.shopName
    }
    if (floor.isBlank() && profile.floor.isNotBlank()) {
      floor = profile.floor
    }
    if (profile.isRegistrationComplete()) {
      showEditDeliveryDetails = false
    }
  }
  val hasLoyaltyFree = (loyaltyCoupon?.freeDrinksAvailable ?: 0L) > 0L
  val hasWheelFree = (userProfile?.freeDrinkCredits ?: 0L) > 0L
  val totalUnitsInCart = remember(cartEntries) { cartEntries.sumOf { it.quantity.coerceAtLeast(0) } }

  var redeemLoyalty by remember { mutableStateOf(hasLoyaltyFree) }
  var loyaltySelectionTouched by remember { mutableStateOf(false) }
  var redeemWheelFree by remember { mutableStateOf(false) }

  val effectiveDiscountPercent = CafeFormatters.effectiveDiscountPercent(userProfile)
  val effectiveReferralPercent = CafeFormatters.effectiveReferralDiscountPercent(userProfile)
  val remainingDiscountMs = CafeFormatters.remainingDiscountExpiryMs(userProfile)
  val isDiscountExpired = CafeFormatters.isDiscountExpired(userProfile)

  var applyWheelDiscount by remember(effectiveDiscountPercent) {
    mutableStateOf(effectiveDiscountPercent > 0L)
  }
  var applyReferralDiscount by remember(effectiveReferralPercent) {
    mutableStateOf(effectiveReferralPercent > 0L)
  }

  LaunchedEffect(hasLoyaltyFree) {
    if (!hasLoyaltyFree) {
      redeemLoyalty = false
      loyaltySelectionTouched = false
    } else if (!loyaltySelectionTouched) {
      redeemLoyalty = true
    }
  }
  LaunchedEffect(hasWheelFree, totalUnitsInCart, redeemLoyalty) {
    if (!hasWheelFree) {
      redeemWheelFree = false
    } else if (totalUnitsInCart < 2 && redeemLoyalty && redeemWheelFree) {
      redeemWheelFree = false
    }
  }

  val pricing =
    remember(
      cartEntries,
      userProfile,
      loyaltyCoupon,
      redeemLoyalty,
      redeemWheelFree,
      applyWheelDiscount,
      applyReferralDiscount,
      popularItemIds,
    ) {
      OrderPricingCalculator.calculate(
        entries = cartEntries,
        userProfile = userProfile,
        loyaltyCoupon = loyaltyCoupon,
        redeemLoyaltyDrink = redeemLoyalty,
        redeemWheelFreeDrink = redeemWheelFree,
        applyWheelDiscount = applyWheelDiscount,
        popularItemIds = popularItemIds,
        applyReferralDiscount = applyReferralDiscount,
      )
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "سلة الطلب",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      if (cartEntries.isNotEmpty()) {
        TextButton(
          onClick = onClearCart,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_cart_button"),
        ) {
          Text("إفراغ السلة")
        }
      }
    }

    if (cartEntries.isEmpty()) {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().testTag("empty_cart_card"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Filled.ShoppingBag,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
          )
          Spacer(Modifier.height(10.dp))
          Text("السلة فارغة", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "اختر المشروبات أو المعجنات من القائمة لبدء طلبك.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.height(18.dp))
      return
    }

    cartEntries.forEach { entry ->
      val key = entry.entryKey()
      val isPopular = PopularDrinkLogic.isPopularItem(entry.menuItem, popularItemIds)
      CartLineItemRow(
        entry = entry,
        menuCategories = cafeConfig.menuCategories,
        currencyLabel = cafeConfig.currencyLabel,
        isPopular = isPopular,
        onUpdateCustomization = { updatedSummary ->
          onCustomizeEntry(key, entry.quantity, updatedSummary)
        },
        onDecrease = { onUpdateQuantity(key, -1) },
        onIncrease = { onUpdateQuantity(key, 1) },
        onRemove = { onRemoveItem(key) },
      )
    }

    val savedFieldsReady =
      customerName.isNotBlank() &&
        customerPhone.isNotBlank() &&
        shopName.isNotBlank() &&
        floor.isNotBlank()

    if (!showEditDeliveryDetails && savedFieldsReady) {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().testTag("express_delivery_summary_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "بيانات التوصيل المحفوظة ⚡",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "$customerName • $shopName (طابق $floor)",
              style = MaterialTheme.typography.bodyMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = customerPhone,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TextButton(
            onClick = { showEditDeliveryDetails = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_delivery_details_button"),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("تعديل")
          }
        }
      }
    } else {
      OutlinedTextField(
        value = customerName,
        onValueChange = { customerName = it },
        label = { Text("اسم الشخص (إجباري)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("checkout_name_input"),
      )

      OutlinedTextField(
        value = customerPhone,
        onValueChange = { customerPhone = it },
        label = { Text("رقم الهاتف (إجباري)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input"),
      )

      OutlinedTextField(
        value = shopName,
        onValueChange = { shopName = it },
        label = { Text("اسم المحل (إجباري)") },
        leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("checkout_shop_input"),
      )

      OutlinedTextField(
        value = floor,
        onValueChange = { floor = it },
        label = { Text("الطابق (إجباري)") },
        leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("checkout_floor_input"),
      )
    }

    OutlinedTextField(
      value = specialInstructions,
      onValueChange = onSpecialInstructionsChange,
      label = { Text(stringResource(R.string.cart_special_instructions_label)) },
      placeholder = { Text(stringResource(R.string.cart_special_instructions_placeholder)) },
      leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
      supportingText = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.cart_special_instructions_helper),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Text("${specialInstructions.length}/${CartViewModel.MAX_NOTE_LENGTH}")
        }
      },
      minLines = 2,
      maxLines = 4,
      modifier = Modifier.fillMaxWidth().testTag("checkout_note_input"),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf("سكر وسط", "بدون سكر", "سكر زيادة").forEachIndexed { idx, preset ->
        AssistChip(
          onClick = { onQuickInstructionAdd(preset) },
          label = { Text(preset) },
          modifier = Modifier.testTag("quick_note_chip_$idx"),
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth().testTag("default_on_tab_notice"),
    ) {
      Text(
        text = "يُقيَّد هذا الطلب على حسابك عند إتمامه وتأكيده من المقهى (الدفع لاحقاً عند التسوية).",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      )
    }

    if (hasLoyaltyFree) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "استخدام كوبون المشروب المجاني (الولاء)",
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            text =
              if (pricing.usedLoyaltyFreeDrink) {
                "مُطبَّق الآن (-${CafeFormatters.formatPrice(pricing.loyaltyFreeDiscount, cafeConfig.currencyLabel)}) 🌟"
              } else {
                "يخصم سعر مشروب مجاني من طلبك 🌟"
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Switch(
          checked = redeemLoyalty,
          onCheckedChange = {
            loyaltySelectionTouched = true
            redeemLoyalty = it
            if (it && totalUnitsInCart < 2) redeemWheelFree = false
          },
          modifier = Modifier.testTag("redeem_loyalty_switch"),
        )
      }
    }

    if (hasWheelFree) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "استخدام مشروب مجاني من دولاب الحظ",
            style = MaterialTheme.typography.bodyLarge,
          )
          if (redeemLoyalty && totalUnitsInCart < 2) {
            Text(
              text = "أضف مشروباً آخر للاستفادة من المشروبين المجانيين معاً في نفس الطلب",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else if (pricing.usedWheelFreeDrink) {
            Text(
              text = "مُطبَّق الآن على صنف إضافي (-${CafeFormatters.formatPrice(pricing.wheelFreeDiscount, cafeConfig.currencyLabel)})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Switch(
          checked = redeemWheelFree,
          onCheckedChange = {
            redeemWheelFree = it
            if (it && totalUnitsInCart < 2) {
              loyaltySelectionTouched = true
              redeemLoyalty = false
            }
          },
          modifier = Modifier.testTag("redeem_wheel_free_switch"),
        )
      }
    }

    val freeCoveredWholeOrder =
      pricing.freeDrinkDiscount > 0.0 && pricing.remainingAfterFreeDrinks <= 0.0001
    val hasRemainingForPercent =
      pricing.freeDrinkDiscount > 0.0 && pricing.remainingAfterFreeDrinks > 0.0001

    if (effectiveDiscountPercent > 0L) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "تطبيق حسم دولاب الحظ ($effectiveDiscountPercent%)",
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            text =
              when {
                freeCoveredWholeOrder ->
                  "الطلب مغطّى بالكامل بالمشروب المجاني — سيبقى حسمك محفوظاً لطلبك القادم"
                hasRemainingForPercent ->
                  "يُطبَّق على المتبقي بعد المشروب المجاني • متبقي: ${CafeFormatters.formatRemainingDurationAr(remainingDiscountMs)}"
                else ->
                  "متبقي للصلاحية: ${CafeFormatters.formatRemainingDurationAr(remainingDiscountMs)}"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (freeCoveredWholeOrder) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.primary,
          )
        }
        Switch(
          checked = applyWheelDiscount,
          onCheckedChange = { applyWheelDiscount = it },
          modifier = Modifier.testTag("apply_wheel_discount_switch"),
        )
      }
    } else if (isDiscountExpired) {
      Text(
        text = "انتهت صلاحية حسم دولاب الحظ السابق بعد مرور 24 ساعة.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    if (effectiveReferralPercent > 0L) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "تطبيق حسم كود الدعوة ($effectiveReferralPercent%)",
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            text =
              when {
                freeCoveredWholeOrder ->
                  "الطلب مغطّى بالكامل بالمشروب المجاني — سيبقى حسم الدعوة محفوظاً لطلبك القادم"
                hasRemainingForPercent ->
                  "يُطبَّق على المبلغ المتبقي بعد المشروب المجاني بدون تعارض"
                else ->
                  "مكافأة إحالة دائمة — مستقل عن حسم الدولاب"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (freeCoveredWholeOrder) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.primary,
          )
        }
        Switch(
          checked = applyReferralDiscount,
          onCheckedChange = { applyReferralDiscount = it },
          modifier = Modifier.testTag("apply_referral_discount_switch"),
        )
      }
    }

    // Order Subtotal & Total Breakdown Card
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "المجموع الفرعي",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Text(
            text = CafeFormatters.formatPrice(pricing.subtotal, cafeConfig.currencyLabel),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.testTag("cart_subtotal_value"),
          )
        }
        if (pricing.discountAmount > 0.0) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "الحسم المكتسب",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
              text = "-${CafeFormatters.formatPrice(pricing.discountAmount, cafeConfig.currencyLabel)}",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "الإجمالي النهائي",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Text(
            text = CafeFormatters.formatPrice(pricing.totalAmount, cafeConfig.currencyLabel),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("cart_total_value"),
          )
        }
      }
    }

    val fieldsValid =
      customerName.isNotBlank() &&
        customerPhone.isNotBlank() &&
        shopName.isNotBlank() &&
        floor.isNotBlank()

    if (!cafeConfig.open && cafeConfig.statusNoticeVisible) {
      CafeClosedStatusBanner(
        closedMessage = cafeConfig.closedStatusMessage,
        workingHoursText = cafeConfig.workingHoursText,
        showWorkingHours = cafeConfig.workingHoursVisible,
        modifier = Modifier.testTag("cart_closed_notice_card"),
      )
    }

    Button(
      onClick = {
        onConfirmOrder(
          customerName,
          customerPhone,
          shopName,
          floor,
          specialInstructions,
          true,
          redeemLoyalty,
          redeemWheelFree,
          applyWheelDiscount,
          applyReferralDiscount,
        )
      },
      enabled = !isConfirming && cafeConfig.open && fieldsValid,
      shape = RoundedCornerShape(16.dp),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 52.dp)
          .minimumInteractiveComponentSize()
          .testTag("confirm_order_button"),
    ) {
      if (isConfirming) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          color = MaterialTheme.colorScheme.onPrimary,
          strokeWidth = 2.dp,
        )
      } else {
        Icon(
          imageVector = Icons.Filled.CheckCircle,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            when {
              cafeConfig.open -> "تأكيد الطلب"
              cafeConfig.statusNoticeVisible -> "المقهى مغلق حالياً"
              else -> "استقبال الطلبات متوقف حالياً"
            },
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
    Spacer(Modifier.height(bottomSpacing))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartLineItemRow(
  entry: CartEntry,
  menuCategories: List<MenuCategory> = emptyList(),
  currencyLabel: String,
  isPopular: Boolean = false,
  onUpdateCustomization: (String) -> Unit,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onRemove: () -> Unit,
) {
  val mode =
    remember(entry.menuItem.category, menuCategories) {
      DrinkCustomizationLogic.modeForCategory(entry.menuItem.category, menuCategories)
    }
  val parsed =
    remember(entry.customizationSummary, mode) {
      DrinkCustomizationLogic.parseSummary(entry.customizationSummary, mode)
    }
  val isDouble = parsed.size == DrinkCustomizationLogic.DOUBLE_SIZE
  val chipColors =
    FilterChipDefaults.filterChipColors(
      selectedContainerColor = MaterialTheme.colorScheme.primary,
      selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
      selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
      containerColor = MaterialTheme.colorScheme.surfaceVariant,
      labelColor = MaterialTheme.colorScheme.onSurface,
    )

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth().testTag("cart_item_row_${entry.menuItem.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        CafeImage(
          imageKey = entry.menuItem.imageUrl,
          contentDescription = entry.menuItem.name,
          modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = entry.menuItem.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (isPopular) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Star,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(11.dp),
                )
                Text(
                  text = "من قائمتك الأكثر طلباً (مشمول بالمجاني)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
          if (parsed.customNote.isNotBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = parsed.customNote,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
          Text(
            text =
              if (isDouble) {
                "${CafeFormatters.formatPrice(entry.unitPrice(), currencyLabel)} للواحد (سعر دبل ×2)"
              } else {
                "${CafeFormatters.formatPrice(entry.unitPrice(), currencyLabel)} للواحد"
              },
            style = MaterialTheme.typography.bodySmall,
            color = if (isDouble) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRemove,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            Icons.Filled.DeleteOutline,
            contentDescription = "حذف ${entry.menuItem.name}",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }

      if (mode == CustomizationMode.DRINK) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "الحجم (يضاعف السعر عند اختيار دبل)",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DrinkCustomizationLogic.drinkSizes.forEach { size ->
              val selected = parsed.size == size
              val sizeLabel =
                if (size == DrinkCustomizationLogic.DOUBLE_SIZE) {
                  "$size (×2)"
                } else {
                  size
                }
              FilterChip(
                selected = selected,
                onClick = {
                  if (!selected) {
                    onUpdateCustomization(
                      DrinkCustomizationLogic.buildDrinkSummary(
                        size = size,
                        sugar = parsed.sugar,
                        customNote = parsed.customNote,
                      )
                    )
                  }
                },
                label = { Text(sizeLabel) },
                leadingIcon =
                  if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("cart_size_${entry.menuItem.id}_$size"),
              )
            }
          }

          Text(
            text = "مستوى السكر",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DrinkCustomizationLogic.drinkSugarLevels.forEach { sugar ->
              val selected = parsed.sugar == sugar
              FilterChip(
                selected = selected,
                onClick = {
                  onUpdateCustomization(
                    DrinkCustomizationLogic.buildDrinkSummary(
                      size = parsed.size,
                      sugar = if (selected) "" else sugar,
                      customNote = parsed.customNote,
                    )
                  )
                },
                label = { Text(sugar) },
                leadingIcon =
                  if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("cart_sugar_${entry.menuItem.id}_$sugar"),
              )
            }
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "طريقة التقديم",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DrinkCustomizationLogic.pastryOptions.forEach { option ->
              val selected = parsed.pastryOption == option
              FilterChip(
                selected = selected,
                onClick = {
                  if (!selected) {
                    onUpdateCustomization(
                      DrinkCustomizationLogic.buildPastrySummary(
                        servingOption = option,
                        customNote = parsed.customNote,
                      )
                    )
                  }
                },
                label = { Text(option) },
                leadingIcon =
                  if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("cart_pastry_${entry.menuItem.id}_$option"),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = CafeFormatters.formatPrice(entry.lineTotal(), currencyLabel),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(12.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onDecrease,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Remove, contentDescription = "إنقاص ${entry.menuItem.name}")
            }
            Text(
              text = "${entry.quantity}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
              onClick = onIncrease,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "زيادة ${entry.menuItem.name}")
            }
          }
        }
      }
    }
  }
}
