package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

enum class OrderStatus(val label: String) {
  PENDING("قيد الانتظار"),
  CONFIRMED("تم التأكيد"),
  PREPARING("قيد التحضير"),
  READY("جاهز للاستلام"),
  COMPLETED("تم التسليم"),
  CANCELLED("ملغي");

  fun isActive(): Boolean = this != COMPLETED && this != CANCELLED

  companion object {
    fun fromRaw(raw: String?): OrderStatus =
      entries.firstOrNull { it.name == raw } ?: PENDING
  }
}

enum class AccountStatus(val label: String) {
  CLEAR("لا توجد مستحقات"),
  HAS_DUES("مستحقات غير مدفوعة"),
  SETTLED("تمت التسوية");

  companion object {
    fun fromRaw(raw: String?): AccountStatus =
      entries.firstOrNull { it.name == raw } ?: CLEAR
  }
}

enum class PaymentStatus(val label: String) {
  UNPAID("الدفع لاحقاً"),
  ON_TAB("على الحساب"),
  PAID("مدفوع");

  companion object {
    fun fromRaw(raw: String?): PaymentStatus =
      entries.firstOrNull { it.name == raw } ?: ON_TAB
  }
}

enum class NotificationType {
  NEW_ORDER,
  ORDER_STATUS,
  BALANCE_SETTLED,
  ADMIN_BROADCAST,
  LOYALTY_REWARD,
  CUSTOMER_MESSAGE,
  SPIN_READY;

  companion object {
    fun fromRaw(raw: String?): NotificationType =
      entries.firstOrNull { it.name == raw } ?: ADMIN_BROADCAST
  }
}

object OrderNotificationPolicy {
  fun shouldNotifyCustomerOnStatusChange(
    previousStatus: OrderStatus,
    newStatus: OrderStatus,
  ): Boolean = newStatus == OrderStatus.COMPLETED && previousStatus != OrderStatus.COMPLETED
}

data class OrderBillingUpdate(
  val totalOrders: Long,
  val completedOrders: Long,
  val outstandingDues: Double,
  val accountStatus: String,
)

object OrderBillingPolicy {
  fun applyOrderStatusTransition(
    currentUser: UserProfile,
    order: CafeOrder,
    previousStatus: OrderStatus,
    newStatus: OrderStatus,
    finalPaymentStatus: PaymentStatus,
  ): OrderBillingUpdate {
    val newlyCompleted = newStatus == OrderStatus.COMPLETED && previousStatus != OrderStatus.COMPLETED
    if (!newlyCompleted) {
      return OrderBillingUpdate(
        totalOrders = currentUser.totalOrders,
        completedOrders = currentUser.completedOrders,
        outstandingDues = currentUser.outstandingDues,
        accountStatus = currentUser.accountStatus,
      )
    }
    val addedDues =
      if (order.totalAmount > 0.0 && finalPaymentStatus != PaymentStatus.PAID) {
        order.totalAmount
      } else {
        0.0
      }
    val newDues = currentUser.outstandingDues + addedDues
    val newAccountStatus =
      if (newDues > 0.001) AccountStatus.HAS_DUES.name else currentUser.accountStatus
    return OrderBillingUpdate(
      totalOrders = currentUser.totalOrders + 1L,
      completedOrders = currentUser.completedOrders + 1L,
      outstandingDues = newDues,
      accountStatus = newAccountStatus,
    )
  }
}

data class OrderRewardRestoreUpdate(
  val activeDiscountPercent: Long,
  val discountGrantedAt: Timestamp?,
  val referralDiscountPercent: Long,
  val freeDrinkCredits: Long,
  val restoreLoyaltyFreeDrink: Boolean,
  val restoredWheelDiscountPercent: Long,
  val restoredReferralDiscountPercent: Long,
  val restoredWheelFreeDrink: Boolean,
  val expiredWheelDiscountPercent: Long,
) {
  val didRestoreAny: Boolean
    get() =
      restoredWheelDiscountPercent > 0L ||
        restoredReferralDiscountPercent > 0L ||
        restoredWheelFreeDrink ||
        restoreLoyaltyFreeDrink
}

object OrderDiscountRestorePolicy {
  fun evaluateOnAdminCancel(
    currentUser: UserProfile,
    order: CafeOrder,
    previousStatus: OrderStatus,
    newStatus: OrderStatus,
    nowMs: Long = System.currentTimeMillis(),
  ): OrderRewardRestoreUpdate =
    evaluateOnCancel(
      currentUser = currentUser,
      order = order,
      previousStatus = previousStatus,
      newStatus = newStatus,
      nowMs = nowMs,
    )

  fun evaluateOnCancel(
    currentUser: UserProfile,
    order: CafeOrder,
    previousStatus: OrderStatus,
    newStatus: OrderStatus,
    nowMs: Long = System.currentTimeMillis(),
  ): OrderRewardRestoreUpdate {
    val existingValidWheel = CafeFormatters.effectiveDiscountPercent(currentUser, nowMs)
    val existingGrantedAt = if (existingValidWheel > 0L) currentUser.discountGrantedAt else null
    if (
      newStatus != OrderStatus.CANCELLED ||
      previousStatus == OrderStatus.CANCELLED ||
      order.rewardsRestoredOnCancel
    ) {
      return OrderRewardRestoreUpdate(
        activeDiscountPercent = currentUser.activeDiscountPercent,
        discountGrantedAt = currentUser.discountGrantedAt,
        referralDiscountPercent = currentUser.referralDiscountPercent,
        freeDrinkCredits = currentUser.freeDrinkCredits,
        restoreLoyaltyFreeDrink = false,
        restoredWheelDiscountPercent = 0L,
        restoredReferralDiscountPercent = 0L,
        restoredWheelFreeDrink = false,
        expiredWheelDiscountPercent = 0L,
      )
    }

    val orderWheelPct = order.appliedWheelDiscountPercent.coerceIn(0L, 100L)
    val orderGrantedAt = order.appliedWheelDiscountGrantedAt
    var nextWheelPct = existingValidWheel
    var nextGrantedAt = existingGrantedAt
    var restoredWheelPct = 0L
    var expiredWheelPct = 0L

    if (orderWheelPct > 0L) {
      val stillValid =
        orderGrantedAt != null &&
          CafeFormatters.effectiveDiscountPercent(
            UserProfile(
              activeDiscountPercent = orderWheelPct,
              discountGrantedAt = orderGrantedAt,
            ),
            nowMs = nowMs,
          ) > 0L
      if (stillValid) {
        if (orderWheelPct > existingValidWheel) {
          restoredWheelPct = orderWheelPct
          nextWheelPct = orderWheelPct
          nextGrantedAt = orderGrantedAt
        }
      } else {
        expiredWheelPct = orderWheelPct
      }
    }

    val orderReferralPct = order.appliedReferralDiscountPercent.coerceIn(0L, 100L)
    val nextReferralPct =
      if (orderReferralPct > 0L) {
        maxOf(currentUser.referralDiscountPercent.coerceIn(0L, 100L), orderReferralPct)
      } else {
        currentUser.referralDiscountPercent
      }

    val restoredWheelFree = order.usedWheelFreeDrink
    val nextFreeCredits =
      if (restoredWheelFree) (currentUser.freeDrinkCredits.coerceAtLeast(0L) + 1L).coerceAtMost(100L)
      else currentUser.freeDrinkCredits

    return OrderRewardRestoreUpdate(
      activeDiscountPercent = nextWheelPct,
      discountGrantedAt = nextGrantedAt,
      referralDiscountPercent = nextReferralPct,
      freeDrinkCredits = nextFreeCredits,
      restoreLoyaltyFreeDrink = order.usedLoyaltyFreeDrink,
      restoredWheelDiscountPercent = restoredWheelPct,
      restoredReferralDiscountPercent = orderReferralPct,
      restoredWheelFreeDrink = restoredWheelFree,
      expiredWheelDiscountPercent = expiredWheelPct,
    )
  }
}

enum class CafeFontStyle(val label: String) {
  CLASSIC("كلاسيكي"),
  MODERN("عصري"),
  EDITORIAL("عريض");

  companion object {
    fun fromRaw(raw: String?): CafeFontStyle =
      entries.firstOrNull { it.name == raw } ?: CLASSIC
  }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class StartCustomField(
  val id: String = "",
  val label: String = "",
  val value: String = "",
  val inputRequiredForCustomer: Boolean = false,
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "id" to id,
      "label" to label,
      "value" to value,
      "inputRequiredForCustomer" to inputRequiredForCustomer,
    )
}

@Keep
@Immutable
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val fullName: String = "",
  val phone: String = "",
  val shopName: String = "",
  val floor: String = "",
  val email: String = "",
  val avatarImageUrl: String = "",
  val fcmToken: String? = null,
  val balance: Double = 0.0,
  val outstandingDues: Double = 0.0,
  val accountStatus: String = AccountStatus.CLEAR.name,
  val totalOrders: Long = 0L,
  val completedOrders: Long = 0L,
  val recentOrderIds: List<String> = emptyList(),
  val lastOrderId: String? = null,
  val lastOrderStatus: String? = null,
  @ServerTimestamp val lastSpinAt: Timestamp? = null,
  val spinCount: Long = 0L,
  val lastFreeDrinkSpinCount: Long = 0L,
  @ServerTimestamp val discountGrantedAt: Timestamp? = null,
  val activeDiscountPercent: Long = 0L,
  val referralDiscountPercent: Long = 0L,
  val freeDrinkCredits: Long = 0L,
  val referralCode: String = "",
  val referredByCode: String = "",
  val referredByUserId: String = "",
  val customFieldValues: Map<String, String> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun isRegistrationComplete(): Boolean =
    fullName.isNotBlank() &&
      phone.isNotBlank() &&
      shopName.isNotBlank() &&
      floor.isNotBlank()
}

enum class ReferralRewardType(val label: String) {
  DISCOUNT("حسم % للزبون الداعي"),
  FREE_DRINK("مشروب مجاني للزبون الداعي");

  companion object {
    fun fromRaw(raw: String?): ReferralRewardType =
      entries.firstOrNull { it.name == raw } ?: DISCOUNT
  }
}

object ReferralLogic {
  private val CODE_REGEX = Regex("^[A-Z0-9\\-]{4,16}$")

  fun generateCodeForUid(uid: String): String {
    val cleanUid = uid.trim()
    if (cleanUid.isEmpty()) return ""
    val digest =
      java.security.MessageDigest.getInstance("SHA-256")
        .digest(cleanUid.toByteArray(Charsets.UTF_8))
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix =
      buildString {
        for (i in 0 until 6) {
          val byteVal = digest[i].toInt() and 0xFF
          append(alphabet[byteVal % alphabet.length])
        }
      }
    return "RO-$suffix"
  }

  fun normalizeCode(raw: String): String {
    val mapped =
      buildString(raw.length) {
        for (ch in raw.trim()) {
          when (ch) {
            in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
            '–', '—', '−', '‐', '‑', '‒' -> append('-')
            else -> append(ch)
          }
        }
      }
    return mapped.uppercase(Locale.US).replace(Regex("\\s+"), "")
  }

  fun isValidCodeFormat(raw: String): Boolean {
    val normalized = normalizeCode(raw)
    return CODE_REGEX.matches(normalized)
  }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class AdminEmail(
  @DocumentId val id: String = "",
  val email: String = "",
  val addedByUid: String = "",
  val addedByEmail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

object AdminEmailLogic {
  const val PRIMARY_ADMIN_EMAIL = "mjd.alhamwi1994@gmail.com"
  private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

  fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

  fun isValidEmail(raw: String): Boolean {
    val normalized = normalizeEmail(raw)
    return normalized.length in 5..120 && EMAIL_REGEX.matches(normalized)
  }

  fun isProtectedPrimary(raw: String): Boolean =
    normalizeEmail(raw) == PRIMARY_ADMIN_EMAIL
}

@Keep
@Immutable
@IgnoreExtraProperties
data class OrderItem(
  val menuItemId: String = "",
  val name: String = "",
  val unitPrice: Double = 0.0,
  val quantity: Long = 1L,
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "menuItemId" to menuItemId,
      "name" to name,
      "unitPrice" to unitPrice,
      "quantity" to quantity,
    )
}

@Keep
@Immutable
@IgnoreExtraProperties
data class CafeOrder(
  @DocumentId val id: String = "",
  val userId: String = "",
  val customerName: String = "",
  val customerPhone: String = "",
  val shopName: String = "",
  val floor: String = "",
  val items: List<OrderItem> = emptyList(),
  val itemsSummary: String = "",
  val subtotal: Double = 0.0,
  val discountAmount: Double = 0.0,
  val totalAmount: Double = 0.0,
  val note: String = "",
  val status: String = OrderStatus.PENDING.name,
  val paymentStatus: String = PaymentStatus.ON_TAB.name,
  val usedFreeDrink: Boolean = false,
  val statusNote: String = "",
  val appliedWheelDiscountPercent: Long = 0L,
  val appliedWheelDiscountGrantedAt: Timestamp? = null,
  val appliedReferralDiscountPercent: Long = 0L,
  val usedWheelFreeDrink: Boolean = false,
  val usedLoyaltyFreeDrink: Boolean = false,
  val rewardsRestoredOnCancel: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

object ActiveOrderSelector {
  fun selectMostRecentActive(orders: List<CafeOrder>): CafeOrder? =
    orders
      .filter { OrderStatus.fromRaw(it.status).isActive() }
      .maxByOrNull { it.createdAt?.seconds ?: Long.MAX_VALUE }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class MenuItem(
  @DocumentId val id: String = "",
  val name: String = "",
  val description: String = "",
  val category: String = "إسبريسو",
  val price: Double = 0.0,
  val imageUrl: String = "preset:signature",
  val available: Boolean = true,
  val featured: Boolean = false,
  val sortOrder: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@Immutable
@IgnoreExtraProperties
data class LoyaltyCoupon(
  @DocumentId val id: String = "",
  val userId: String = "",
  val stampsCount: Long = 0L,
  val targetStamps: Long = 10L,
  val freeDrinksAvailable: Long = 0L,
  val totalRedeemed: Long = 0L,
  val couponVisible: Boolean = true,
  val lastStampedOrderId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@Immutable
@IgnoreExtraProperties
data class WheelPrize(
  val label: String = "",
  val type: String = "TRY_AGAIN", // DISCOUNT | FREE_DRINK | TRY_AGAIN
  val value: Long = 0L,
  val colorHex: String = "#6E473B",
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "label" to label,
      "type" to type,
      "value" to value,
      "colorHex" to colorHex,
    )
}

enum class PromoLinkType(val label: String) {
  NONE("بدون رابط"),
  MENU_ITEM("صنف من القائمة"),
  APP_PAGE("صفحة داخل التطبيق"),
  EXTERNAL_URL("رابط خارجي");

  companion object {
    fun fromRaw(raw: String?): PromoLinkType =
      entries.firstOrNull { it.name == raw } ?: NONE
  }
}

enum class PromoAppPage(val label: String) {
  MENU("القائمة الرئيسية"),
  CART("السلة"),
  ORDERS("الطلبات"),
  REWARDS("المكافآت ودولاب الحظ"),
  PROFILE("الملف الشخصي"),
  MESSAGES("الرسائل والدعم");

  companion object {
    fun fromRaw(raw: String?): PromoAppPage =
      entries.firstOrNull { it.name == raw } ?: MENU
  }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class PromoBannerAd(
  val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val discountBadge: String = "",
  val imageUrl: String = "preset:signature",
  val active: Boolean = true,
  val linkType: String = PromoLinkType.NONE.name,
  val linkTarget: String = "",
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "id" to id,
      "title" to title,
      "subtitle" to subtitle,
      "discountBadge" to discountBadge,
      "imageUrl" to imageUrl,
      "active" to active,
      "linkType" to linkType,
      "linkTarget" to linkTarget,
    )
}

@Keep
@Immutable
@IgnoreExtraProperties
data class MenuCategory(
  val id: String = "",
  val name: String = "",
  val active: Boolean = true,
  val customizationMode: String = CustomizationMode.DRINK.name, // DRINK | PASTRY
  val sortOrder: Long = 0L,
  val imageUrl: String = "preset:signature",
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "id" to id,
      "name" to name,
      "active" to active,
      "customizationMode" to customizationMode,
      "sortOrder" to sortOrder,
      "imageUrl" to imageUrl,
    )
}

internal fun countNonCancelledOrderItems(
  orders: List<CafeOrder>,
): Pair<Map<String, Int>, Map<String, Int>> {
  val countsById = mutableMapOf<String, Int>()
  val countsByName = mutableMapOf<String, Int>()

  orders.forEach { order ->
    if (OrderStatus.fromRaw(order.status) != OrderStatus.CANCELLED) {
      order.items.forEach { orderItem ->
        val qty = orderItem.quantity.toInt().coerceAtLeast(1)
        if (orderItem.menuItemId.isNotBlank()) {
          countsById[orderItem.menuItemId] = (countsById[orderItem.menuItemId] ?: 0) + qty
        }
        val (baseName, _) = DrinkCustomizationLogic.extractCustomizationFromOrderItemName(orderItem.name)
        if (baseName.isNotBlank()) {
          countsByName[baseName] = (countsByName[baseName] ?: 0) + qty
        }
      }
    }
  }
  return countsById to countsByName
}

object PopularDrinkLogic {
  fun isPopularItem(
    item: MenuItem,
    popularItemIds: Set<String> = emptySet(),
  ): Boolean = item.id in popularItemIds

  fun resolvePopularItemIds(
    menuItems: List<MenuItem>,
    orders: List<CafeOrder>,
    limit: Int = 8,
  ): Set<String> {
    if (menuItems.isEmpty() || orders.isEmpty()) return emptySet()
    val (countsById, countsByName) = countNonCancelledOrderItems(orders)

    return menuItems
      .asSequence()
      .filter { it.available }
      .map { item ->
        val count = countsById[item.id] ?: countsByName[itemKey(item)] ?: 0
        item to count
      }
      .filter { (_, count) -> count > 0 }
      .sortedWith(
        compareByDescending<Pair<MenuItem, Int>> { it.second }
          .thenBy { it.first.sortOrder }
      )
      .take(limit)
      .map { it.first.id }
      .toSet()
  }

  private fun itemKey(item: MenuItem): String = item.name.trim()
}

@Keep
@Immutable
@IgnoreExtraProperties
data class CafeConfig(
  @DocumentId val id: String = "",
  val cafeName: String = "majd caffe",
  val open: Boolean = true,
  val couponFeatureEnabled: Boolean = true,
  val wheelFeatureEnabled: Boolean = true,
  val primaryColorHex: String = "#291C0E",
  val accentColorHex: String = "#6E473B",
  val backgroundColorHex: String = "#E1D4C2",
  val fontStyle: String = CafeFontStyle.CLASSIC.name,
  val bannerImageKey: String = "preset:hero",
  val startHeroImageKey: String = "preset:hero",
  val signatureImageKey: String = "preset:signature",
  val promoAds: List<PromoBannerAd> = defaultPromoAds(),
  val menuCategories: List<MenuCategory> = defaultMenuCategories(),
  val startBadgeText: String = "قهوة مختصة وتوصيل سريع",
  val startTitle: String = "majd caffe",
  val startSubtitle: String =
    "اطلب مشروباتك بالليرة السورية الجديدة، تابع وقت وحالة طلبك، ولف الدولاب كل 24 ساعة.",
  val startCardTitle: String = "تسجيل الدخول بحساب Google",
  val startCardSubtitle: String =
    "اختر حساب Google للمتابعة؛ يكمل الزبون بيانات التوصيل دون كتابة بريد، وتفتح الإدارة لوحة التحكم مباشرة.",
  val startHighlights: List<String> = defaultStartHighlights(),
  val startCustomFields: List<StartCustomField> = emptyList(),
  val aboutTitle: String = "حول التطبيق والحقوق",
  val aboutBody: String =
    "مقهى majd caffe للقهوة المختصة — خدمة طلب وتوصيل سريعة للمحلات والمكاتب داخل المبنى.",
  val copyrightText: String = "© 2026 majd caffe. جميع الحقوق محفوظة.",
  val referralEnabled: Boolean = true,
  val referralRewardType: String = ReferralRewardType.DISCOUNT.name,
  val referralDiscountPercent: Long = 15L,
  val currencyLabel: String = "ل.س",
  val statusNoticeVisible: Boolean = true,
  val workingHoursVisible: Boolean = true,
  val workingHoursText: String = "يومياً من 8:00 صباحاً حتى 10:00 مساءً",
  val closedStatusMessage: String = "المقهى مغلق حالياً ولا يستقبل طلبات عن بُعد في الوقت الحالي.",
  val wheelPrizes: List<WheelPrize> = defaultWheelPrizes(),
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    fun defaultStartHighlights(): List<String> =
      listOf(
        "التسجيل للزبائن برقم الهاتف واسم الشخص واسم المحل والطابق دون إدخال بريد إلكتروني",
        "عرض تاريخ ووقت الطلب والأسعار بالليرة السورية الجديدة",
        "حساب الإدارة يفتح لوحة التحكم والتحليلات مباشرة",
      )

    fun defaultWheelPrizes(): List<WheelPrize> =
      listOf(
        WheelPrize(label = "حسم 15%", type = "DISCOUNT", value = 15L, colorHex = "#6E473B"),
        WheelPrize(label = "حظ أوفر", type = "TRY_AGAIN", value = 0L, colorHex = "#A78D78"),
        WheelPrize(label = "مشروب مجاني", type = "FREE_DRINK", value = 1L, colorHex = "#291C0E"),
        WheelPrize(label = "حسم 10%", type = "DISCOUNT", value = 10L, colorHex = "#BEB5A9"),
        WheelPrize(label = "حاول غداً", type = "TRY_AGAIN", value = 0L, colorHex = "#6E473B"),
        WheelPrize(label = "حسم 25%", type = "DISCOUNT", value = 25L, colorHex = "#E1D4C2"),
      )

    fun defaultPromoAds(): List<PromoBannerAd> =
      listOf(
        PromoBannerAd(
          id = "promo_featured_1",
          title = "سبانيش لاتيه بالكراميل الطازج",
          subtitle = "تحميص مختص وحليب مخملي يصلك ساخناً حتى محلك",
          discountBadge = "حسم 20%",
          imageUrl = "preset:signature",
          active = true,
        ),
        PromoBannerAd(
          id = "promo_featured_2",
          title = "لف الدولاب واربح مشروبك المجاني",
          subtitle = "جرّب حظك كل 24 ساعة واحصل على حسومات حصرية",
          discountBadge = "مكافآت يومية",
          imageUrl = "preset:hero",
          active = true,
          linkType = PromoLinkType.APP_PAGE.name,
          linkTarget = PromoAppPage.REWARDS.name,
        ),
      )

    fun defaultMenuCategories(): List<MenuCategory> =
      listOf(
        MenuCategory(
          id = "cat_espresso",
          name = "إسبريسو",
          active = true,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 1L,
          imageUrl = "preset:signature",
        ),
        MenuCategory(
          id = "cat_cold",
          name = "مشروبات باردة",
          active = true,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 2L,
          imageUrl = "preset:hero",
        ),
        MenuCategory(
          id = "cat_tea",
          name = "شاي وماتشا",
          active = true,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 3L,
          imageUrl = "preset:signature",
        ),
        MenuCategory(
          id = "cat_specials",
          name = "مشروبات خاصة",
          active = true,
          customizationMode = CustomizationMode.DRINK.name,
          sortOrder = 4L,
          imageUrl = "preset:hero",
        ),
        MenuCategory(
          id = "cat_pastries",
          name = "معجنات",
          active = true,
          customizationMode = CustomizationMode.PASTRY.name,
          sortOrder = 5L,
          imageUrl = "preset:hero",
        ),
      )
  }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class CafeNotification(
  @DocumentId val id: String = "",
  val recipientId: String = "",
  val title: String = "",
  val body: String = "",
  val type: String = NotificationType.ADMIN_BROADCAST.name,
  val orderId: String = "",
  val read: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@Immutable
@IgnoreExtraProperties
data class CustomerMessage(
  @DocumentId val id: String = "",
  val userId: String = "",
  val customerName: String = "",
  val customerPhone: String = "",
  val shopName: String = "",
  val floor: String = "",
  val text: String = "",
  val adminReply: String = "",
  val readByAdmin: Boolean = false,
  val readByCustomer: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val repliedAt: Timestamp? = null,
)

object CustomerMessagesLogic {
  fun countUnreadAdminReplies(messages: List<CustomerMessage>): Int =
    messages.count { it.adminReply.isNotBlank() && !it.readByCustomer }
}

@Immutable
data class CartEntry(
  val menuItem: MenuItem,
  val quantity: Int = 1,
  val customizationSummary: String = "",
) {
  fun entryKey(): String {
    val clean = customizationSummary.trim()
    return if (clean.isEmpty()) menuItem.id else "${menuItem.id}|$clean"
  }

  fun displayName(): String {
    val clean = customizationSummary.trim()
    return if (clean.isEmpty()) menuItem.name else "${menuItem.name} ($clean)"
  }

  fun unitPrice(): Double =
    DrinkCustomizationLogic.effectiveUnitPrice(menuItem.price, customizationSummary)

  fun lineTotal(): Double = unitPrice() * quantity
}

data class LoyaltyStampResult(
  val stampsCount: Long,
  val freeDrinksAvailable: Long,
  val earnedFreeDrinks: Long,
)

object LoyaltyStampPolicy {
  fun applyCompletedOrderStamp(
    currentStampsCount: Long,
    targetStamps: Long,
    currentFreeDrinksAvailable: Long,
  ): LoyaltyStampResult {
    val safeTarget = targetStamps.coerceIn(1L, 20L)
    val safeCurrentStamps = currentStampsCount.coerceAtLeast(0L)
    val nextRaw = safeCurrentStamps + 1L
    val earned = nextRaw / safeTarget
    val nextStamps = nextRaw % safeTarget
    val nextFree = (currentFreeDrinksAvailable.coerceAtLeast(0L) + earned).coerceAtMost(100L)
    return LoyaltyStampResult(
      stampsCount = nextStamps,
      freeDrinksAvailable = nextFree,
      earnedFreeDrinks = earned,
    )
  }
}

data class OrderPricingResult(
  val subtotal: Double = 0.0,
  val freeDrinkDiscount: Double = 0.0,
  val loyaltyFreeDiscount: Double = 0.0,
  val wheelFreeDiscount: Double = 0.0,
  val remainingAfterFreeDrinks: Double = 0.0,
  val percentDiscount: Double = 0.0,
  val appliedWheelDiscountPercent: Long = 0L,
  val appliedReferralDiscountPercent: Long = 0L,
  val usedLoyaltyFreeDrink: Boolean = false,
  val usedWheelFreeDrink: Boolean = false,
  val discountAmount: Double = 0.0,
  val totalAmount: Double = 0.0,
)

object OrderPricingCalculator {
  private data class CartUnit(
    val unitPrice: Double,
    val isPopular: Boolean,
  )

  fun calculate(
    entries: List<CartEntry>,
    userProfile: UserProfile?,
    loyaltyCoupon: LoyaltyCoupon?,
    redeemLoyaltyDrink: Boolean,
    redeemWheelFreeDrink: Boolean,
    applyWheelDiscount: Boolean,
    popularItemIds: Set<String> = emptySet(),
    nowMs: Long = System.currentTimeMillis(),
    applyReferralDiscount: Boolean = true,
  ): OrderPricingResult {
    if (entries.isEmpty()) return OrderPricingResult()
    val subtotal = entries.sumOf { it.lineTotal() }

    val remainingUnits = mutableListOf<CartUnit>()
    entries.forEach { entry ->
      val qty = entry.quantity.coerceIn(0, 200)
      val price = entry.unitPrice().coerceAtLeast(0.0)
      val popular = PopularDrinkLogic.isPopularItem(entry.menuItem, popularItemIds)
      repeat(qty) {
        remainingUnits.add(CartUnit(unitPrice = price, isPopular = popular))
      }
    }

    var loyaltyFreeDiscount = 0.0
    var usedLoyaltyFree = false
    if (redeemLoyaltyDrink && (loyaltyCoupon?.freeDrinksAvailable ?: 0L) > 0L) {
      val preferredIdx =
        remainingUnits.indices
          .filter { remainingUnits[it].isPopular && remainingUnits[it].unitPrice > 0.0 }
          .maxByOrNull { remainingUnits[it].unitPrice }
      val fallbackIdx =
        remainingUnits.indices
          .filter { remainingUnits[it].unitPrice > 0.0 }
          .maxByOrNull { remainingUnits[it].unitPrice }
      val chosenIdx = preferredIdx ?: fallbackIdx
      if (chosenIdx != null) {
        loyaltyFreeDiscount = remainingUnits[chosenIdx].unitPrice
        usedLoyaltyFree = true
        remainingUnits.removeAt(chosenIdx)
      }
    }

    var wheelFreeDiscount = 0.0
    var usedWheelFree = false
    if (redeemWheelFreeDrink && (userProfile?.freeDrinkCredits ?: 0L) > 0L) {
      val chosenIdx =
        remainingUnits.indices
          .filter { remainingUnits[it].unitPrice > 0.0 }
          .maxByOrNull { remainingUnits[it].unitPrice }
      if (chosenIdx != null) {
        wheelFreeDiscount = remainingUnits[chosenIdx].unitPrice
        usedWheelFree = true
        remainingUnits.removeAt(chosenIdx)
      }
    }

    val freeDrinkDiscount = (loyaltyFreeDiscount + wheelFreeDiscount).coerceAtMost(subtotal)
    val remainingAfterFree = max(0.0, subtotal - freeDrinkDiscount)

    val validWheelPercent = CafeFormatters.effectiveDiscountPercent(userProfile, nowMs)
    val validReferralPercent = CafeFormatters.effectiveReferralDiscountPercent(userProfile)

    val appliedWheelPercent =
      if (remainingAfterFree > 0.0001 && applyWheelDiscount && validWheelPercent > 0L) {
        validWheelPercent
      } else {
        0L
      }
    val appliedReferralPercent =
      if (remainingAfterFree > 0.0001 && applyReferralDiscount && validReferralPercent > 0L) {
        validReferralPercent
      } else {
        0L
      }
    val combinedPercent = (appliedWheelPercent + appliedReferralPercent).coerceIn(0L, 100L)
    val percentDiscount =
      if (combinedPercent > 0L && remainingAfterFree > 0.0001) {
        remainingAfterFree * (combinedPercent.toDouble() / 100.0)
      } else {
        0.0
      }

    val totalDiscount = (freeDrinkDiscount + percentDiscount).coerceIn(0.0, subtotal)
    val totalAmount = max(0.0, subtotal - totalDiscount)
    return OrderPricingResult(
      subtotal = subtotal,
      freeDrinkDiscount = freeDrinkDiscount,
      loyaltyFreeDiscount = loyaltyFreeDiscount,
      wheelFreeDiscount = wheelFreeDiscount,
      remainingAfterFreeDrinks = remainingAfterFree,
      percentDiscount = percentDiscount,
      appliedWheelDiscountPercent = appliedWheelPercent,
      appliedReferralDiscountPercent = appliedReferralPercent,
      usedLoyaltyFreeDrink = usedLoyaltyFree,
      usedWheelFreeDrink = usedWheelFree,
      discountAmount = totalDiscount,
      totalAmount = totalAmount,
    )
  }
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

object CafeFormatters {
  const val TWENTY_FOUR_HOURS_MS: Long = 24L * 60L * 60L * 1000L

  private val orderDateFormatter =
    object : ThreadLocal<java.text.SimpleDateFormat>() {
      override fun initialValue(): java.text.SimpleDateFormat =
        java.text.SimpleDateFormat("d MMM yyyy • hh:mm a", Locale.forLanguageTag("ar"))
    }

  fun formatOrderDateTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "قيد التسجيل الآن"
    val formatter =
      orderDateFormatter.get()
        ?: java.text.SimpleDateFormat("d MMM yyyy • hh:mm a", Locale.forLanguageTag("ar"))
    return formatter.format(date)
  }

  fun resolveCurrencyLabel(currencyLabel: String): String =
    currencyLabel.trim().ifBlank { "ل.س" }

  fun formatPriceNumber(amount: Double): String {
    val rounded = amount.roundToLong()
    return if (abs(amount - rounded.toDouble()) < 0.005) {
      rounded.toString()
    } else {
      String.format(Locale.US, "%.2f", amount)
    }
  }

  fun formatPrice(amount: Double, currencyLabel: String): String =
    "${formatPriceNumber(amount)} ${resolveCurrencyLabel(currencyLabel)}"

  fun remainingSpinCooldownMs(
    lastSpinAt: Timestamp?,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    val lastMs = lastSpinAt?.toDate()?.time ?: return 0L
    val elapsed = nowMs - lastMs
    return (TWENTY_FOUR_HOURS_MS - elapsed).coerceAtLeast(0L)
  }

  fun isSpinAvailable(
    lastSpinAt: Timestamp?,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean = remainingSpinCooldownMs(lastSpinAt, nowMs) == 0L

  fun remainingDiscountExpiryMs(
    userProfile: UserProfile?,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    if (userProfile == null || userProfile.activeDiscountPercent <= 0L) return 0L
    val grantedAt = userProfile.discountGrantedAt ?: userProfile.lastSpinAt ?: return 0L
    val elapsed = nowMs - grantedAt.toDate().time
    return (TWENTY_FOUR_HOURS_MS - elapsed).coerceAtLeast(0L)
  }

  fun effectiveDiscountPercent(
    userProfile: UserProfile?,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    if (userProfile == null || userProfile.activeDiscountPercent <= 0L) return 0L
    return if (remainingDiscountExpiryMs(userProfile, nowMs) > 0L) {
      userProfile.activeDiscountPercent
    } else {
      0L
    }
  }

  fun isDiscountExpired(
    userProfile: UserProfile?,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (userProfile == null || userProfile.activeDiscountPercent <= 0L) return false
    return remainingDiscountExpiryMs(userProfile, nowMs) == 0L
  }

  fun effectiveReferralDiscountPercent(userProfile: UserProfile?): Long =
    userProfile?.referralDiscountPercent?.coerceIn(0L, 100L) ?: 0L

  fun formatRemainingDurationAr(ms: Long): String {
    if (ms <= 0L) return "الآن"
    val totalMinutes = ((ms + 59_999L) / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
      hours > 0L && minutes > 0L -> "$hours س و$minutes د"
      hours > 0L -> "$hours ساعة"
      else -> "$minutes دقيقة"
    }
  }
}

data class CustomerResetOptions(
  val resetDues: Boolean = true,
  val resetStatsAndBalances: Boolean = false,
  val resetLoyaltyCoupons: Boolean = false,
  val clearOrdersHistory: Boolean = false,
) {
  fun hasAnySelection(): Boolean =
    resetDues || resetStatsAndBalances || resetLoyaltyCoupons || clearOrdersHistory
}

data class CustomerResetSummary(
  val updatedCustomersCount: Int = 0,
  val updatedOrdersCount: Int = 0,
  val deletedOrdersCount: Int = 0,
  val updatedCouponsCount: Int = 0,
) {
  fun toArabicSummary(): String {
    val parts = buildList {
      if (updatedCustomersCount > 0) add("تم تحديث $updatedCustomersCount زبون")
      if (updatedCouponsCount > 0) add("تصفير $updatedCouponsCount بطاقة ولاء")
      if (updatedOrdersCount > 0) add("تسوية $updatedOrdersCount طلب آجل")
      if (deletedOrdersCount > 0) add("حذف $deletedOrdersCount طلب من السجل")
    }
    return if (parts.isEmpty()) "لم توجد سجلات بحاجة للتصفير" else parts.joinToString(" • ")
  }
}

object AdminCustomerResetLogic {
  const val MAX_USER_COUNTER: Long = 1_000_000L

  fun sanitizeOrderCount(raw: Long?): Long? =
    raw?.coerceIn(0L, MAX_USER_COUNTER)

  fun shouldUpdateOrdersToPaid(
    resetDues: Boolean,
    clearOrdersHistory: Boolean,
  ): Boolean = resetDues && !clearOrdersHistory

  fun buildUserResetScalarFields(
    resetDues: Boolean,
    resetStatsAndBalances: Boolean,
  ): Map<String, Any> {
    val map = linkedMapOf<String, Any>()
    if (resetDues) {
      map["outstandingDues"] = 0.0
      map["accountStatus"] = AccountStatus.CLEAR.name
    }
    if (resetStatsAndBalances) {
      map["balance"] = 0.0
      map["totalOrders"] = 0L
      map["completedOrders"] = 0L
      map["recentOrderIds"] = emptyList<String>()
      map["activeDiscountPercent"] = 0L
      map["referralDiscountPercent"] = 0L
      map["freeDrinkCredits"] = 0L
      map["spinCount"] = 0L
      map["lastFreeDrinkSpinCount"] = 0L
    }
    return map
  }

  fun buildLoyaltyCouponResetScalarFields(): Map<String, Any> =
    mapOf(
      "stampsCount" to 0L,
      "freeDrinksAvailable" to 0L,
      "totalRedeemed" to 0L,
      "lastStampedOrderId" to "",
    )
}

