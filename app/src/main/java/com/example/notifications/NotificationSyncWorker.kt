package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.AdminEmailLogic
import com.example.data.CafeNotification
import com.example.data.CustomerProfileCache
import com.example.data.NotificationRetentionFilter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class NotificationSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val user = Firebase.auth.currentUser ?: return Result.success()
    val uid = user.uid
    if (uid.isBlank()) return Result.success()

    val isAdminUser =
      user.isEmailVerified &&
        (CustomerProfileCache(applicationContext).isCachedAdmin(uid) ||
          AdminEmailLogic.isProtectedPrimary(user.email.orEmpty()))

    val canAlertCustomer = CafeNotificationHelper.canPostToChannel(applicationContext, isAdminAlert = false)
    val canAlertAdmin =
      isAdminUser && CafeNotificationHelper.canPostToChannel(applicationContext, isAdminAlert = true)

    if (!canAlertCustomer && !canAlertAdmin) {
      return Result.success()
    }

    if (isAdminUser) {
      CafeNotificationHelper.startAdminListenerServiceIfEligible(applicationContext, isAdminUser = true)
    }

    return try {
      val db =
        FirebaseFirestore.getInstance(
          applicationContext.getString(R.string.firestore_database_id)
        )
      val nowMs = System.currentTimeMillis()
      val collected = linkedMapOf<String, Pair<CafeNotification, Boolean>>()

      if (canAlertCustomer && !isAdminUser) {
        val personalSnap =
          db.collection("Notifications")
            .whereEqualTo("recipientId", uid)
            .get()
            .await()
        personalSnap
          .toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .forEach { notif ->
            if (notif.id.isNotBlank() && NotificationRetentionFilter.isWithinRetentionWindow(notif, nowMs)) {
              collected[notif.id] = notif to false
            }
          }

        val broadcastSnap =
          db.collection("Notifications")
            .whereEqualTo("recipientId", "ALL")
            .get()
            .await()
        broadcastSnap
          .toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .forEach { notif ->
            if (notif.id.isNotBlank() && NotificationRetentionFilter.isWithinRetentionWindow(notif, nowMs)) {
              collected[notif.id] = notif to false
            }
          }
      }

      if (canAlertAdmin) {
        val adminSnap =
          db.collection("Notifications")
            .whereEqualTo("recipientId", "ADMIN")
            .get()
            .await()
        adminSnap
          .toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .forEach { notif ->
            if (notif.id.isNotBlank()) {
              collected[notif.id] = notif to true
            }
          }
      }

      val unalertedCandidates =
        collected.keys.filterTo(mutableSetOf()) { id ->
          !CafeNotificationHelper.wasNotifAlerted(applicationContext, uid, id)
        }
      val alreadyAlerted = collected.keys - unalertedCandidates

      val toAlert =
        BackgroundNotificationSelectionLogic.selectWorkerNotificationsToAlert(
          items = collected.values,
          alreadyAlertedIds = alreadyAlerted,
          nowMs = nowMs,
          maxPerBatch = 5,
        )

      toAlert.forEach { (notif, isAdminAlert) ->
        CafeNotificationHelper.postLocalAlert(
          context = applicationContext,
          notificationId = notif.id.hashCode(),
          title = notif.title,
          body = notif.body,
          isAdminAlert = isAdminAlert,
          orderId = notif.orderId,
        )
        CafeNotificationHelper.markNotifAlerted(applicationContext, uid, notif.id)
      }

      Result.success()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w("NotifSyncWorker", "Background notification sync skipped", e)
      Result.retry()
    }
  }
}
