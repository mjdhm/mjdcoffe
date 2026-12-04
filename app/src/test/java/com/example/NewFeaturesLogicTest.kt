package com.example

import com.example.data.CachedCustomerRegistration
import com.example.data.CafeConfig
import com.example.data.CafeConfigCache
import com.example.data.CafeOrder
import com.example.data.OrderNotificationPolicy
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.StartCustomField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesLogicTest {

  @Test
  fun orderNotificationPolicy_notifiesOnlyWhenTransitioningToDelivered() {
    assertFalse(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CONFIRMED,
      )
    )
    assertFalse(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.CONFIRMED,
        newStatus = OrderStatus.PREPARING,
      )
    )
    assertFalse(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.PREPARING,
        newStatus = OrderStatus.READY,
      )
    )
    assertFalse(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.CANCELLED,
      )
    )
    assertFalse(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.COMPLETED,
        newStatus = OrderStatus.COMPLETED,
      )
    )
    assertTrue(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.READY,
        newStatus = OrderStatus.COMPLETED,
      )
    )
    assertTrue(
      OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(
        previousStatus = OrderStatus.PENDING,
        newStatus = OrderStatus.COMPLETED,
      )
    )
  }

  @Test
  fun cafeOrder_defaultsToOnTabPayLater() {
    val order = CafeOrder(userId = "u1", customerName = "علي")
    assertEquals(PaymentStatus.ON_TAB.name, order.paymentStatus)
    assertEquals(PaymentStatus.ON_TAB, PaymentStatus.fromRaw(null))
  }

  @Test
  fun cafeConfigCache_roundTripsEditableFieldsImagesAndAbout() {
    val original =
      CafeConfig(
        cafeName = "مقهى الذوق",
        startHeroImageKey = "https://example.com/start.jpg",
        bannerImageKey = "https://example.com/banner.jpg",
        signatureImageKey = "preset:signature",
        startBadgeText = "أهلاً بكم",
        startTitle = "مرحباً في المقهى",
        startSubtitle = "اطلب الآن بسرعة",
        startCardTitle = "دخول فوري",
        startCardSubtitle = "مخصص لمتاجر المجمع",
        startHighlights = listOf("ميزة ١", "ميزة ٢"),
        startCustomFields =
          listOf(
            StartCustomField(id = "hours", label = "الدوام", value = "9 صباحاً - 9 مساءً", inputRequiredForCustomer = false),
            StartCustomField(id = "office_ext", label = "تحويلة المكتب", value = "مثال: 104", inputRequiredForCustomer = true),
          ),
        aboutTitle = "عن المقهى",
        aboutBody = "قهوة محمصة طازجة يومياً",
        copyrightText = "© 2026 Roast & Order",
      )

    val json = CafeConfigCache.serialize(original)
    val decoded = CafeConfigCache.deserialize(json)

    assertNotNull(decoded)
    assertEquals(original.cafeName, decoded!!.cafeName)
    assertEquals(original.startHeroImageKey, decoded.startHeroImageKey)
    assertEquals(original.bannerImageKey, decoded.bannerImageKey)
    assertEquals(original.signatureImageKey, decoded.signatureImageKey)
    assertEquals(original.startTitle, decoded.startTitle)
    assertEquals(original.startHighlights, decoded.startHighlights)
    assertEquals(2, decoded.startCustomFields.size)
    assertEquals("الدوام", decoded.startCustomFields[0].label)
    assertTrue(decoded.startCustomFields[1].inputRequiredForCustomer)
    assertEquals(original.aboutTitle, decoded.aboutTitle)
    assertEquals(original.aboutBody, decoded.aboutBody)
    assertEquals(original.copyrightText, decoded.copyrightText)
  }

  @Test
  fun customerRegistrationCache_preservesCustomFieldValues() {
    val reg =
      CachedCustomerRegistration(
        userId = "user123",
        fullName = "أحمد",
        phone = "0999888777",
        shopName = "متجر النور",
        floor = "الأول",
        customFieldValues = mapOf("office_ext" to "204"),
      )
    val decoded = CachedCustomerRegistration.fromJsonString(reg.toJsonString())
    assertNotNull(decoded)
    assertEquals("204", decoded!!.customFieldValues["office_ext"])
  }
}
