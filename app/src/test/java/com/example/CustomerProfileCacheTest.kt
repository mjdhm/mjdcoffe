package com.example

import com.example.data.CachedCustomerRegistration
import com.example.data.CustomerProfileResolver
import com.example.data.UiState
import com.example.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerProfileCacheTest {

  private val sampleSaved =
    CachedCustomerRegistration(
      userId = "uid_123",
      fullName = "أحمد المحمد",
      phone = "0999888777",
      shopName = "متجر الياسمين",
      floor = "الثاني",
    )

  @Test
  fun loadingWithSavedProfileResolvesImmediatelyAsComplete() {
    val resolved = CustomerProfileResolver.resolve(UiState.Loading, sampleSaved)
    assertTrue(resolved is UiState.Success)
    val profile = (resolved as UiState.Success).data!!
    assertTrue(profile.isRegistrationComplete())
    assertEquals("أحمد المحمد", profile.fullName)
    assertEquals("متجر الياسمين", profile.shopName)
  }

  @Test
  fun errorWithSavedProfileFallsBackToSavedProfile() {
    val resolved = CustomerProfileResolver.resolve(UiState.Error("offline"), sampleSaved)
    assertTrue(resolved is UiState.Success)
    val profile = (resolved as UiState.Success).data!!
    assertTrue(profile.isRegistrationComplete())
    assertEquals("0999888777", profile.phone)
  }

  @Test
  fun incompleteRemoteProfileMergesWithSavedRegistrationWithoutLosingTotals() {
    val remoteIncomplete =
      UserProfile(
        id = "uid_123",
        userId = "uid_123",
        fullName = "زبون المقهى",
        phone = "",
        shopName = "",
        floor = "",
        totalOrders = 5L,
        outstandingDues = 250.0,
      )
    val resolved = CustomerProfileResolver.resolve(UiState.Success(remoteIncomplete), sampleSaved)
    val profile = (resolved as UiState.Success).data!!
    assertTrue(profile.isRegistrationComplete())
    assertEquals("أحمد المحمد", profile.fullName)
    assertEquals(5L, profile.totalOrders)
    assertEquals(250.0, profile.outstandingDues, 0.001)
    assertTrue(CustomerProfileResolver.needsRemoteSync(remoteIncomplete, sampleSaved))
  }

  @Test
  fun completeRemoteProfileDoesNotTriggerRemoteSync() {
    val remoteComplete =
      UserProfile(
        id = "uid_123",
        userId = "uid_123",
        fullName = "أحمد المحمد",
        phone = "0999888777",
        shopName = "متجر الياسمين",
        floor = "الثاني",
      )
    val resolved = CustomerProfileResolver.resolve(UiState.Success(remoteComplete), sampleSaved)
    assertEquals(remoteComplete, (resolved as UiState.Success).data)
    assertFalse(CustomerProfileResolver.needsRemoteSync(remoteComplete, sampleSaved))
  }

  @Test
  fun cachedRegistrationRoundTripsSpinAndRewardFieldsAndPreservesLastSpinAt() {
    val spinMs = 1_750_000_123_000L
    val discountMs = 1_750_000_123_000L
    val savedWithSpin =
      sampleSaved.copy(
        lastSpinAtMs = spinMs,
        spinCount = 4L,
        lastFreeDrinkSpinCount = 0L,
        freeDrinkCredits = 1L,
        activeDiscountPercent = 25L,
        discountGrantedAtMs = discountMs,
        referralDiscountPercent = 15L,
      )

    val restored = CachedCustomerRegistration.fromJsonString(savedWithSpin.toJsonString())
    assertEquals(spinMs, restored?.lastSpinAtMs)
    assertEquals(4L, restored?.spinCount)
    assertEquals(1L, restored?.freeDrinkCredits)
    assertEquals(25L, restored?.activeDiscountPercent)
    assertEquals(discountMs, restored?.discountGrantedAtMs)
    assertEquals(15L, restored?.referralDiscountPercent)

    val fromLoading = CustomerProfileResolver.resolve(UiState.Loading, restored) as UiState.Success
    assertEquals(spinMs, fromLoading.data?.lastSpinAt?.toDate()?.time)
    assertEquals(25L, fromLoading.data?.activeDiscountPercent)

    val fromError = CustomerProfileResolver.resolve(UiState.Error("offline"), restored) as UiState.Success
    assertEquals(spinMs, fromError.data?.lastSpinAt?.toDate()?.time)

    val remoteMissingSpin =
      UserProfile(
        id = "uid_123",
        userId = "uid_123",
        fullName = "أحمد المحمد",
        phone = "0999888777",
        shopName = "متجر الياسمين",
        floor = "الثاني",
        lastSpinAt = null,
        spinCount = 2L,
      )
    val resolvedMissingSpin =
      CustomerProfileResolver.resolve(UiState.Success(remoteMissingSpin), restored) as UiState.Success
    assertEquals(spinMs, resolvedMissingSpin.data?.lastSpinAt?.toDate()?.time)
    assertEquals(4L, resolvedMissingSpin.data?.spinCount)
  }

  @Test
  fun deletedCustomerResetPreservesRegistrationInfoAndClearsServerRewards() {
    val withRewards =
      sampleSaved.copy(
        customFieldValues = mapOf("ملاحظة" to "باب خلفي"),
        avatarImageUrl = "https://example.com/avatar.png",
        referralCode = "MAJD123",
        referredByCode = "FRIEND99",
        referredByUserId = "uid_friend",
        lastSpinAtMs = 1_750_000_123_000L,
        spinCount = 10L,
        lastFreeDrinkSpinCount = 10L,
        freeDrinkCredits = 2L,
        activeDiscountPercent = 30L,
        discountGrantedAtMs = 1_750_000_123_000L,
        referralDiscountPercent = 15L,
      )

    val reset = withRewards.withoutRemoteAccountState()
    assertTrue(reset.isComplete())
    assertEquals("أحمد المحمد", reset.fullName)
    assertEquals("0999888777", reset.phone)
    assertEquals("متجر الياسمين", reset.shopName)
    assertEquals("الثاني", reset.floor)
    assertEquals("https://example.com/avatar.png", reset.avatarImageUrl)
    assertEquals(mapOf("ملاحظة" to "باب خلفي"), reset.customFieldValues)

    assertEquals(0L, reset.freeDrinkCredits)
    assertEquals(0L, reset.activeDiscountPercent)
    assertEquals(0L, reset.discountGrantedAtMs)
    assertEquals(0L, reset.referralDiscountPercent)
    assertEquals(0L, reset.lastSpinAtMs)
    assertEquals(0L, reset.spinCount)
    assertEquals(0L, reset.lastFreeDrinkSpinCount)
    assertEquals("", reset.referralCode)
    assertEquals("", reset.referredByCode)
    assertEquals("", reset.referredByUserId)

    assertTrue(CustomerProfileResolver.needsRemoteSync(null, reset))
    val resolvedWhenDeleted = CustomerProfileResolver.resolve(UiState.Success(null), reset) as UiState.Success
    assertEquals("أحمد المحمد", resolvedWhenDeleted.data?.fullName)
    assertEquals(0L, resolvedWhenDeleted.data?.freeDrinkCredits)
    assertEquals(0L, resolvedWhenDeleted.data?.activeDiscountPercent)
  }
}
