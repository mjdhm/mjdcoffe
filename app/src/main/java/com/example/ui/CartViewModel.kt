package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CafeFormatters
import com.example.data.CafeRepository
import com.example.data.CartEntry
import com.example.data.LoyaltyCoupon
import com.example.data.MenuItem
import com.example.data.UserProfile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max

data class OrderPricingSummary(
  val subtotal: Double = 0.0,
  val discountAmount: Double = 0.0,
  val totalAmount: Double = 0.0,
)

class CartViewModel(
  private val repository: CafeRepository,
) : ViewModel() {

  private val _selectedItems = MutableStateFlow<List<CartEntry>>(emptyList())
  val selectedItems: StateFlow<List<CartEntry>> = _selectedItems.asStateFlow()

  val totalItemCount: StateFlow<Int> =
    _selectedItems
      .map { entries -> entries.sumOf { it.quantity } }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = 0,
      )

  val subtotal: StateFlow<Double> =
    _selectedItems
      .map { entries -> calculateSubtotal(entries) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = 0.0,
      )

  private val _specialInstructions = MutableStateFlow("")
  val specialInstructions: StateFlow<String> = _specialInstructions.asStateFlow()

  private val _isConfirming = MutableStateFlow(false)
  val isConfirming: StateFlow<Boolean> = _isConfirming.asStateFlow()

  private val _orderFeedback = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val orderFeedback = _orderFeedback.asSharedFlow()

  fun updateSpecialInstructions(instructions: String) {
    _specialInstructions.value = instructions.take(MAX_NOTE_LENGTH)
  }

  fun appendQuickInstruction(chip: String) {
    _specialInstructions.value = appendInstructionChip(_specialInstructions.value, chip)
  }

  fun addItem(
    item: MenuItem,
    quantity: Int = 1,
    customizationSummary: String = "",
  ) {
    if (!item.available) {
      _orderFeedback.tryEmit("${item.name} غير متوفر حالياً.")
      return
    }
    val cleanCustom = customizationSummary.trim().take(90)
    val safeQty = quantity.coerceIn(1, 20)
    val candidate = CartEntry(menuItem = item, quantity = safeQty, customizationSummary = cleanCustom)
    val current = _selectedItems.value.toMutableList()
    upsertCartEntry(current, candidate)
    _selectedItems.value = current
    _orderFeedback.tryEmit("تمت إضافة ${safeQty}× ${candidate.displayName()} إلى السلة")
  }

  fun reorderFromOrder(
    order: com.example.data.CafeOrder,
    menuItems: List<MenuItem>,
    cafeOpen: Boolean,
  ): Boolean {
    if (!cafeOpen) {
      _orderFeedback.tryEmit("المقهى مغلق حالياً للطلبات عن بُعد.")
      return false
    }
    val resolution = com.example.data.ReorderLogic.resolveReorderEntries(order, menuItems)
    if (resolution.entriesToAdd.isEmpty()) {
      _orderFeedback.tryEmit("أصناف هذا الطلب غير متوفرة حالياً في القائمة.")
      return false
    }
    val current = _selectedItems.value.toMutableList()
    resolution.entriesToAdd.forEach { upsertCartEntry(current, it) }
    _selectedItems.value = current
    if (order.note.isNotBlank() && _specialInstructions.value.isBlank()) {
      _specialInstructions.value = normalizeSpecialInstructions(order.note)
    }
    if (resolution.unavailableNames.isEmpty()) {
      _orderFeedback.tryEmit("تمت إضافة أصناف الطلب السابق إلى السلة")
    } else {
      _orderFeedback.tryEmit(
        "تمت إضافة الأصناف المتوفرة (غير متوفر حالياً: ${resolution.unavailableNames.joinToString("، ")})"
      )
    }
    return true
  }

  fun updateQuantity(entryKey: String, delta: Int) {
    adjustQuantityWhere(delta) { it.entryKey() == entryKey }
  }

  fun updateItemQuantity(menuItemId: String, delta: Int) {
    val current = _selectedItems.value
    val idx = current.indexOfLast { it.menuItem.id == menuItemId }
    if (idx >= 0) adjustQuantityAt(current, idx, delta)
  }

  fun updateEntryCustomization(
    entryKey: String,
    quantity: Int,
    customizationSummary: String,
    notify: Boolean = false,
  ) {
    val current = _selectedItems.value
    val existing = current.firstOrNull { it.entryKey() == entryKey } ?: return
    val updated = applyEntryCustomization(current, entryKey, quantity, customizationSummary)
    _selectedItems.value = updated
    if (notify) {
      _orderFeedback.tryEmit("تم تحديث خيارات ${existing.menuItem.name}")
    }
  }

  private fun upsertCartEntry(list: MutableList<CartEntry>, entry: CartEntry) {
    val key = entry.entryKey()
    val idx = list.indexOfFirst { it.entryKey() == key }
    if (idx >= 0) {
      val existing = list[idx]
      list[idx] = existing.copy(quantity = (existing.quantity + entry.quantity).coerceAtMost(99))
    } else {
      list.add(entry)
    }
  }

  private fun adjustQuantityWhere(delta: Int, predicate: (CartEntry) -> Boolean) {
    val current = _selectedItems.value
    val idx = current.indexOfFirst(predicate)
    if (idx >= 0) adjustQuantityAt(current, idx, delta)
  }

  private fun adjustQuantityAt(source: List<CartEntry>, idx: Int, delta: Int) {
    val current = source.toMutableList()
    val nextQty = current[idx].quantity + delta
    if (nextQty <= 0) {
      current.removeAt(idx)
    } else {
      current[idx] = current[idx].copy(quantity = nextQty.coerceAtMost(99))
    }
    _selectedItems.value = current
  }

  fun removeItem(entryKey: String) {
    _selectedItems.value = _selectedItems.value.filterNot { it.entryKey() == entryKey }
  }

  fun clearCart() {
    _selectedItems.value = emptyList()
    _specialInstructions.value = ""
  }

  fun confirmOrder(
    cafeOpen: Boolean,
    userProfile: UserProfile?,
    loyaltyCoupon: LoyaltyCoupon?,
    customerName: String,
    customerPhone: String,
    shopName: String,
    floor: String,
    note: String = _specialInstructions.value,
    payOnTab: Boolean = true,
    redeemLoyaltyDrink: Boolean,
    redeemWheelFreeDrink: Boolean,
    applyWheelDiscount: Boolean,
    popularItemIds: Set<String> = emptySet(),
    applyReferralDiscount: Boolean = true,
    onSuccess: (orderId: String) -> Unit = {},
  ) {
    if (_isConfirming.value) return
    val entries = _selectedItems.value
    if (userProfile == null) {
      _orderFeedback.tryEmit("جاري تحميل الملف الشخصي، يرجى الانتظار.")
      return
    }
    if (!cafeOpen) {
      _orderFeedback.tryEmit("المقهى مغلق حالياً للطلبات عن بُعد.")
      return
    }
    if (entries.isEmpty()) {
      _orderFeedback.tryEmit("أضف صنفاً واحداً على الأقل قبل تأكيد الطلب.")
      return
    }
    if (customerName.isBlank()) {
      _orderFeedback.tryEmit("يرجى إدخال اسم الشخص لتأكيد الطلب.")
      return
    }
    if (customerPhone.isBlank()) {
      _orderFeedback.tryEmit("يرجى إدخال رقم الهاتف لتأكيد الطلب.")
      return
    }
    if (shopName.isBlank()) {
      _orderFeedback.tryEmit("يرجى إدخال اسم المحل.")
      return
    }
    if (floor.isBlank()) {
      _orderFeedback.tryEmit("يرجى إدخال الطابق.")
      return
    }

    val finalNote = normalizeSpecialInstructions(note.ifBlank { _specialInstructions.value })

    viewModelScope.launch {
      _isConfirming.value = true
      val result =
        repository.placeOrder(
          userProfile = userProfile,
          loyaltyCoupon = loyaltyCoupon,
          cartEntries = entries,
          customerName = customerName,
          customerPhone = customerPhone,
          shopName = shopName,
          floor = floor,
          note = finalNote,
          payOnTab = true,
          redeemLoyaltyDrink = redeemLoyaltyDrink,
          redeemWheelFreeDrink = redeemWheelFreeDrink,
          applyWheelDiscount = applyWheelDiscount,
          popularItemIds = popularItemIds,
          applyReferralDiscount = applyReferralDiscount,
        )
      _isConfirming.value = false
      result.fold(
        onSuccess = { orderId ->
          _selectedItems.value = emptyList()
          _specialInstructions.value = ""
          _orderFeedback.tryEmit("تم تأكيد الطلب وإرساله إلى المقهى!")
          onSuccess(orderId)
        },
        onFailure = { error ->
          _orderFeedback.tryEmit(error.message ?: "تعذر تأكيد الطلب")
        },
      )
    }
  }

  companion object {
    const val MAX_NOTE_LENGTH = 300

    fun normalizeSpecialInstructions(raw: String): String =
      raw.trim().take(MAX_NOTE_LENGTH)

    fun appendInstructionChip(current: String, chip: String): String {
      val cleanChip = chip.trim()
      if (cleanChip.isBlank()) return current.take(MAX_NOTE_LENGTH)
      val trimmed = current.trim()
      if (trimmed.contains(cleanChip, ignoreCase = true)) {
        return current.take(MAX_NOTE_LENGTH)
      }
      val combined =
        if (trimmed.isEmpty()) cleanChip
        else "$trimmed، $cleanChip"
      return combined.take(MAX_NOTE_LENGTH)
    }

    fun calculateSubtotal(entries: List<CartEntry>): Double =
      entries.sumOf { it.lineTotal() }

    fun applyEntryCustomization(
      entries: List<CartEntry>,
      entryKey: String,
      newQuantity: Int,
      newCustomizationSummary: String,
    ): List<CartEntry> {
      val idx = entries.indexOfFirst { it.entryKey() == entryKey }
      if (idx < 0) return entries
      val cleanSummary = newCustomizationSummary.trim().take(90)
      val safeQty = newQuantity.coerceIn(1, 99)
      val list = entries.toMutableList()
      val updatedEntry = list[idx].copy(quantity = safeQty, customizationSummary = cleanSummary)
      val updatedKey = updatedEntry.entryKey()
      if (updatedKey == entryKey) {
        list[idx] = updatedEntry
        return list
      }
      val mergeIdx = list.indexOfFirst { it.entryKey() == updatedKey }
      if (mergeIdx >= 0) {
        val target = list[mergeIdx]
        list[mergeIdx] = target.copy(quantity = (target.quantity + safeQty).coerceAtMost(99))
        list.removeAt(idx)
      } else {
        list[idx] = updatedEntry
      }
      return list
    }

    fun calculatePricing(
      entries: List<CartEntry>,
      userProfile: UserProfile?,
      loyaltyCoupon: LoyaltyCoupon?,
      redeemLoyaltyDrink: Boolean,
      redeemWheelFreeDrink: Boolean,
      applyWheelDiscount: Boolean,
      popularItemIds: Set<String> = emptySet(),
      nowMs: Long = System.currentTimeMillis(),
      applyReferralDiscount: Boolean = true,
    ): OrderPricingSummary {
      val subtotal = calculateSubtotal(entries)
      if (entries.isEmpty()) return OrderPricingSummary()

      val usingLoyaltyFree =
        redeemLoyaltyDrink && (loyaltyCoupon?.freeDrinksAvailable ?: 0L) > 0L
      val usingWheelFree =
        !usingLoyaltyFree && redeemWheelFreeDrink && (userProfile?.freeDrinkCredits ?: 0L) > 0L
      val usingFreeDrink = usingLoyaltyFree || usingWheelFree

      val freeDrinkDiscount =
        when {
          usingLoyaltyFree -> {
            // 10-orders loyalty free drink is strictly from the most popular / top products
            val popularEntries =
              entries.filter { com.example.data.PopularDrinkLogic.isPopularItem(it.menuItem, popularItemIds) }
            popularEntries.maxOfOrNull { it.unitPrice() } ?: 0.0
          }
          usingWheelFree -> {
            entries.maxOfOrNull { it.unitPrice() } ?: 0.0
          }
          else -> 0.0
        }

      val wheelDiscountPercent =
        if (!usingFreeDrink && applyWheelDiscount) {
          CafeFormatters.effectiveDiscountPercent(userProfile, nowMs)
        } else {
          0L
        }
      val referralDiscountPercent =
        if (!usingFreeDrink && applyReferralDiscount) {
          CafeFormatters.effectiveReferralDiscountPercent(userProfile)
        } else {
          0L
        }
      val combinedDiscountPercent = (wheelDiscountPercent + referralDiscountPercent).coerceIn(0L, 100L)
      val percentDiscount =
        if (combinedDiscountPercent > 0L) {
          subtotal * (combinedDiscountPercent.toDouble() / 100.0)
        } else {
          0.0
        }

      val totalDiscount = (freeDrinkDiscount + percentDiscount).coerceAtMost(subtotal)
      val totalAmount = max(0.0, subtotal - totalDiscount)
      return OrderPricingSummary(
        subtotal = subtotal,
        discountAmount = totalDiscount,
        totalAmount = totalAmount,
      )
    }
  }
}
