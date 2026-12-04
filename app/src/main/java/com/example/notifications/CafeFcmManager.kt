package com.example.notifications

import android.util.Log
import com.example.data.CafeRepository
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

object CafeFcmManager {
  const val TOPIC_ADMIN_ORDERS = "admin_orders"
  const val TOPIC_CUSTOMER_BROADCASTS = "customer_broadcasts"

  suspend fun syncFcmRegistration(
    repository: CafeRepository,
    isAdminUser: Boolean,
  ) {
    try {
      val token = Firebase.messaging.token.await()
      if (token.isNotBlank()) {
        repository.updateFcmToken(token)
      }
      Firebase.messaging.subscribeToTopic(TOPIC_CUSTOMER_BROADCASTS).await()
      if (isAdminUser) {
        Firebase.messaging.subscribeToTopic(TOPIC_ADMIN_ORDERS).await()
      } else {
        Firebase.messaging.unsubscribeFromTopic(TOPIC_ADMIN_ORDERS).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w("CafeFCM", "FCM registration skipped or unavailable on this device", e)
    }
  }
}
