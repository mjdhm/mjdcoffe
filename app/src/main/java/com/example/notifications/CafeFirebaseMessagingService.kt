package com.example.notifications

import android.util.Log
import com.example.R
import com.example.data.CafeRepository
import com.example.data.NotificationType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class CafeFirebaseMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val user = Firebase.auth.currentUser
    if (user == null || user.uid.isBlank()) {
      Log.d("CafeFCM", "Token refreshed while signed out; will sync after sign-in.")
      return
    }
    serviceScope.launch {
      runCatching {
        val db =
          FirebaseFirestore.getInstance(
            applicationContext.getString(R.string.firestore_database_id)
          )
        CafeRepository(db).updateFcmToken(token)
      }.onFailure { err ->
        Log.w("CafeFCM", "Failed to persist refreshed FCM token", err)
      }
    }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val data = message.data
    val type = data["type"].orEmpty()
    val orderId = data["orderId"].orEmpty()
    val title = data["title"] ?: message.notification?.title ?: getString(R.string.app_name)
    val body = data["body"] ?: message.notification?.body ?: "لديك تحديث جديد من المقهى."
    val isAdminAlert =
      data["isAdminAlert"]?.toBooleanStrictOrNull()
        ?: (type == NotificationType.NEW_ORDER.name || type == NotificationType.CUSTOMER_MESSAGE.name)

    val notificationId =
      if (orderId.isNotBlank()) "${type}_${orderId}".hashCode()
      else (message.messageId ?: "${title}_${body}").hashCode()

    CafeNotificationHelper.ensureChannels(applicationContext)
    val docId = data["notificationId"]?.takeIf { it.isNotBlank() } ?: message.messageId
    val uid = Firebase.auth.currentUser?.uid.orEmpty()
    if (!docId.isNullOrBlank() && uid.isNotBlank()) {
      CafeNotificationHelper.markNotifAlerted(applicationContext, uid, docId)
    }

    CafeNotificationHelper.postLocalAlert(
      context = applicationContext,
      notificationId = notificationId,
      title = title,
      body = body,
      isAdminAlert = isAdminAlert,
      orderId = orderId,
    )
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }
}
