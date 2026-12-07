package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.NotificationType
import com.example.data.UiState
import com.example.notifications.CafeNotificationHelper
import com.example.notifications.NotificationHealthStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

internal fun openAppNotificationSettings(context: Context) {
  val intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
  runCatching { context.startActivity(intent) }.onFailure {
    val fallback =
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      )
    runCatching { context.startActivity(fallback) }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
  notificationsState: UiState<List<CafeNotification>>,
  onMarkRead: (String) -> Unit,
  onNotificationClick: (CafeNotification) -> Boolean = { false },
  onBack: (() -> Unit)? = null,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  var notifStatus by remember {
    mutableStateOf(
      NotificationHealthStatus(
        hasRuntimePermission = true,
        systemNotificationsEnabled = true,
        channelEnabled = true,
      )
    )
  }
  var userRequestedPermission by remember { mutableStateOf(false) }
  var selectedDetailNotif by remember { mutableStateOf<CafeNotification?>(null) }

  LaunchedEffect(context) {
    notifStatus =
      withContext(Dispatchers.IO) {
        CafeNotificationHelper.getNotificationStatus(context, isAdminUser = false)
      }
  }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        scope.launch(Dispatchers.IO) {
          val updated = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = false)
          withContext(Dispatchers.Main.immediate) {
            notifStatus = updated
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      scope.launch(Dispatchers.IO) {
        val updated = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = false)
        withContext(Dispatchers.Main.immediate) {
          notifStatus = updated
        }
      }
      if (!granted && userRequestedPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val activity = context.findActivity()
        val canAskAgain =
          activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
              activity,
              Manifest.permission.POST_NOTIFICATIONS,
            )
        if (!canAskAgain) {
          openAppNotificationSettings(context)
        }
      }
      userRequestedPermission = false
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("notifications_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "notifications_top_header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (onBack != null) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("notifications_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "الرجوع",
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "مركز التنبيهات",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "تُمسح التنبيهات تلقائياً بعد مرور 24 ساعة من إرسالها",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (!notifStatus.isFullyEnabled) {
      item(key = "notifications_permission_card") {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("notifications_permission_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (!notifStatus.hasRuntimePermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              Text(
                "تفعيل التنبيهات الفورية",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                "فعّل إذن الإشعارات لاستلام تنبيهات طلباتك ودولاب الحظ والرسائل حتى خارج التطبيق.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = {
                    userRequestedPermission = true
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("enable_notifications_button"),
                ) {
                  Text("سماح")
                }
                OutlinedButton(
                  onClick = { openAppNotificationSettings(context) },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("open_notification_settings_button"),
                ) {
                  Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("الإعدادات")
                }
              }
            } else {
              Text(
                "التنبيهات مقيّدة من إعدادات الجهاز",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                "تم منح الإذن داخل التطبيق، لكن إشعارات النظام أو قناة التنبيهات متوقفة في إعدادات الجهاز. فعّلها لاستلام الإشعارات خارج التطبيق.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Button(
                onClick = { openAppNotificationSettings(context) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("open_notification_settings_button"),
              ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("فتح إعدادات الإشعارات")
              }
            }
          }
        }
      }
    }

    when (notificationsState) {
      is UiState.Loading -> {
        item {
          Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(
            text = notificationsState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      }
      is UiState.Success -> {
        val list = notificationsState.data
        if (list.isEmpty()) {
          item {
            Card(
              shape = RoundedCornerShape(20.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth().testTag("empty_notifications_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Notifications,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(40.dp),
                )
                Text("لا توجد تنبيهات حالياً", style = MaterialTheme.typography.titleMedium)
                Text(
                  "ستظهر هنا تنبيهات الطلبات وتجديد دولاب الحظ والردود خلال آخر 24 ساعة.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          item(key = "customer_notifs_count_header") {
            Text(
              text = "التنبيهات النشطة (${list.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
            )
          }

          items(list, key = { it.id }, contentType = { "notification_card" }) { notif ->
            val notifType = NotificationType.fromRaw(notif.type)
            val notifIcon =
              when (notifType) {
                NotificationType.SPIN_READY -> Icons.Filled.Casino
                NotificationType.CUSTOMER_MESSAGE -> Icons.Filled.ChatBubble
                else -> Icons.Filled.NotificationsActive
              }
            val actionHint =
              when {
                notifType == NotificationType.ORDER_STATUS && notif.orderId.isNotBlank() -> "عرض الطلب"
                notifType == NotificationType.SPIN_READY -> "افتح دولاب الحظ"
                notifType == NotificationType.CUSTOMER_MESSAGE -> "فتح المحادثة"
                notifType == NotificationType.BALANCE_SETTLED -> "عرض الرصيد والطلبات"
                else -> "عرض التفاصيل"
              }

            Card(
              shape = RoundedCornerShape(18.dp),
              colors =
                CardDefaults.cardColors(
                  containerColor =
                    if (!notif.read) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .clickable {
                    if (!notif.read) onMarkRead(notif.id)
                    val handled = onNotificationClick(notif)
                    if (!handled) {
                      selectedDetailNotif = notif
                    }
                  }
                  .testTag("notification_card_${notif.id}"),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Surface(
                  color =
                    if (!notif.read) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                  shape = CircleShape,
                ) {
                  Icon(
                    imageVector = notifIcon,
                    contentDescription = null,
                    tint =
                      if (!notif.read) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp).size(18.dp),
                  )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = notif.title,
                      style =
                        MaterialTheme.typography.titleMedium.copy(
                          fontWeight = if (!notif.read) FontWeight.Bold else FontWeight.Medium
                        ),
                      modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(
                      text = CafeFormatters.formatOrderDateTime(notif.createdAt),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = notif.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = actionHint,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  selectedDetailNotif?.let { detail ->
    AlertDialog(
      onDismissRequest = { selectedDetailNotif = null },
      title = { Text(detail.title.ifBlank { "تفاصيل التنبيه" }) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = CafeFormatters.formatOrderDateTime(detail.createdAt),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = detail.body,
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      },
      confirmButton = {
        Button(onClick = { selectedDetailNotif = null }) {
          Text("إغلاق")
        }
      },
    )
  }
}
