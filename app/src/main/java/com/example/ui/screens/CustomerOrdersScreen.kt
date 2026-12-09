package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AccountStatusBadge
import com.example.ui.components.CafeImage
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.RealTimeActiveOrderCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerOrdersScreen(
  cafeConfig: CafeConfig,
  userProfileState: UiState<UserProfile?>,
  ordersState: UiState<List<CafeOrder>>,
  cancellingOrderIds: Set<String> = emptySet(),
  onUpdateProfile: (String, String, String, String, () -> Unit) -> Unit,
  onCancelOrder: (String) -> Unit,
  onTrackOrder: (String) -> Unit,
  onReorder: (CafeOrder) -> Unit = {},
  onOpenProfile: (() -> Unit)? = null,
) {
  var showEditProfile by remember { mutableStateOf(false) }
  val profile = (userProfileState as? UiState.Success)?.data
  val activeOrder =
    remember(ordersState) {
      val list = (ordersState as? UiState.Success)?.data.orEmpty()
      list.firstOrNull {
        val s = OrderStatus.fromRaw(it.status)
        s != OrderStatus.COMPLETED && s != OrderStatus.CANCELLED
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Account Balance & Dues Summary Card
    item(key = "customer_balance_card", contentType = "balance_card") {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("customer_balance_card"),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              val avatarKey = profile?.avatarImageUrl
              if (!avatarKey.isNullOrBlank()) {
                CafeImage(
                  imageKey = avatarKey,
                  contentDescription = profile.fullName,
                  targetSizePx = 200,
                  modifier = Modifier.size(46.dp).clip(CircleShape),
                )
              } else {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(22.dp),
                  )
                }
              }
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = profile?.fullName?.ifBlank { "زبون المقهى" } ?: "زبون المقهى",
                  style = MaterialTheme.typography.titleLarge,
                )
                val details =
                  remember(profile?.phone, profile?.shopName, profile?.floor) {
                    listOfNotNull(
                      profile?.phone?.takeIf { it.isNotBlank() },
                      profile?.shopName?.takeIf { it.isNotBlank() },
                      profile?.floor?.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                    ).joinToString(" • ")
                  }
                Text(
                  text = details.ifBlank { "يرجى استكمال البيانات" },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            IconButton(
              onClick = {
                if (onOpenProfile != null) onOpenProfile() else showEditProfile = true
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_profile_button"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "تعديل البيانات")
            }
          }

          Spacer(Modifier.height(14.dp))

          val accountStatus = AccountStatus.fromRaw(profile?.accountStatus)
          val dues = profile?.outstandingDues ?: 0.0
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = "المستحقات المتبقية",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = CafeFormatters.formatPrice(dues, cafeConfig.currencyLabel),
                  style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                )
              }
              AccountStatusBadge(status = accountStatus)
            }
          }

          Spacer(Modifier.height(10.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "إجمالي الطلبات: ${profile?.totalOrders ?: 0}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(end = 12.dp),
            )
            Text(
              text = "المكتملة: ${profile?.completedOrders ?: 0}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Orders Stream
    when (ordersState) {
      is UiState.Loading -> {
        item(key = "orders_loading", contentType = "loading") {
          Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item(key = "orders_error", contentType = "error") {
          Text(
            text = ordersState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      }
      is UiState.Success -> {
        val orders = ordersState.data

        if (activeOrder != null) {
          item(key = "active_order_tracker_card", contentType = "active_order_tracker") {
            RealTimeActiveOrderCard(
              order = activeOrder,
              currencyLabel = cafeConfig.currencyLabel,
              onTrackDetails = { onTrackOrder(activeOrder.id) },
              onCancelOrder = { onCancelOrder(activeOrder.id) },
              isCancelling = activeOrder.id in cancellingOrderIds,
            )
          }
        }

        item(key = "orders_history_header", contentType = "section_header") {
          Text("سجل الطلبات", style = MaterialTheme.typography.titleLarge)
        }

        if (orders.isEmpty()) {
          item(key = "empty_orders_card", contentType = "empty_state") {
            Card(
              shape = RoundedCornerShape(20.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("لا توجد طلبات بعد", style = MaterialTheme.typography.titleMedium)
                Text(
                  "ستظهر طلباتك ومتابعة حالتها مباشرة هنا.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(orders, key = { it.id }, contentType = { "customer_order_card" }) { order ->
            val status = OrderStatus.fromRaw(order.status)
            val payStatus = PaymentStatus.fromRaw(order.paymentStatus)
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onTrackOrder(order.id) }
                  .testTag("order_history_card_${order.id}"),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Schedule,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = "تاريخ ووقت الطلب: ${CafeFormatters.formatOrderDateTime(order.createdAt)}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  OrderStatusBadge(status = status)
                }
                Spacer(Modifier.height(8.dp))
                Text(order.itemsSummary, style = MaterialTheme.typography.titleMedium)
                if (order.shopName.isNotBlank() || order.floor.isNotBlank()) {
                  Spacer(Modifier.height(4.dp))
                  Text(
                    text =
                      listOfNotNull(
                        order.shopName.takeIf { it.isNotBlank() },
                        order.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                      ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (order.note.isNotBlank()) {
                  Spacer(Modifier.height(4.dp))
                  Text(
                    text = "ملاحظة: ${order.note}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (order.statusNote.isNotBlank()) {
                  Spacer(Modifier.height(4.dp))
                  Text(
                    text = "رسالة المقهى: ${order.statusNote}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "${CafeFormatters.formatPrice(order.totalAmount, cafeConfig.currencyLabel)} • ${payStatus.label}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(end = 8.dp),
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (status == OrderStatus.PENDING) {
                      val isCancelling = order.id in cancellingOrderIds
                      OutlinedButton(
                        onClick = { onCancelOrder(order.id) },
                        enabled = !isCancelling,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        if (isCancelling) {
                          CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                          )
                          Spacer(Modifier.width(6.dp))
                          Text("جاري الإلغاء...")
                        } else {
                          Text("إلغاء")
                        }
                      }
                    }
                    if (order.items.isNotEmpty()) {
                      FilledTonalButton(
                        onClick = { onReorder(order) },
                        enabled = cafeConfig.open,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier =
                          Modifier.minimumInteractiveComponentSize()
                            .testTag("reorder_button_${order.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Replay,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("إعادة الطلب", style = MaterialTheme.typography.labelLarge)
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

  if (showEditProfile && profile != null) {
    var nameInput by remember(profile) { mutableStateOf(profile.fullName) }
    var phoneInput by remember(profile) { mutableStateOf(profile.phone) }
    var shopInput by remember(profile) { mutableStateOf(profile.shopName) }
    var floorInput by remember(profile) { mutableStateOf(profile.floor) }
    AlertDialog(
      onDismissRequest = { showEditProfile = false },
      title = { Text("بيانات الزبون والمحل") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("اسم الشخص (إجباري)") },
            singleLine = true,
          )
          OutlinedTextField(
            value = phoneInput,
            onValueChange = { phoneInput = it },
            label = { Text("رقم الهاتف (إجباري)") },
            singleLine = true,
          )
          OutlinedTextField(
            value = shopInput,
            onValueChange = { shopInput = it },
            label = { Text("اسم المحل (إجباري)") },
            singleLine = true,
          )
          OutlinedTextField(
            value = floorInput,
            onValueChange = { floorInput = it },
            label = { Text("الطابق (إجباري)") },
            singleLine = true,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateProfile(nameInput, phoneInput, shopInput, floorInput) { showEditProfile = false }
          },
          enabled =
            nameInput.isNotBlank() &&
              phoneInput.isNotBlank() &&
              shopInput.isNotBlank() &&
              floorInput.isNotBlank(),
        ) {
          Text("حفظ")
        }
      },
      dismissButton = {
        TextButton(onClick = { showEditProfile = false }) { Text("إلغاء") }
      },
    )
  }
}
