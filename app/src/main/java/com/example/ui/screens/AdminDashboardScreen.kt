package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notifications.AdminOrderListenerService
import com.example.notifications.CafeNotificationHelper
import com.example.notifications.NotificationHealthStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.data.AccountStatus
import com.example.data.AdminEmail
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.CafeOrder
import com.example.data.CustomerMessage
import com.example.data.CustomerResetOptions
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.NotificationType
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AccountStatusBadge
import com.example.ui.components.CafeImage
import com.example.ui.components.EditableImagePickerRow
import com.example.ui.components.ImagePickerEncoder
import com.example.ui.components.OrderStatusBadge

@Composable
fun AdminDashboardScreen(
  cafeConfig: CafeConfig,
  allOrdersState: UiState<List<CafeOrder>>,
  allCustomersState: UiState<List<UserProfile>>,
  allCouponsState: UiState<List<LoyaltyCoupon>>,
  menuItemsState: UiState<List<MenuItem>>,
  adminNotificationsState: UiState<List<CafeNotification>>,
  allMessagesState: UiState<List<CustomerMessage>> = UiState.Success(emptyList()),
  adminEmailsState: UiState<List<AdminEmail>> = UiState.Success(emptyList()),
  selectedTab: Int = 0,
  onSelectTab: (Int) -> Unit = {},
  focusedOrderQuery: String = "",
  onClearFocusedOrderQuery: () -> Unit = {},
  onUpdateOrderStatus: (CafeOrder, OrderStatus, String, PaymentStatus?) -> Unit,
  onSettleBalance: (UserProfile, Double) -> Unit,
  onAddCustomerDues: (UserProfile, Double) -> Unit,
  onSaveCustomer: (
    existingUserId: String?,
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    email: String,
    avatarImageUrl: String,
    outstandingDues: Double,
    balance: Double,
    accountStatus: AccountStatus,
    activeDiscountPercent: Long,
    freeDrinkCredits: Long,
    totalOrders: Long?,
    completedOrders: Long?,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, done -> done() },
  onDeleteCustomer: (UserProfile) -> Unit = {},
  isResettingCustomers: Boolean = false,
  onResetCustomersBulk: (CustomerResetOptions, () -> Unit) -> Unit = { _, done -> done() },
  onToggleCustomerCoupon: (String, Boolean) -> Unit,
  onSaveMenuItem: (String?, String, String, String, Double, String, Boolean, Boolean, Long, () -> Unit) -> Unit,
  onDeleteMenuItem: (String) -> Unit,
  onSaveCategories: (List<MenuCategory>, String?, String?, () -> Unit) -> Unit = { _, _, _, done -> done() },
  onUpdateCafeConfig: (CafeConfig) -> Unit,
  onSendNotification: (String, String, String, () -> Unit) -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  onReplyToMessage: (CustomerMessage, String, () -> Unit) -> Unit = { _, _, done -> done() },
  onMarkMessageRead: (String) -> Unit = {},
  onAddAdminEmail: (String, () -> Unit) -> Unit = { _, _ -> },
  onRemoveAdminEmail: (String) -> Unit = {},
  onOpenNotifications: () -> Unit = {},
) {
  val unreadMsgCount =
    remember(allMessagesState) {
      ((allMessagesState as? UiState.Success)?.data ?: emptyList()).count { !it.readByAdmin }
    }
  val messagesTabTitle = if (unreadMsgCount > 0) "الرسائل ($unreadMsgCount)" else "الرسائل"
  val tabs =
    remember(messagesTabTitle) {
      listOf("الطلبات الواردة", "التحليلات", "الزبائن", messagesTabTitle, "القائمة", "التخصيص")
    }
  val tabKeys = remember { listOf("orders", "analytics", "customers", "messages", "menu", "customize") }
  val safeSelectedTab = selectedTab.coerceIn(0, tabs.lastIndex)

  Column(modifier = Modifier.fillMaxSize()) {
    ScrollableTabRow(
      selectedTabIndex = safeSelectedTab,
      edgePadding = 8.dp,
      containerColor = MaterialTheme.colorScheme.background,
      contentColor = MaterialTheme.colorScheme.primary,
    ) {
      tabs.forEachIndexed { idx, label ->
        Tab(
          selected = safeSelectedTab == idx,
          onClick = { onSelectTab(idx) },
          text = { Text(label, maxLines = 1) },
          modifier = Modifier.testTag("admin_tab_${tabKeys[idx]}"),
        )
      }
    }

    val tabStateHolder = rememberSaveableStateHolder()
    Box(modifier = Modifier.fillMaxSize()) {
      tabStateHolder.SaveableStateProvider(key = safeSelectedTab) {
        when (safeSelectedTab) {
        0 ->
          AdminOrdersTab(
            cafeConfig = cafeConfig,
            ordersState = allOrdersState,
            adminNotifsState = adminNotificationsState,
            focusedOrderQuery = focusedOrderQuery,
            onClearFocusedOrderQuery = onClearFocusedOrderQuery,
            onUpdateStatus = onUpdateOrderStatus,
            onUpdateCafeConfig = onUpdateCafeConfig,
            onMarkNotificationRead = onMarkNotificationRead,
            onOpenNotifications = onOpenNotifications,
            onOpenMessagesTab = { onSelectTab(3) },
            onOpenCustomizeTab = { onSelectTab(5) },
          )
        1 ->
          AdminAnalyticsTab(
            currencyLabel = cafeConfig.currencyLabel,
            ordersState = allOrdersState,
          )
        2 ->
          AdminCustomersTab(
            currencyLabel = cafeConfig.currencyLabel,
            customersState = allCustomersState,
            couponsState = allCouponsState,
            isResettingCustomers = isResettingCustomers,
            onSettleBalance = onSettleBalance,
            onAddDues = onAddCustomerDues,
            onSaveCustomer = onSaveCustomer,
            onDeleteCustomer = onDeleteCustomer,
            onResetCustomersBulk = onResetCustomersBulk,
            onToggleCoupon = onToggleCustomerCoupon,
            onSendNotification = onSendNotification,
          )
        3 ->
          AdminMessagesTab(
            messagesState = allMessagesState,
            onReplyToMessage = onReplyToMessage,
            onMarkMessageRead = onMarkMessageRead,
          )
        4 ->
          AdminMenuTab(
            cafeConfig = cafeConfig,
            menuItemsState = menuItemsState,
            onSaveMenuItem = onSaveMenuItem,
            onDeleteMenuItem = onDeleteMenuItem,
            onSaveCategories = onSaveCategories,
          )
        else ->
          AdminCustomizeTab(
            cafeConfig = cafeConfig,
            menuItems = (menuItemsState as? UiState.Success)?.data ?: emptyList(),
            adminEmailsState = adminEmailsState,
            onUpdateCafeConfig = onUpdateCafeConfig,
            onSaveCategories = onSaveCategories,
            onSendBroadcast = { title, body, onDone ->
              onSendNotification("ALL", title, body, onDone)
            },
            onAddAdminEmail = onAddAdminEmail,
            onRemoveAdminEmail = onRemoveAdminEmail,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrdersTab(
  cafeConfig: CafeConfig,
  ordersState: UiState<List<CafeOrder>>,
  adminNotifsState: UiState<List<CafeNotification>>,
  focusedOrderQuery: String,
  onClearFocusedOrderQuery: () -> Unit,
  onUpdateStatus: (CafeOrder, OrderStatus, String, PaymentStatus?) -> Unit,
  onUpdateCafeConfig: (CafeConfig) -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenMessagesTab: () -> Unit,
  onOpenCustomizeTab: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  var filterStatus by remember { mutableStateOf(AdminOrderFilter.ACTIVE) }
  var searchQuery by remember { mutableStateOf("") }
  var noteDialogTarget by remember { mutableStateOf<Pair<CafeOrder, OrderStatus>?>(null) }
  var notifStatus by remember {
    mutableStateOf(
      NotificationHealthStatus(
        hasRuntimePermission = true,
        systemNotificationsEnabled = true,
        channelEnabled = true,
      )
    )
  }
  var ignoringBattery by remember { mutableStateOf(true) }
  val realtimeSetting by
    CafeNotificationHelper.adminRealtimeSettingFlow(context).collectAsStateWithLifecycle()
  val isRealtimeRunning by AdminOrderListenerService.isRunning.collectAsStateWithLifecycle()

  LaunchedEffect(context) {
    val (status, battery) =
      withContext(Dispatchers.IO) {
        CafeNotificationHelper.getNotificationStatus(context, isAdminUser = true) to
          CafeNotificationHelper.isIgnoringBatteryOptimizations(context)
      }
    notifStatus = status
    ignoringBattery = battery
  }

  androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        scope.launch(Dispatchers.IO) {
          val status = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = true)
          val battery = CafeNotificationHelper.isIgnoringBatteryOptimizations(context)
          withContext(Dispatchers.Main.immediate) {
            notifStatus = status
            ignoringBattery = battery
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(focusedOrderQuery) {
    if (focusedOrderQuery.isNotBlank()) {
      filterStatus = AdminOrderFilter.ALL
      searchQuery = focusedOrderQuery
      onClearFocusedOrderQuery()
    }
  }

  val unreadAlerts =
    remember(adminNotifsState) {
      ((adminNotifsState as? UiState.Success)?.data ?: emptyList()).filter { !it.read }
    }
  val allOrders = (ordersState as? UiState.Success)?.data ?: emptyList()
  val orderCounts = remember(allOrders) { AdminOrderFilterLogic.computeCounts(allOrders) }
  val filteredOrders =
    remember(allOrders, filterStatus, searchQuery) {
      AdminOrderFilterLogic.filterOrders(
        orders = allOrders,
        filter = filterStatus,
        searchQuery = searchQuery,
      )
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("admin_orders_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "admin_cafe_status_card", contentType = "cafe_status_card") {
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
              Text("حالة المقهى", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (cafeConfig.open) "مفتوح — يستقبل الطلبات عن بُعد" else "مغلق حالياً للطلبات الجديدة",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = cafeConfig.open,
              onCheckedChange = { isOpen -> onUpdateCafeConfig(cafeConfig.copy(open = isOpen)) },
              modifier = Modifier.testTag("admin_open_switch"),
            )
          }

          HorizontalDivider()

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = "إظهار عبارة الحالة وأوقات الدوام",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
              )
              Text(
                text =
                  if (cafeConfig.statusNoticeVisible) "عبارة «مفتوح / مغلق حالياً» ظاهرة للزبائن"
                  else "عبارة الحالة مخفية حالياً عن شاشات الزبائن",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = cafeConfig.statusNoticeVisible,
              onCheckedChange = { visible ->
                onUpdateCafeConfig(cafeConfig.copy(statusNoticeVisible = visible))
              },
              modifier = Modifier.testTag("admin_orders_status_notice_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  if (cafeConfig.workingHoursVisible && cafeConfig.workingHoursText.isNotBlank()) {
                    "الدوام: ${cafeConfig.workingHoursText}"
                  } else {
                    "أوقات الدوام مخفية حالياً"
                  },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenCustomizeTab,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_edit_hours_shortcut"),
            ) {
              Text("تخصيص الدوام")
            }
          }
        }
      }
    }

    if (!notifStatus.isFullyEnabled || !realtimeSetting || !isRealtimeRunning || !ignoringBattery) {
      item(key = "admin_background_notif_card", contentType = "background_notif_card") {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("admin_orders_background_notif_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text =
                    when {
                      !notifStatus.isFullyEnabled -> "إشعارات الإدارة مقيدة على هذا الجهاز"
                      !realtimeSetting -> "الاستقبال الفوري في الخلفية متوقف"
                      !ignoringBattery -> "تحسين البطارية قد يؤخر الإشعارات عند الإغلاق"
                      else -> "تجهيز الاستقبال الفوري في الخلفية…"
                    },
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text =
                    when {
                      !notifStatus.isFullyEnabled ->
                        "افتح الإشعارات لتفعيل الإذن وقناة الطلبات كي يصلك كل طلب جديد فوراً."
                      !realtimeSetting ->
                        "فعّل الاستقبال الفوري لتصلك طلبات الزبائن حتى عندما يكون التطبيق مغلقاً."
                      !ignoringBattery ->
                        "اختر \"غير مقيّد\" للبطارية لضمان بقاء خدمة الطلبات تعمل عند إغلاق التطبيق."
                      else ->
                        "تأكد من إبقاء خدمة الخلفية مفعّلة لضمان وصول تنبيهات الطلبات الفورية."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              if (notifStatus.isFullyEnabled) {
                Switch(
                  checked = realtimeSetting,
                  onCheckedChange = { enabled ->
                    CafeNotificationHelper.setAdminRealtimeServiceEnabled(context, enabled)
                  },
                  modifier = Modifier.testTag("admin_orders_realtime_switch"),
                )
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (!notifStatus.isFullyEnabled) {
                Button(
                  onClick = onOpenNotifications,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text("تفعيل الإشعارات")
                }
              }
              if (!ignoringBattery) {
                OutlinedButton(
                  onClick = { CafeNotificationHelper.openBatteryOptimizationSettings(context) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text("إعدادات البطارية")
                }
              }
            }
          }
        }
      }
    }

    item(key = "admin_workflow_summary", contentType = "workflow_summary") {
      AdminWorkflowSummaryRow(
        counts = orderCounts,
        selectedFilter = filterStatus,
        onSelectFilter = { filterStatus = it },
      )
    }

    if (unreadAlerts.isNotEmpty()) {
      item(key = "admin_unread_alerts_card", contentType = "unread_alerts_card") {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = "تنبيهات الطلبات الجديدة (${unreadAlerts.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(vertical = 8.dp),
              )
              TextButton(
                onClick = onOpenNotifications,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_inline_open_notifs_button"),
              ) {
                Text("عرض الكل")
              }
            }
            unreadAlerts.take(3).forEach { alert ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onMarkNotificationRead(alert.id)
                      when {
                        NotificationType.fromRaw(alert.type) == NotificationType.CUSTOMER_MESSAGE ->
                          onOpenMessagesTab()
                        alert.orderId.isNotBlank() -> {
                          filterStatus = AdminOrderFilter.ALL
                          searchQuery = alert.orderId
                        }
                        else -> onOpenNotifications()
                      }
                    }
                    .testTag("admin_inline_alert_${alert.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "${alert.title}: ${alert.body}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  TextButton(
                    onClick = { onMarkNotificationRead(alert.id) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Text("تجاهل")
                  }
                }
              }
            }
          }
        }
      }
    }

    item(key = "admin_order_filter_controls", contentType = "filter_controls") {
      AdminOrderFilterControls(
        selectedFilter = filterStatus,
        counts = orderCounts,
        searchQuery = searchQuery,
        filteredCount = filteredOrders.size,
        onSelectFilter = { filterStatus = it },
        onSearchQueryChange = { searchQuery = it },
      )
    }

    when (ordersState) {
      is UiState.Loading -> {
        item(key = "admin_orders_loading", contentType = "loading") {
          Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item(key = "admin_orders_error", contentType = "error") {
          Text(ordersState.message, color = MaterialTheme.colorScheme.error)
        }
      }
      is UiState.Success -> {
        if (filteredOrders.isEmpty()) {
          item(key = "admin_orders_empty", contentType = "empty_state") {
            AdminEmptyFilterCard(
              selectedFilter = filterStatus,
              hasAnyOrders = allOrders.isNotEmpty(),
              searchQuery = searchQuery,
              onResetFilter = {
                filterStatus =
                  if (searchQuery.isNotBlank()) AdminOrderFilter.ACTIVE else AdminOrderFilter.ALL
                searchQuery = ""
              },
            )
          }
        } else {
          itemsIndexed(
            filteredOrders,
            key = { idx, order -> order.id.ifBlank { "order_$idx" } },
            contentType = { _, _ -> "admin_order_card" },
          ) { _, order ->
            AdminOrderCard(
              order = order,
              currencyLabel = cafeConfig.currencyLabel,
              onUpdateStatus = onUpdateStatus,
              onOpenNoteUpdate = { targetOrder, nextStatus ->
                noteDialogTarget = targetOrder to nextStatus
              },
            )
          }
        }
      }
    }
  }

  noteDialogTarget?.let { (order, nextStatus) ->
    var noteInput by remember(order.id, nextStatus) { mutableStateOf(order.statusNote) }
    AlertDialog(
      onDismissRequest = { noteDialogTarget = null },
      title = { Text("تحديث طلب ${order.customerName} — ${nextStatus.label}") },
      text = {
        OutlinedTextField(
          value = noteInput,
          onValueChange = { if (it.length <= 200) noteInput = it },
          label = { Text("رسالة للزبون (اختياري)") },
          placeholder = { Text("مثال: الطلب في طريقه إلى المحل") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStatus(order, nextStatus, noteInput, null)
            noteDialogTarget = null
          }
        ) { Text("إرسال التحديث") }
      },
      dismissButton = {
        TextButton(onClick = { noteDialogTarget = null }) { Text("إلغاء") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrderCard(
  order: CafeOrder,
  currencyLabel: String,
  onUpdateStatus: (CafeOrder, OrderStatus, String, PaymentStatus?) -> Unit,
  onOpenNoteUpdate: (CafeOrder, OrderStatus) -> Unit,
) {
  val status = OrderStatus.fromRaw(order.status)
  val payStatus = PaymentStatus.fromRaw(order.paymentStatus)

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("admin_order_card_${order.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
          Text(order.customerName, style = MaterialTheme.typography.titleMedium)
          Text(
            text =
              listOfNotNull(
                order.shopName.takeIf { it.isNotBlank() },
                order.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                order.customerPhone.takeIf { it.isNotBlank() },
                CafeFormatters.formatOrderDateTime(order.createdAt),
              ).joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OrderStatusBadge(status = status)
      }

      if (status != OrderStatus.CANCELLED) {
        OrderStatusStepIndicator(
          currentStatus = status,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Text(order.itemsSummary, style = MaterialTheme.typography.bodyLarge)
      if (order.note.isNotBlank()) {
        Text(
          text = "ملاحظة الزبون: ${order.note}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      if (order.statusNote.isNotBlank()) {
        Text(
          text = "تحديث الحالة: ${order.statusNote}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = "الإجمالي: ${CafeFormatters.formatPrice(order.totalAmount, currencyLabel)} • ${payStatus.label}",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (status == OrderStatus.PENDING) {
          Button(
            onClick = { onUpdateStatus(order, OrderStatus.CONFIRMED, "", null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_confirm_${order.id}"),
          ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("تأكيد")
          }
        }
        if (status == OrderStatus.PENDING || status == OrderStatus.CONFIRMED) {
          Button(
            onClick = { onUpdateStatus(order, OrderStatus.PREPARING, "", null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_prepare_${order.id}"),
          ) {
            Icon(Icons.Filled.LocalCafe, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("قيد التحضير")
          }
        }
        if (status == OrderStatus.PREPARING || status == OrderStatus.CONFIRMED) {
          Button(
            onClick = { onUpdateStatus(order, OrderStatus.READY, "", null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_ready_${order.id}"),
          ) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("جاهز")
          }
        }
        if (status != OrderStatus.COMPLETED && status != OrderStatus.CANCELLED) {
          Button(
            onClick = { onUpdateStatus(order, OrderStatus.COMPLETED, "", null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_complete_${order.id}"),
          ) {
            Text("تم التسليم + نقطة")
          }
          OutlinedButton(
            onClick = {
              val nextSuggested =
                when (status) {
                  OrderStatus.PENDING -> OrderStatus.CONFIRMED
                  OrderStatus.CONFIRMED -> OrderStatus.PREPARING
                  OrderStatus.PREPARING -> OrderStatus.READY
                  else -> OrderStatus.READY
                }
              onOpenNoteUpdate(order, nextSuggested)
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_note_${order.id}"),
          ) {
            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("ملاحظة")
          }
          OutlinedButton(
            onClick = { onUpdateStatus(order, OrderStatus.CANCELLED, "", null) },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_btn_cancel_${order.id}"),
          ) {
            Text("إلغاء")
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminCustomersTab(
  currencyLabel: String,
  customersState: UiState<List<UserProfile>>,
  couponsState: UiState<List<LoyaltyCoupon>>,
  isResettingCustomers: Boolean,
  onSettleBalance: (UserProfile, Double) -> Unit,
  onAddDues: (UserProfile, Double) -> Unit,
  onSaveCustomer: (
    existingUserId: String?,
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    email: String,
    avatarImageUrl: String,
    outstandingDues: Double,
    balance: Double,
    accountStatus: AccountStatus,
    activeDiscountPercent: Long,
    freeDrinkCredits: Long,
    totalOrders: Long?,
    completedOrders: Long?,
    onDone: () -> Unit,
  ) -> Unit,
  onDeleteCustomer: (UserProfile) -> Unit,
  onResetCustomersBulk: (CustomerResetOptions, () -> Unit) -> Unit,
  onToggleCoupon: (String, Boolean) -> Unit,
  onSendNotification: (String, String, String, () -> Unit) -> Unit,
) {
  val couponsMap =
    remember(couponsState) {
      ((couponsState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }
    }
  var customerSearchQuery by remember { mutableStateOf("") }
  var settleTarget by remember { mutableStateOf<UserProfile?>(null) }
  var notifyTarget by remember { mutableStateOf<UserProfile?>(null) }
  var addDuesTarget by remember { mutableStateOf<UserProfile?>(null) }
  var editingCustomer by remember { mutableStateOf<UserProfile?>(null) }
  var showCreateCustomer by remember { mutableStateOf(false) }
  var deleteTarget by remember { mutableStateOf<UserProfile?>(null) }
  var showBulkResetDialog by remember { mutableStateOf(false) }

  when (customersState) {
    is UiState.Loading -> {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(Modifier.fillMaxSize().padding(16.dp)) {
        Text(customersState.message, color = MaterialTheme.colorScheme.error)
      }
    }
    is UiState.Success -> {
      val customers = customersState.data
      val filteredCustomers =
        remember(customers, customerSearchQuery) {
          val q = customerSearchQuery.trim()
          if (q.isEmpty()) customers
          else customers.filter { c ->
            c.fullName.contains(q, ignoreCase = true) ||
              c.phone.contains(q, ignoreCase = true) ||
              c.shopName.contains(q, ignoreCase = true) ||
              c.floor.contains(q, ignoreCase = true) ||
              c.email.contains(q, ignoreCase = true)
          }
        }
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_customers_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "admin_customers_header") {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth().testTag("admin_customers_header_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.People,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "إدارة الزبائن (${customers.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Text(
                    text = "أضف، عدّل التفاصيل والصور والأرصدة، أو صفّر المستحقات والأرقام.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                  )
                }
              }
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { showCreateCustomer = true },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_add_customer_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("إضافة زبون")
                }
                OutlinedButton(
                  onClick = { showBulkResetDialog = true },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_reset_customers_button"),
                ) {
                  Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("تصفير المستحقات والأرقام")
                }
              }
            }
          }
        }

        if (customers.isNotEmpty()) {
          item(key = "admin_customers_search") {
            OutlinedTextField(
              value = customerSearchQuery,
              onValueChange = { customerSearchQuery = it.take(80) },
              label = { Text("بحث سريع بالاسم أو الهاتف أو المحل (${filteredCustomers.size})") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("admin_customers_search_input"),
            )
          }
        }

        if (filteredCustomers.isEmpty()) {
          item(key = "admin_customers_empty") {
            Card(
              shape = RoundedCornerShape(20.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = if (customers.isEmpty()) "لا يوجد زبائن مسجلون بعد" else "لا توجد نتائج مطابقة للبحث",
                  style = MaterialTheme.typography.titleMedium,
                )
                if (customers.isEmpty()) {
                  OutlinedButton(onClick = { showCreateCustomer = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة أول زبون")
                  }
                } else {
                  TextButton(onClick = { customerSearchQuery = "" }) {
                    Text("عرض جميع الزبائن")
                  }
                }
              }
            }
          }
        } else {
          itemsIndexed(
            filteredCustomers,
            key = { idx, c -> c.userId.ifBlank { "cust_$idx" } },
            contentType = { _, _ -> "admin_customer_card" },
          ) { _, customer ->
            val coupon = couponsMap[customer.userId]
            val initials = remember(customer.fullName) { UserProfileLogic.initialsFor(customer.fullName) }

            Card(
              shape = RoundedCornerShape(20.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth().testTag("admin_customer_card_${customer.userId}"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(54.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .testTag("admin_customer_avatar_${customer.userId}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (customer.avatarImageUrl.isNotBlank()) {
                      CafeImage(
                        imageKey = customer.avatarImageUrl,
                        contentDescription = "صورة ${customer.fullName}",
                        targetSizePx = 200,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                      )
                    } else {
                      Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                      )
                    }
                  }

                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = customer.fullName.ifBlank { "زبون بدون اسم" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(end = 8.dp),
                      )
                      AccountStatusBadge(status = AccountStatus.fromRaw(customer.accountStatus))
                    }
                    Text(
                      text =
                        listOfNotNull(
                          customer.shopName.takeIf { it.isNotBlank() },
                          customer.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                          customer.phone.ifBlank { "بدون هاتف" },
                        ).joinToString(" • "),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (customer.email.isNotBlank()) {
                      Text(
                        text = customer.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = "الطلبات: ${customer.totalOrders} • المكتملة: ${customer.completedOrders}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }

                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "المستحقات: ${CafeFormatters.formatPrice(customer.outstandingDues, currencyLabel)}",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    val extras =
                      buildList {
                        if (customer.balance != 0.0) {
                          add("الرصيد: ${CafeFormatters.formatPrice(customer.balance, currencyLabel)}")
                        }
                        if (customer.freeDrinkCredits > 0L) {
                          add("مشروبات مجانية: ${customer.freeDrinkCredits}")
                        }
                        val validDisc = CafeFormatters.effectiveDiscountPercent(customer)
                        if (validDisc > 0L) {
                          add("حسم فعّال: $validDisc%")
                        }
                      }
                    if (extras.isNotEmpty()) {
                      Text(
                        text = extras.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }

                if (coupon != null) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text =
                        if (coupon.freeDrinksAvailable > 0L) {
                          "بطاقة الولاء (${coupon.stampsCount}/${coupon.targetStamps} طلبات) • ${coupon.freeDrinksAvailable} مجاني"
                        } else {
                          "بطاقة الولاء (${coupon.stampsCount}/${coupon.targetStamps} طلبات)"
                        },
                      style = MaterialTheme.typography.bodyMedium,
                      modifier = Modifier.weight(1f).padding(end = 10.dp),
                    )
                    Switch(
                      checked = coupon.couponVisible,
                      onCheckedChange = { onToggleCoupon(customer.userId, it) },
                    )
                  }
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (customer.outstandingDues > 0.0) {
                    Button(
                      onClick = { settleTarget = customer },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) { Text("تسوية الرصيد") }
                  }
                  OutlinedButton(
                    onClick = { addDuesTarget = customer },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) { Text("+ مستحقات") }
                  OutlinedButton(
                    onClick = { notifyTarget = customer },
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_customer_notify_button_${customer.userId}"),
                  ) { Text("إشعار") }
                  OutlinedButton(
                    onClick = { editingCustomer = customer },
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_edit_customer_${customer.userId}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تعديل")
                  }
                  OutlinedButton(
                    onClick = { deleteTarget = customer },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_delete_customer_${customer.userId}"),
                  ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حذف")
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateCustomer || editingCustomer != null) {
    AdminCustomerEditorDialog(
      existing = editingCustomer,
      currencyLabel = currencyLabel,
      onDismiss = {
        showCreateCustomer = false
        editingCustomer = null
      },
      onSave = { name, phone, shop, floor, email, avatarUrl, dues, bal, status, disc, freeDrinks, totalOrd, completedOrd ->
        onSaveCustomer(
          editingCustomer?.userId,
          name,
          phone,
          shop,
          floor,
          email,
          avatarUrl,
          dues,
          bal,
          status,
          disc,
          freeDrinks,
          totalOrd,
          completedOrd,
        ) {
          showCreateCustomer = false
          editingCustomer = null
        }
      },
    )
  }

  if (showBulkResetDialog) {
    AdminCustomerResetDialog(
      totalCustomers = ((customersState as? UiState.Success)?.data ?: emptyList()).size,
      isResetting = isResettingCustomers,
      onDismiss = { if (!isResettingCustomers) showBulkResetDialog = false },
      onConfirmReset = { options ->
        onResetCustomersBulk(options) {
          showBulkResetDialog = false
        }
      },
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("حذف الزبون — ${target.fullName}") },
      text = {
        Text("هل أنت متأكد من حذف بيانات الزبون «${target.fullName}» وبطاقة الولاء الخاصة به نهائياً؟ لا يمكن التراجع عن هذه العملية.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteCustomer(target)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_delete_customer_button"),
        ) { Text("حذف نهائياً") }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") }
      },
    )
  }

  if (settleTarget != null) {
    val target = settleTarget!!
    var amountInput by remember(target) { mutableStateOf(target.outstandingDues.toString()) }
    AlertDialog(
      onDismissRequest = { settleTarget = null },
      title = { Text("تسوية الرصيد — ${target.fullName}") },
      text = {
        OutlinedTextField(
          value = amountInput,
          onValueChange = { amountInput = it },
          label = { Text("المبلغ المدفوع ($currencyLabel)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val amt = amountInput.toDoubleOrNull() ?: target.outstandingDues
            onSettleBalance(target, amt)
            settleTarget = null
          }
        ) { Text("تأكيد الدفع") }
      },
      dismissButton = {
        TextButton(onClick = { settleTarget = null }) { Text("إلغاء") }
      },
    )
  }

  if (addDuesTarget != null) {
    val target = addDuesTarget!!
    var amountInput by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { addDuesTarget = null },
      title = { Text("إضافة مستحقات — ${target.fullName}") },
      text = {
        OutlinedTextField(
          value = amountInput,
          onValueChange = { amountInput = it },
          label = { Text("المبلغ ($currencyLabel)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val amt = amountInput.toDoubleOrNull() ?: 0.0
            if (amt > 0.0) onAddDues(target, amt)
            addDuesTarget = null
          }
        ) { Text("تسجيل") }
      },
      dismissButton = {
        TextButton(onClick = { addDuesTarget = null }) { Text("إلغاء") }
      },
    )
  }

  if (notifyTarget != null) {
    val target = notifyTarget!!
    var title by remember { mutableStateOf("رسالة من المقهى") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { notifyTarget = null },
      title = { Text("إرسال إشعار إلى ${target.fullName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") })
          OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("نص الرسالة") })
        }
      },
      confirmButton = {
        Button(
          onClick = { onSendNotification(target.userId, title, body) { notifyTarget = null } },
          enabled = title.isNotBlank() && body.isNotBlank(),
        ) { Text("إرسال") }
      },
      dismissButton = {
        TextButton(onClick = { notifyTarget = null }) { Text("إلغاء") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminCustomerEditorDialog(
  existing: UserProfile?,
  currencyLabel: String,
  onDismiss: () -> Unit,
  onSave: (
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    email: String,
    avatarImageUrl: String,
    outstandingDues: Double,
    balance: Double,
    accountStatus: AccountStatus,
    activeDiscountPercent: Long,
    freeDrinkCredits: Long,
    totalOrders: Long?,
    completedOrders: Long?,
  ) -> Unit,
) {
  val dialogKey = existing?.userId ?: "__new__"
  var fullName by remember(dialogKey) { mutableStateOf(existing?.fullName.orEmpty()) }
  var phone by remember(dialogKey) { mutableStateOf(existing?.phone.orEmpty()) }
  var shopName by remember(dialogKey) { mutableStateOf(existing?.shopName.orEmpty()) }
  var floor by remember(dialogKey) { mutableStateOf(existing?.floor.orEmpty()) }
  var email by remember(dialogKey) { mutableStateOf(existing?.email.orEmpty()) }
  var avatarImageUrl by remember(dialogKey) { mutableStateOf(existing?.avatarImageUrl.orEmpty()) }
  var duesStr by remember(dialogKey) { mutableStateOf((existing?.outstandingDues ?: 0.0).toString()) }
  var balanceStr by remember(dialogKey) { mutableStateOf((existing?.balance ?: 0.0).toString()) }
  var accountStatus by remember(dialogKey) {
    mutableStateOf(AccountStatus.fromRaw(existing?.accountStatus))
  }
  var discountStr by remember(dialogKey) {
    mutableStateOf((existing?.activeDiscountPercent ?: 0L).toString())
  }
  var freeDrinksStr by remember(dialogKey) {
    mutableStateOf((existing?.freeDrinkCredits ?: 0L).toString())
  }
  var totalOrdersStr by remember(dialogKey) {
    mutableStateOf((existing?.totalOrders ?: 0L).toString())
  }
  var completedOrdersStr by remember(dialogKey) {
    mutableStateOf((existing?.completedOrders ?: 0L).toString())
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "إضافة زبون جديد" else "تعديل بيانات الزبون") },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it.take(80) },
          label = { Text("الاسم الكامل (إجباري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it.take(24) },
          label = { Text("رقم الهاتف") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_phone_input"),
        )
        OutlinedTextField(
          value = shopName,
          onValueChange = { shopName = it.take(80) },
          label = { Text("اسم المحل") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_shop_input"),
        )
        OutlinedTextField(
          value = floor,
          onValueChange = { floor = it.take(40) },
          label = { Text("الطابق") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_floor_input"),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it.take(120) },
          label = { Text("البريد الإلكتروني (اختياري)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_email_input"),
        )

        EditableImagePickerRow(
          label = "صورة الزبون",
          imageKey = avatarImageUrl,
          onImageKeyChange = { avatarImageUrl = it },
          testTagPrefix = "admin_customer_avatar_picker",
          preset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
          allowClearToEmpty = true,
        )

        OutlinedButton(
          onClick = {
            duesStr = "0"
            balanceStr = "0"
            accountStatus = AccountStatus.CLEAR
            discountStr = "0"
            freeDrinksStr = "0"
            totalOrdersStr = "0"
            completedOrdersStr = "0"
          },
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("admin_customer_quick_reset_button"),
        ) {
          Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("تصفير مستحقات وأرقام هذا الزبون")
        }

        OutlinedTextField(
          value = duesStr,
          onValueChange = { duesStr = it },
          label = { Text("المستحقات المتبقية ($currencyLabel)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_dues_input"),
        )
        OutlinedTextField(
          value = balanceStr,
          onValueChange = { balanceStr = it },
          label = { Text("الرصيد ($currencyLabel)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_balance_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = totalOrdersStr,
            onValueChange = { raw -> totalOrdersStr = raw.filter { it.isDigit() }.take(6) },
            label = { Text("عدد الطلبات") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("admin_customer_total_orders_input"),
          )
          OutlinedTextField(
            value = completedOrdersStr,
            onValueChange = { raw -> completedOrdersStr = raw.filter { it.isDigit() }.take(6) },
            label = { Text("الطلبات المكتملة") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("admin_customer_completed_orders_input"),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("حالة الحساب:", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AccountStatus.entries.forEach { st ->
              FilterChip(
                selected = accountStatus == st,
                onClick = { accountStatus = st },
                label = { Text(st.label) },
              )
            }
          }
        }

        OutlinedTextField(
          value = freeDrinksStr,
          onValueChange = { raw -> freeDrinksStr = raw.filter { it.isDigit() }.take(3) },
          label = { Text("رصيد المشروبات المجانية") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_free_drinks_input"),
        )
        OutlinedTextField(
          value = discountStr,
          onValueChange = { raw -> discountStr = raw.filter { it.isDigit() }.take(2) },
          label = { Text("نسبة الحسم الفعّالة % (0 - 50)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_customer_discount_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            fullName.trim(),
            phone.trim(),
            shopName.trim(),
            floor.trim(),
            email.trim(),
            avatarImageUrl.trim(),
            (duesStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
            (balanceStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
            accountStatus,
            (discountStr.toLongOrNull() ?: 0L).coerceIn(0L, 50L),
            (freeDrinksStr.toLongOrNull() ?: 0L).coerceAtLeast(0L),
            (totalOrdersStr.toLongOrNull() ?: 0L).coerceAtLeast(0L),
            (completedOrdersStr.toLongOrNull() ?: 0L).coerceAtLeast(0L),
          )
        },
        enabled = fullName.trim().isNotEmpty(),
        modifier = Modifier.testTag("admin_save_customer_button"),
      ) { Text("حفظ") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("إلغاء") }
    },
  )
}

@Composable
private fun AdminCustomerResetDialog(
  totalCustomers: Int,
  isResetting: Boolean,
  onDismiss: () -> Unit,
  onConfirmReset: (CustomerResetOptions) -> Unit,
) {
  var resetDues by remember { mutableStateOf(true) }
  var resetStatsAndBalances by remember { mutableStateOf(false) }
  var resetLoyaltyCoupons by remember { mutableStateOf(false) }
  var clearOrdersHistory by remember { mutableStateOf(false) }

  val currentOptions =
    CustomerResetOptions(
      resetDues = resetDues,
      resetStatsAndBalances = resetStatsAndBalances,
      resetLoyaltyCoupons = resetLoyaltyCoupons,
      clearOrdersHistory = clearOrdersHistory,
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("تصفير المستحقات وأرقام الزبائن") },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "سيتم تطبيق الخيارات المحددة على جميع الزبائن المسجلين ($totalCustomers زبون):",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ResetCheckboxRow(
          checked = resetDues,
          enabled = !isResetting,
          title = "تصفير المستحقات المتبقية",
          subtitle = "يجعل مستحقات كل زبون 0 ويحوّل الطلبات الآجلة إلى مدفوعة",
          onCheckedChange = { resetDues = it },
          testTag = "reset_option_dues",
        )
        ResetCheckboxRow(
          checked = resetStatsAndBalances,
          enabled = !isResetting,
          title = "تصفير الأرصدة وعدد الطلبات والمكافآت",
          subtitle = "يصفّر الرصيد الإضافي وعدد الطلبات والمكتملة والحسومات والمشروبات المجانية",
          onCheckedChange = { resetStatsAndBalances = it },
          testTag = "reset_option_stats",
        )
        ResetCheckboxRow(
          checked = resetLoyaltyCoupons,
          enabled = !isResetting,
          title = "تصفير أختام بطاقة الولاء (10 طلبات)",
          subtitle = "يعيد عداد الأختام والمكافآت في بطاقة الولاء إلى 0",
          onCheckedChange = { resetLoyaltyCoupons = it },
          testTag = "reset_option_loyalty",
        )
        ResetCheckboxRow(
          checked = clearOrdersHistory,
          enabled = !isResetting,
          title = "حذف سجل الطلبات السابقة",
          subtitle = "يحذف الطلبات القديمة ويصفّر أرقام المبيعات والتحليلات",
          onCheckedChange = { clearOrdersHistory = it },
          testTag = "reset_option_orders",
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmReset(currentOptions) },
        enabled = !isResetting && currentOptions.hasAnySelection(),
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (clearOrdersHistory || resetStatsAndBalances) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          ),
        modifier = Modifier.testTag("confirm_reset_customers_button"),
      ) {
        if (isResetting) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(6.dp))
          Text("جاري التصفير...")
        } else {
          Text("تأكيد التصفير")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isResetting) {
        Text("إلغاء")
      }
    },
  )
}

@Composable
private fun ResetCheckboxRow(
  checked: Boolean,
  enabled: Boolean,
  title: String,
  subtitle: String,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = enabled) { onCheckedChange(!checked) }
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Checkbox(
        checked = checked,
        onCheckedChange = if (enabled) onCheckedChange else null,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminMessagesTab(
  messagesState: UiState<List<CustomerMessage>>,
  onReplyToMessage: (CustomerMessage, String, () -> Unit) -> Unit,
  onMarkMessageRead: (String) -> Unit,
) {
  var replyTarget by remember { mutableStateOf<CustomerMessage?>(null) }

  when (messagesState) {
    is UiState.Loading -> {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(Modifier.fillMaxSize().padding(16.dp)) {
        Text(messagesState.message, color = MaterialTheme.colorScheme.error)
      }
    }
    is UiState.Success -> {
      val messages = messagesState.data
      if (messages.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ChatBubbleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
              )
              Text("لا توجد رسائل من الزبائن بعد", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "ستظهر هنا الرسائل المرسلة من زر المحادثة العائم لدى الزبائن.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("admin_messages_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          itemsIndexed(messages, key = { idx, msg -> msg.id.ifBlank { "msg_$idx" } }) { _, msg ->
            Card(
              shape = RoundedCornerShape(20.dp),
              colors =
                CardDefaults.cardColors(
                  containerColor =
                    if (!msg.readByAdmin) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface
                ),
              modifier = Modifier.fillMaxWidth().testTag("admin_message_card_${msg.id}"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(msg.customerName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                      text =
                        listOfNotNull(
                          msg.shopName.takeIf { it.isNotBlank() },
                          msg.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                          msg.customerPhone.takeIf { it.isNotBlank() },
                          CafeFormatters.formatOrderDateTime(msg.createdAt),
                        ).joinToString(" • "),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (!msg.readByAdmin) {
                    TextButton(
                      onClick = { onMarkMessageRead(msg.id) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(Icons.Filled.MarkChatRead, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("تمت القراءة")
                    }
                  }
                }

                Text(
                  text = msg.text,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )

                if (msg.adminReply.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                      Text(
                        text = "ردك السابق:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      )
                      Text(msg.adminReply, style = MaterialTheme.typography.bodyMedium)
                    }
                  }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                  Button(
                    onClick = { replyTarget = msg },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_reply_button_${msg.id}"),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (msg.adminReply.isBlank()) "رد على الزبون" else "تحديث الرد")
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  replyTarget?.let { target ->
    var replyDraft by remember(target.id) { mutableStateOf(target.adminReply) }
    AlertDialog(
      onDismissRequest = { replyTarget = null },
      title = { Text("الرد على ${target.customerName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "الرسالة: ${target.text}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = replyDraft,
            onValueChange = { if (it.length <= 600) replyDraft = it },
            label = { Text("نص الرد") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("admin_reply_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onReplyToMessage(target, replyDraft) {
              replyTarget = null
            }
          },
          enabled = replyDraft.isNotBlank(),
        ) { Text("إرسال الرد") }
      },
      dismissButton = {
        TextButton(onClick = { replyTarget = null }) { Text("إلغاء") }
      },
    )
  }
}
