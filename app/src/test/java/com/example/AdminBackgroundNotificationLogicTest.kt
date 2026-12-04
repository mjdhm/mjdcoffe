package com.example

import com.example.data.CafeNotification
import com.example.data.NotificationType
import com.example.notifications.BackgroundNotificationSelectionLogic
import com.example.notifications.NotificationChannelHealthLogic
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminBackgroundNotificationLogicTest {

  @Test
  fun targetChannelCheck_ignoresUnrelatedChannel() {
    // Even if customer channel is muted, admin alert channel MUST still be allowed
    assertTrue(
      NotificationChannelHealthLogic.isTargetChannelEnabled(
        isAdminAlert = true,
        customerChannelEnabled = false,
        adminChannelEnabled = true,
      )
    )
    // And if admin channel is muted, admin alerts must be blocked
    assertFalse(
      NotificationChannelHealthLogic.isTargetChannelEnabled(
        isAdminAlert = true,
        customerChannelEnabled = true,
        adminChannelEnabled = false,
      )
    )
    // Customer alerts depend only on customer channel
    assertTrue(
      NotificationChannelHealthLogic.isTargetChannelEnabled(
        isAdminAlert = false,
        customerChannelEnabled = true,
        adminChannelEnabled = false,
      )
    )
  }

  @Test
  fun adminHealthCheck_checksAdminChannelSpecifically() {
    assertTrue(
      NotificationChannelHealthLogic.isHealthChannelOk(
        isAdminUser = true,
        customerChannelEnabled = false,
        adminChannelEnabled = true,
      )
    )
    assertFalse(
      NotificationChannelHealthLogic.isHealthChannelOk(
        isAdminUser = true,
        customerChannelEnabled = true,
        adminChannelEnabled = false,
      )
    )
  }

  @Test
  fun workerSelection_prioritizesNewestUnreadAdminAlertsAndRespectsAlreadyAlerted() {
    val nowMs = 1_700_000_000_000L
    val oldNotif =
      CafeNotification(
        id = "n_old",
        recipientId = "ADMIN",
        title = "طلب قديم",
        type = NotificationType.NEW_ORDER.name,
        read = false,
        createdAt = Timestamp((nowMs - 3_600_000L) / 1000L, 0),
      )
    val newerNotif =
      CafeNotification(
        id = "n_new",
        recipientId = "ADMIN",
        title = "طلب جديد جداً",
        type = NotificationType.NEW_ORDER.name,
        read = false,
        createdAt = Timestamp((nowMs - 5_000L) / 1000L, 0),
      )
    val alreadyAlerted =
      CafeNotification(
        id = "n_done",
        recipientId = "ADMIN",
        title = "مُنبه مسبقاً",
        type = NotificationType.NEW_ORDER.name,
        read = false,
        createdAt = Timestamp((nowMs - 2_000L) / 1000L, 0),
      )
    val readNotif =
      CafeNotification(
        id = "n_read",
        recipientId = "ADMIN",
        title = "مقروء",
        type = NotificationType.NEW_ORDER.name,
        read = true,
        createdAt = Timestamp((nowMs - 1_000L) / 1000L, 0),
      )

    val selected =
      BackgroundNotificationSelectionLogic.selectWorkerNotificationsToAlert(
        items = listOf(oldNotif to true, newerNotif to true, alreadyAlerted to true, readNotif to true),
        alreadyAlertedIds = setOf("n_done"),
        nowMs = nowMs,
        maxPerBatch = 1,
      )

    assertEquals(1, selected.size)
    assertEquals("n_new", selected.first().first.id)
  }

  @Test
  fun realtimeService_suppressesOldBacklogOnInitialSnapshotButAlertsFreshAndSubsequent() {
    val startMs = 1_700_000_000_000L
    val yesterday =
      CafeNotification(
        id = "old_1",
        recipientId = "ADMIN",
        title = "طلب الأمس",
        read = false,
        createdAt = Timestamp((startMs - 86_400_000L) / 1000L, 0),
      )
    val justArrivedBeforeAttach =
      CafeNotification(
        id = "fresh_1",
        recipientId = "ADMIN",
        title = "طلب قبل لحظات",
        read = false,
        createdAt = Timestamp((startMs - 20_000L) / 1000L, 0),
      )

    val initialAlerts =
      BackgroundNotificationSelectionLogic.selectRealtimeServiceAlerts(
        notifications = listOf(yesterday, justArrivedBeforeAttach),
        seenOrAlertedIds = emptySet(),
        serviceStartedAtMs = startMs,
        isInitialSnapshot = true,
        nowMs = startMs,
      )
    assertEquals(listOf("fresh_1"), initialAlerts.map { it.id })

    val liveArrival =
      CafeNotification(
        id = "live_2",
        recipientId = "ADMIN",
        title = "طلب جديد الآن",
        read = false,
        createdAt = Timestamp((startMs + 10_000L) / 1000L, 0),
      )
    val subsequentAlerts =
      BackgroundNotificationSelectionLogic.selectRealtimeServiceAlerts(
        notifications = listOf(yesterday, justArrivedBeforeAttach, liveArrival),
        seenOrAlertedIds = setOf("old_1", "fresh_1"),
        serviceStartedAtMs = startMs,
        isInitialSnapshot = false,
        nowMs = startMs + 10_000L,
      )
    assertEquals(listOf("live_2"), subsequentAlerts.map { it.id })
  }
}
