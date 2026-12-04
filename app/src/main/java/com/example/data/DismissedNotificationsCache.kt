package com.example.data

import android.content.Context
import android.content.SharedPreferences

object DismissedNotificationsFilter {
  fun filterVisible(
    notifications: List<CafeNotification>,
    dismissedIds: Set<String>,
  ): List<CafeNotification> =
    if (dismissedIds.isEmpty()) notifications
    else notifications.filterNot { it.id in dismissedIds }
}

object NotificationRetentionFilter {
  fun isWithinRetentionWindow(
    notif: CafeNotification,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val createdMs = notif.createdAt?.toDate()?.time ?: return true
    return (nowMs - createdMs) < CafeFormatters.TWENTY_FOUR_HOURS_MS
  }

  fun filterActiveCustomerNotifications(
    notifications: List<CafeNotification>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<CafeNotification> =
    notifications.filter { notif -> isWithinRetentionWindow(notif, nowMs) }
}

class DismissedNotificationsCache(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(userId: String): Set<String> {
    if (userId.isBlank()) return emptySet()
    val stored = prefs.getStringSet(keyForUser(userId), null) ?: return emptySet()
    return stored.filter { it.isNotBlank() }.toSet()
  }

  fun addDismissed(userId: String, ids: Collection<String>): Set<String> {
    if (userId.isBlank()) return emptySet()
    val updated = load(userId).toMutableSet().apply {
      ids.filter { it.isNotBlank() }.forEach { add(it) }
    }
    prefs.edit().putStringSet(keyForUser(userId), updated).apply()
    return updated
  }

  fun hasPromptedNotificationsOnLogin(userId: String): Boolean {
    if (userId.isBlank()) return true
    return prefs.getBoolean(promptKey(userId), false)
  }

  fun markPromptedNotificationsOnLogin(userId: String) {
    if (userId.isBlank()) return
    prefs.edit().putBoolean(promptKey(userId), true).apply()
  }

  private companion object {
    const val PREFS_NAME = "roast_order_notifications_prefs"
    fun keyForUser(userId: String): String = "dismissed_$userId"
    fun promptKey(userId: String): String = "auto_prompted_$userId"
  }
}
