package com.example.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AdminEmailLogic
import com.example.data.CafeNotification
import com.example.data.CustomerProfileCache
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Play-compliant Foreground Service (dataSync) that keeps a lightweight Firestore listener
 * active for cafe admins so incoming orders, cancellations, and customer messages trigger
 * immediate system alerts even when the app UI is closed or swiped from recents.
 */
class AdminOrderListenerService : Service() {

  private var listenerRegistration: ListenerRegistration? = null
  private var serviceStartedAtMs: Long = 0L
  private var initialSnapshotHandled: Boolean = false
  private val sessionAlertedIds = mutableSetOf<String>()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    CafeNotificationHelper.ensureChannels(applicationContext)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP_SERVICE) {
      CafeNotificationHelper.setAdminRealtimeServiceEnabled(applicationContext, false)
      stopSelf()
      return START_NOT_STICKY
    }

    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val uid = user?.uid.orEmpty()
    val isAdmin =
      user != null &&
        user.isEmailVerified &&
        (CustomerProfileCache(applicationContext).isCachedAdmin(uid) ||
          AdminEmailLogic.isProtectedPrimary(user.email.orEmpty()))

    val canRunForeground =
      isAdmin &&
        CafeNotificationHelper.isAdminRealtimeServiceEnabled(applicationContext) &&
        CafeNotificationHelper.hasRuntimeNotificationPermission(applicationContext)

    if (!canRunForeground) {
      stopSelf()
      return START_NOT_STICKY
    }

    val startedForeground = enterForegroundMode()
    if (!startedForeground) {
      stopSelf()
      return START_NOT_STICKY
    }

    _isRunning.value = true
    attachAdminListener(uid)
    return START_STICKY
  }

  private fun enterForegroundMode(): Boolean {
    CafeNotificationHelper.ensureChannels(applicationContext)
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(CafeNotificationHelper.EXTRA_IS_ADMIN_ALERT, true)
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        this,
        SERVICE_OPEN_REQUEST_CODE,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent =
      Intent(this, AdminOrderListenerService::class.java).apply {
        action = ACTION_STOP_SERVICE
      }
    val stopPendingIntent =
      PendingIntent.getService(
        this,
        SERVICE_STOP_REQUEST_CODE,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(this, CafeNotificationHelper.CHANNEL_ADMIN_SERVICE)
        .setSmallIcon(R.drawable.ic_notification_coffee)
        .setContentTitle("استقبال طلبات المقهى مفعّل")
        .setContentText("يصلك إشعار فوري عند وصول أي طلب أو رسالة حتى عند إغلاق التطبيق.")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(openPendingIntent)
        .addAction(0, "إيقاف مؤقت", stopPendingIntent)
        .build()

    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
          SERVICE_NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
      } else {
        startForeground(SERVICE_NOTIFICATION_ID, notification)
      }
      true
    }.onFailure { err ->
      Log.w(TAG, "Unable to enter foreground mode", err)
    }.getOrDefault(false)
  }

  private fun attachAdminListener(uid: String) {
    if (listenerRegistration != null) return
    serviceStartedAtMs = System.currentTimeMillis()
    initialSnapshotHandled = false

    runCatching {
      val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
      listenerRegistration =
        db.collection("Notifications")
          .whereEqualTo("recipientId", "ADMIN")
          .addSnapshotListener { snapshot, error ->
            if (error != null) {
              Log.w(TAG, "Admin background listener error", error)
              return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            val notifs =
              snapshot
                .toObjects(
                  CafeNotification::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            val allIds = notifs.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }
            val knownPersisted =
              allIds.filterTo(mutableSetOf()) { id ->
                CafeNotificationHelper.wasNotifAlerted(applicationContext, uid, id)
              }
            val alreadyAlerted = sessionAlertedIds + knownPersisted

            val isInitial = !initialSnapshotHandled
            val toAlert =
              BackgroundNotificationSelectionLogic.selectRealtimeServiceAlerts(
                notifications = notifs,
                seenOrAlertedIds = alreadyAlerted,
                serviceStartedAtMs = serviceStartedAtMs,
                isInitialSnapshot = isInitial,
              )
            initialSnapshotHandled = true

            if (allIds.isNotEmpty()) {
              sessionAlertedIds.addAll(allIds)
              CafeNotificationHelper.markNotifsAlerted(applicationContext, uid, allIds)
            }

            toAlert.forEach { notif ->
              CafeNotificationHelper.postLocalAlert(
                context = applicationContext,
                notificationId = notif.id.hashCode(),
                title = notif.title,
                body = notif.body,
                isAdminAlert = true,
                orderId = notif.orderId,
              )
            }
          }
    }.onFailure { err ->
      Log.w(TAG, "Failed to attach admin background listener", err)
      stopSelf()
    }
  }

  override fun onDestroy() {
    listenerRegistration?.remove()
    listenerRegistration = null
    _isRunning.value = false
    super.onDestroy()
  }

  companion object {
    private const val TAG = "AdminOrderSvc"
    private const val SERVICE_NOTIFICATION_ID = 9401
    private const val SERVICE_OPEN_REQUEST_CODE = 9402
    private const val SERVICE_STOP_REQUEST_CODE = 9403
    const val ACTION_START_SERVICE = "com.example.notifications.ACTION_START_ADMIN_LISTENER"
    const val ACTION_STOP_SERVICE = "com.example.notifications.ACTION_STOP_ADMIN_LISTENER"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      val appCtx = context.applicationContext
      val intent = Intent(appCtx, AdminOrderListenerService::class.java).apply {
        action = ACTION_START_SERVICE
      }
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          appCtx.startForegroundService(intent)
        } else {
          appCtx.startService(intent)
        }
      }.onFailure { err ->
        Log.w(TAG, "Could not start AdminOrderListenerService", err)
      }
    }

    fun stop(context: Context) {
      val appCtx = context.applicationContext
      runCatching {
        appCtx.stopService(Intent(appCtx, AdminOrderListenerService::class.java))
      }
    }
  }
}
