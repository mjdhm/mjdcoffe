package com.example.notifications

import com.example.data.CafeNotification
import com.example.data.NotificationRetentionFilter

object NotificationChannelHealthLogic {
  fun isTargetChannelEnabled(
    isAdminAlert: Boolean,
    customerChannelEnabled: Boolean,
    adminChannelEnabled: Boolean,
  ): Boolean = if (isAdminAlert) adminChannelEnabled else customerChannelEnabled

  fun isHealthChannelOk(
    isAdminUser: Boolean,
    customerChannelEnabled: Boolean,
    adminChannelEnabled: Boolean,
  ): Boolean = if (isAdminUser) adminChannelEnabled else customerChannelEnabled
}

object BackgroundNotificationSelectionLogic {
  private const val INITIAL_ATTACH_RECENT_WINDOW_MS = 180_000L

  fun selectWorkerNotificationsToAlert(
    items: Collection<Pair<CafeNotification, Boolean>>,
    alreadyAlertedIds: Set<String>,
    nowMs: Long,
    maxPerBatch: Int = 5,
  ): List<Pair<CafeNotification, Boolean>> {
    return items
      .asSequence()
      .filter { (notif, isAdminAlert) ->
        notif.id.isNotBlank() &&
          !notif.read &&
          notif.id !in alreadyAlertedIds &&
          (isAdminAlert || NotificationRetentionFilter.isWithinRetentionWindow(notif, nowMs))
      }
      .sortedByDescending { (notif, _) ->
        notif.createdAt?.toDate()?.time ?: Long.MAX_VALUE
      }
      .take(maxPerBatch)
      .toList()
  }

  fun selectRealtimeServiceAlerts(
    notifications: List<CafeNotification>,
    seenOrAlertedIds: Set<String>,
    serviceStartedAtMs: Long,
    isInitialSnapshot: Boolean,
    nowMs: Long = System.currentTimeMillis(),
  ): List<CafeNotification> {
    val unalertedUnread =
      notifications.filter { notif ->
        notif.id.isNotBlank() && !notif.read && notif.id !in seenOrAlertedIds
      }
    if (!isInitialSnapshot) {
      return unalertedUnread.sortedBy { it.createdAt?.toDate()?.time ?: nowMs }
    }
    // On first attach, only alert very fresh notifications created right around service startup
    // so existing backlog from earlier hours doesn't re-ring every time the service restarts.
    val thresholdMs = serviceStartedAtMs - INITIAL_ATTACH_RECENT_WINDOW_MS
    return unalertedUnread
      .filter { notif ->
        val createdMs = notif.createdAt?.toDate()?.time ?: nowMs
        createdMs >= thresholdMs
      }
      .sortedBy { it.createdAt?.toDate()?.time ?: nowMs }
  }
}
