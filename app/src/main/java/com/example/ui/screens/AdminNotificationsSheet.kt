package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.NotificationType
import com.example.data.UiState
import com.example.notifications.AdminOrderListenerService
import com.example.notifications.CafeNotificationHelper
import com.example.notifications.NotificationHealthStatus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminNotificationsSheet(
  adminNotificationsState: UiState<List<CafeNotification>>,
  notificationStatus: NotificationHealthStatus? = null,
  onRequestNotificationPermission: () -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  onNotificationClick: (CafeNotification) -> Boolean = { false },
  onMarkAllRead: (List<CafeNotification>) -> Unit,
  onDeleteNotification: (String) -> Unit = {},
  onClearAllNotifications: (List<CafeNotification>) -> Unit = {},
  onSendBroadcast: (String, String, () -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var liveStatus by remember(notificationStatus) {
    mutableStateOf(
      notificationStatus ?: CafeNotificationHelper.getNotificationStatus(context, isAdminUser = true)
    )
  }
  var ignoringBattery by remember {
    mutableStateOf(CafeNotificationHelper.isIgnoringBatteryOptimizations(context))
  }
  val realtimeSetting by
    CafeNotificationHelper.adminRealtimeSettingFlow(context).collectAsStateWithLifecycle()
  val isServiceRunning by AdminOrderListenerService.isRunning.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        liveStatus = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = true)
        ignoringBattery = CafeNotificationHelper.isIgnoringBatteryOptimizations(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val notifications = (adminNotificationsState as? UiState.Success)?.data ?: emptyList()
  val unreadCount = notifications.count { !it.read }

  var showComposer by remember { mutableStateOf(false) }
  var broadcastTitle by remember { mutableStateOf("") }
  var broadcastBody by remember { mutableStateOf("") }
  var selectedDetailNotif by remember { mutableStateOf<CafeNotification?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
    modifier = Modifier.testTag("admin_notifications_sheet"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(8.dp).size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "مركز إشعارات الإدارة",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text =
                if (unreadCount > 0) "لديك $unreadCount إشعارات غير مقروءة"
                else "كل إشعارات الطلبات مقروءة",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("close_admin_notifs_button"),
        ) {
          Icon(Icons.Filled.Close, contentDescription = "إغلاق الإشعارات")
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { showComposer = !showComposer },
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("toggle_admin_broadcast_composer"),
        ) {
          Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (showComposer) "إخفاء الإرسال" else "إشعار للزبائن")
        }
        if (unreadCount > 0) {
          Button(
            onClick = { onMarkAllRead(notifications) },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("mark_all_admin_notifs_read_button"),
          ) {
            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("قراءة الكل")
          }
        }
        if (notifications.isNotEmpty()) {
          OutlinedButton(
            onClick = { onClearAllNotifications(notifications) },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("clear_all_admin_notifs_button"),
          ) {
            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("مسح الكل")
          }
        }
      }

      if (!liveStatus.isFullyEnabled) {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("admin_notifications_health_card"),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (!liveStatus.hasRuntimePermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              Text(
                text = "تنبيهات النظام الفورية غير مفعّلة",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = "فعّل إذن الإشعارات لتصلك تنبيهات الطلبات الجديدة فور وصولها حتى خارج التطبيق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = onRequestNotificationPermission,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("sheet_enable_notifs_button"),
                ) {
                  Text("تفعيل الإذن")
                }
                OutlinedButton(
                  onClick = { openAppNotificationSettings(context) },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("sheet_open_notif_settings_button"),
                ) {
                  Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("الإعدادات")
                }
              }
            } else {
              Text(
                text = "الإشعارات مقيّدة من إعدادات النظام",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = "تم منح الإذن داخل التطبيق، لكن إشعارات النظام أو قناة تنبيهات الإدارة متوقفة في إعدادات الجهاز.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Button(
                onClick = { openAppNotificationSettings(context) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("sheet_open_notif_settings_button"),
              ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("فتح إعدادات الإشعارات")
              }
            }
          }
        }
      }

      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_background_listener_card"),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "الاستقبال الفوري في الخلفية",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
              Text(
                text =
                  when {
                    !liveStatus.hasRuntimePermission ->
                      "يرجى تفعيل إذن الإشعارات أولاً لتشغيل الاستقبال الفوري."
                    realtimeSetting && isServiceRunning ->
                      "مفعّل ويعمل الآن — تصلك الطلبات والرسائل فوراً حتى عند إغلاق التطبيق."
                    realtimeSetting ->
                      "مفعّل وسيعمل تلقائياً في الخلفية لمتابعة الطلبات الجديدة."
                    else ->
                      "متوقف — ستتأخر الإشعارات عند إغلاق التطبيق."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = realtimeSetting,
              onCheckedChange = { enabled ->
                if (enabled &&
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  !liveStatus.hasRuntimePermission
                ) {
                  CafeNotificationHelper.setAdminRealtimeServiceEnabled(context, true)
                  onRequestNotificationPermission()
                } else {
                  CafeNotificationHelper.setAdminRealtimeServiceEnabled(context, enabled)
                }
              },
              modifier = Modifier.testTag("admin_realtime_service_switch"),
            )
          }

          if (!ignoringBattery) {
            HorizontalDivider()
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.BatteryAlert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "النظام يقيّد نشاط التطبيق في الخلفية — استثنِ التطبيق من تحسين البطارية لضمان وصول الطلبات دائماً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
            }
            OutlinedButton(
              onClick = { CafeNotificationHelper.openBatteryOptimizationSettings(context) },
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("sheet_open_battery_settings_button"),
            ) {
              Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("السماح بالعمل دون قيود البطارية")
            }
          }
        }
      }

      if (showComposer) {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "إرسال إشعار عام لجميع الزبائن",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            OutlinedTextField(
              value = broadcastTitle,
              onValueChange = { broadcastTitle = it.take(100) },
              label = { Text("عنوان الإشعار") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("sheet_broadcast_title_input"),
            )
            OutlinedTextField(
              value = broadcastBody,
              onValueChange = { broadcastBody = it.take(400) },
              label = { Text("نص الإشعار") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth().testTag("sheet_broadcast_body_input"),
            )
            Button(
              onClick = {
                onSendBroadcast(broadcastTitle, broadcastBody) {
                  broadcastTitle = ""
                  broadcastBody = ""
                  showComposer = false
                }
              },
              enabled = broadcastTitle.isNotBlank() && broadcastBody.isNotBlank(),
              modifier =
                Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sheet_send_broadcast_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("إرسال لجميع الزبائن")
            }
          }
        }
      }

      HorizontalDivider()

      when (adminNotificationsState) {
        is UiState.Loading -> {
          Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          Text(
            text = adminNotificationsState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        is UiState.Success -> {
          if (notifications.isEmpty()) {
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Notifications,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(36.dp),
                )
                Text("لا توجد إشعارات بعد", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "ستظهر هنا تنبيهات الطلبات الجديدة وتحديثاتها فور وصولها.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
              contentPadding = PaddingValues(vertical = 4.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(notifications, key = { it.id }) { notif ->
                val notifType = NotificationType.fromRaw(notif.type)
                val actionLabel =
                  when {
                    notifType == NotificationType.CUSTOMER_MESSAGE -> "فتح الرسائل"
                    notif.orderId.isNotBlank() || notifType == NotificationType.NEW_ORDER || notifType == NotificationType.ORDER_STATUS ->
                      "عرض الطلب"
                    else -> "عرض التفاصيل"
                  }

                Card(
                  shape = RoundedCornerShape(16.dp),
                  colors =
                    CardDefaults.cardColors(
                      containerColor =
                        if (!notif.read) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .clickable {
                        if (!notif.read) onMarkNotificationRead(notif.id)
                        val handled = onNotificationClick(notif)
                        if (!handled) {
                          selectedDetailNotif = notif
                        }
                      }
                      .testTag("admin_notification_item_${notif.id}"),
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Surface(
                      shape = CircleShape,
                      color =
                        if (!notif.read) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint =
                          if (!notif.read) MaterialTheme.colorScheme.onPrimary
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp).size(16.dp),
                      )
                    }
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
                      FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.Center,
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                          modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                          Text(
                            text = actionLabel,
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          if (!notif.read) {
                            TextButton(
                              onClick = { onMarkNotificationRead(notif.id) },
                              modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                              Text("تحديد كمقروء")
                            }
                          }
                          IconButton(
                            onClick = { onDeleteNotification(notif.id) },
                            modifier =
                              Modifier.minimumInteractiveComponentSize()
                                .testTag("delete_admin_notification_${notif.id}"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.DeleteOutline,
                              contentDescription = "مسح الإشعار",
                              tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
        }
      }
    }
  }

  selectedDetailNotif?.let { detail ->
    AlertDialog(
      onDismissRequest = { selectedDetailNotif = null },
      title = { Text(detail.title.ifBlank { "تفاصيل الإشعار" }) },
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
