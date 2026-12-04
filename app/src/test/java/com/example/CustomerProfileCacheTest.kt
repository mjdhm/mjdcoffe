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
}
