package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.CafeFormatters
import com.google.firebase.Timestamp

object SpinWheelNotificationScheduler {
  private const val PREFS_NAME = "roast_order_spin_wheel_prefs"
  private const val EXTRA_USER_ID = "extra_spin_user_id"
  private const val EXTRA_SPIN_CYCLE_MS = "extra_spin_cycle_ms"
  private const val REQUEST_CODE = 4201

  private fun scheduledKey(uid: String) = "scheduled_cycle_$uid"
  private fun notifiedKey(uid: String) = "notified_cycle_$uid"

  fun syncSchedule(
    context: Context,
    userId: String,
    lastSpinAt: Timestamp?,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val spinMs = lastSpinAt?.toDate()?.time ?: return false
    if (userId.isBlank()) return false
    val appCtx = context.applicationContext
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val alreadyNotifiedMs = prefs.getLong(notifiedKey(userId), 0L)
    if (alreadyNotifiedMs >= spinMs) return false

    val triggerAtMs = spinMs + CafeFormatters.TWENTY_FOUR_HOURS_MS
    if (triggerAtMs <= nowMs) {
      // 24h cycle already renewed and not yet notified
      markNotified(appCtx, userId, spinMs)
      CafeNotificationHelper.postLocalAlert(
        context = appCtx,
        notificationId = (userId.hashCode() xor spinMs.hashCode()),
        title = "تجدّد وقت لفة دولاب الحظ!",
        body = "يمكنك الآن لف دولاب الحظ وربح حسم أو مشروب مجاني جديد.",
        isAdminAlert = false,
      )
      return true
    }

    val alreadyScheduledMs = prefs.getLong(scheduledKey(userId), 0L)
    if (alreadyScheduledMs == spinMs) return false

    val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    val intent =
      Intent(appCtx, SpinWheelReadyReceiver::class.java).apply {
        putExtra(EXTRA_USER_ID, userId)
        putExtra(EXTRA_SPIN_CYCLE_MS, spinMs)
      }
    val pendingIntent =
      PendingIntent.getBroadcast(
        appCtx,
        REQUEST_CODE,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
    prefs.edit().putLong(scheduledKey(userId), spinMs).apply()
    return false
  }

  internal fun markNotified(context: Context, userId: String, spinCycleMs: Long) {
    if (userId.isBlank() || spinCycleMs <= 0L) return
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putLong(notifiedKey(userId), spinCycleMs)
      .apply()
  }

  internal fun wasNotified(context: Context, userId: String, spinCycleMs: Long): Boolean {
    if (userId.isBlank() || spinCycleMs <= 0L) return true
    return context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getLong(notifiedKey(userId), 0L) >= spinCycleMs
  }
}

class SpinWheelReadyReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val userId = intent.getStringExtra("extra_spin_user_id").orEmpty()
    val spinCycleMs = intent.getLongExtra("extra_spin_cycle_ms", 0L)
    if (userId.isBlank() || spinCycleMs <= 0L) return
    if (SpinWheelNotificationScheduler.wasNotified(context, userId, spinCycleMs)) return

    SpinWheelNotificationScheduler.markNotified(context, userId, spinCycleMs)
    CafeNotificationHelper.postLocalAlert(
      context = context.applicationContext,
      notificationId = (userId.hashCode() xor spinCycleMs.hashCode()),
      title = "تجدّد وقت لفة دولاب الحظ!",
      body = "مرّت 24 ساعة وأصبحت لفة دولاب الحظ متاحة الآن — جرّب حظك واربح مكافأة جديدة.",
      isAdminAlert = false,
    )
  }
}
