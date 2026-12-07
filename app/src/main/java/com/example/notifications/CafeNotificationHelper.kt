package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationHealthStatus(
  val hasRuntimePermission: Boolean,
  val systemNotificationsEnabled: Boolean,
  val channelEnabled: Boolean,
) {
  val isFullyEnabled: Boolean
    get() = hasRuntimePermission && systemNotificationsEnabled && channelEnabled
}

object CafeNotificationHelper {
  const val CHANNEL_ADMIN_ORDERS = "cafe_orders_admin"
  const val CHANNEL_CUSTOMER_UPDATES = "cafe_updates_customer"
  const val CHANNEL_ADMIN_SERVICE = "cafe_admin_service"
  const val EXTRA_ORDER_ID = "extra_order_id"
  const val EXTRA_IS_ADMIN_ALERT = "extra_is_admin_alert"

  private const val SYNC_WORK_NAME = "cafe_notif_periodic_sync"
  private const val PREFS_SYNC = "roast_order_notif_sync_prefs"
  private const val KEY_ADMIN_REALTIME_SERVICE_ENABLED = "admin_realtime_service_enabled"
  private const val MAX_ALERTED_IDS_STORED = 300

  private val _adminRealtimeEnabledFlow = MutableStateFlow<Boolean?>(null)
  @Volatile private var channelsEnsured = false

  fun adminRealtimeSettingFlow(context: Context): StateFlow<Boolean> {
    if (_adminRealtimeEnabledFlow.value == null) {
      _adminRealtimeEnabledFlow.value = isAdminRealtimeServiceEnabled(context)
    }
    @Suppress("UNCHECKED_CAST")
    return _adminRealtimeEnabledFlow as StateFlow<Boolean>
  }

  fun ensureChannels(context: Context) {
    if (channelsEnsured) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager =
        context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
          ?: return
      val adminChannel =
        NotificationChannel(
            CHANNEL_ADMIN_ORDERS,
            "طلبات المقهى الجديدة (الإدارة)",
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = "تنبيهات فورية عند إرسال الزبائن طلبات أو رسائل جديدة"
            enableVibration(true)
            enableLights(true)
          }
      val customerChannel =
        NotificationChannel(
            CHANNEL_CUSTOMER_UPDATES,
            "تحديثات الطلبات والمقهى",
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = "تحديثات حالة الطلب وتسوية الحساب وعروض المقهى"
            enableVibration(true)
            enableLights(true)
          }
      val serviceChannel =
        NotificationChannel(
            CHANNEL_ADMIN_SERVICE,
            "خدمة استقبال طلبات المقهى في الخلفية",
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = "إشعار دائم يضمن وصول طلبات الزبائن للمشرف فوراً حتى عند إغلاق التطبيق"
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
          }
      manager.createNotificationChannel(adminChannel)
      manager.createNotificationChannel(customerChannel)
      manager.createNotificationChannel(serviceChannel)
    }
    channelsEnsured = true
  }

  fun hasRuntimeNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun getNotificationStatus(
    context: Context,
    isAdminUser: Boolean = false,
  ): NotificationHealthStatus {
    ensureChannels(context)
    val runtimeGranted = hasRuntimeNotificationPermission(context)
    val systemEnabled =
      runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        .getOrDefault(true)
    val (customerOk, adminOk) = checkChannelStates(context)
    val channelEnabled =
      NotificationChannelHealthLogic.isHealthChannelOk(
        isAdminUser = isAdminUser,
        customerChannelEnabled = customerOk,
        adminChannelEnabled = adminOk,
      )
    return NotificationHealthStatus(
      hasRuntimePermission = runtimeGranted,
      systemNotificationsEnabled = systemEnabled,
      channelEnabled = channelEnabled,
    )
  }

  private fun checkChannelStates(context: Context): Pair<Boolean, Boolean> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true to true
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return true to true
    val customerOk =
      manager.getNotificationChannel(CHANNEL_CUSTOMER_UPDATES)?.importance !=
        NotificationManager.IMPORTANCE_NONE
    val adminOk =
      manager.getNotificationChannel(CHANNEL_ADMIN_ORDERS)?.importance !=
        NotificationManager.IMPORTANCE_NONE
    return customerOk to adminOk
  }

  fun hasNotificationPermission(context: Context, isAdminUser: Boolean = false): Boolean =
    getNotificationStatus(context, isAdminUser).isFullyEnabled

  fun canPostToChannel(context: Context, isAdminAlert: Boolean): Boolean {
    ensureChannels(context)
    if (!hasRuntimeNotificationPermission(context)) return false
    val systemEnabled =
      runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
        .getOrDefault(true)
    if (!systemEnabled) return false
    val (customerOk, adminOk) = checkChannelStates(context)
    return NotificationChannelHealthLogic.isTargetChannelEnabled(
      isAdminAlert = isAdminAlert,
      customerChannelEnabled = customerOk,
      adminChannelEnabled = adminOk,
    )
  }

  fun isAdminRealtimeServiceEnabled(context: Context): Boolean {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
    val value = prefs.getBoolean(KEY_ADMIN_REALTIME_SERVICE_ENABLED, true)
    if (_adminRealtimeEnabledFlow.value != value) {
      _adminRealtimeEnabledFlow.value = value
    }
    return value
  }

  fun setAdminRealtimeServiceEnabled(context: Context, enabled: Boolean) {
    val appCtx = context.applicationContext
    appCtx
      .getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_ADMIN_REALTIME_SERVICE_ENABLED, enabled)
      .apply()
    _adminRealtimeEnabledFlow.value = enabled
    if (enabled) {
      startAdminListenerServiceIfEligible(appCtx, isAdminUser = true)
    } else {
      stopAdminListenerService(appCtx)
    }
  }

  fun startAdminListenerServiceIfEligible(context: Context, isAdminUser: Boolean) {
    val appCtx = context.applicationContext
    if (!isAdminUser) {
      stopAdminListenerService(appCtx)
      return
    }
    if (!isAdminRealtimeServiceEnabled(appCtx)) {
      stopAdminListenerService(appCtx)
      return
    }
    if (!hasRuntimeNotificationPermission(appCtx)) return
    ensureChannels(appCtx)
    AdminOrderListenerService.start(appCtx)
  }

  fun stopAdminListenerService(context: Context) {
    AdminOrderListenerService.stop(context.applicationContext)
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
      ?: return true
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
  }

  fun openBatteryOptimizationSettings(context: Context) {
    val intent =
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }.onFailure {
      val fallback =
        Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          android.net.Uri.fromParts("package", context.packageName, null),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      runCatching { context.startActivity(fallback) }
    }
  }

  fun markNotifAlerted(context: Context, userId: String, notifId: String) {
    if (userId.isBlank() || notifId.isBlank()) return
    markNotifsAlerted(context, userId, listOf(notifId))
  }

  fun markNotifsAlerted(context: Context, userId: String, notifIds: Collection<String>) {
    if (userId.isBlank() || notifIds.isEmpty()) return
    val prefs = context.applicationContext.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
    val key = "alerted_${userId}"
    val existing =
      prefs.getString(key, "").orEmpty()
        .split('\n')
        .filter { it.isNotBlank() }
        .toMutableList()
    val existingSet = existing.toHashSet()
    var changed = false
    for (id in notifIds) {
      if (id.isNotBlank() && existingSet.add(id)) {
        existing.add(id)
        changed = true
      }
    }
    if (changed) {
      val trimmed =
        if (existing.size > MAX_ALERTED_IDS_STORED) {
          existing.takeLast(MAX_ALERTED_IDS_STORED)
        } else {
          existing
        }
      prefs.edit().putString(key, trimmed.joinToString("\n")).apply()
    }
  }

  fun wasNotifAlerted(context: Context, userId: String, notifId: String): Boolean {
    if (userId.isBlank() || notifId.isBlank()) return false
    val prefs = context.applicationContext.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
    val raw = prefs.getString("alerted_${userId}", "").orEmpty()
    if (raw.isBlank()) return false
    return raw.lineSequence().any { it == notifId }
  }

  fun scheduleBackgroundSync(context: Context) {
    runCatching {
      val appContext = context.applicationContext
      ensureChannels(appContext)
      val constraints =
        Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()
      val request =
        PeriodicWorkRequestBuilder<NotificationSyncWorker>(15, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()
      WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
        SYNC_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        request,
      )
    }
  }

  fun triggerImmediateSync(context: Context) {
    runCatching {
      val appContext = context.applicationContext
      ensureChannels(appContext)
      val constraints =
        Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()
      val request =
        OneTimeWorkRequestBuilder<NotificationSyncWorker>()
          .setConstraints(constraints)
          .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
          .build()
      WorkManager.getInstance(appContext).enqueue(request)
    }
  }

  fun cancelBackgroundSync(context: Context) {
    runCatching {
      WorkManager.getInstance(context.applicationContext).cancelUniqueWork(SYNC_WORK_NAME)
    }
  }

  fun postLocalAlert(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
    isAdminAlert: Boolean,
    orderId: String = "",
  ) {
    if (!canPostToChannel(context, isAdminAlert)) return
    ensureChannels(context)
    val channelId = if (isAdminAlert) CHANNEL_ADMIN_ORDERS else CHANNEL_CUSTOMER_UPDATES

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (orderId.isNotBlank()) putExtra(EXTRA_ORDER_ID, orderId)
        putExtra(EXTRA_IS_ADMIN_ALERT, isAdminAlert)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification_coffee)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setDefaults(NotificationCompat.DEFAULT_ALL)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()
    runCatching {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
  }
}
