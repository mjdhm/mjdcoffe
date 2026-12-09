package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeFormatters
import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.ui.components.OrderStatusBadge
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CrimsonClosed
import com.example.ui.theme.ForestOpen

data class OrderStageInfo(
  val status: OrderStatus,
  val title: String,
  val subtitle: String,
)

data class OrderTrackingProgress(
  val activeStepIndex: Int,
  val progressFraction: Float,
  val isCancelled: Boolean,
)

object OrderStatusTrackerLogic {
  val orderedStages: List<OrderStageInfo> =
    listOf(
      OrderStageInfo(
        status = OrderStatus.PENDING,
        title = "قيد الانتظار",
        subtitle = "تم استلام الطلب — بانتظار تأكيد المقهى.",
      ),
      OrderStageInfo(
        status = OrderStatus.CONFIRMED,
        title = "تم التأكيد",
        subtitle = "وافق الباريستا على طلبك وأدرجه في قائمة التحضير.",
      ),
      OrderStageInfo(
        status = OrderStatus.PREPARING,
        title = "قيد التحضير",
        subtitle = "يتم الآن تحضير مشروباتك وطلبك طازجاً.",
      ),
      OrderStageInfo(
        status = OrderStatus.READY,
        title = "جاهز للاستلام",
        subtitle = "طلبك جاهز للاستلام أو التوصيل إلى محلك!",
      ),
      OrderStageInfo(
        status = OrderStatus.COMPLETED,
        title = "مكتمل",
        subtitle = "تم التسليم — أُضيفت نقطة ولاء لحسابك.",
      ),
    )

  fun evaluateProgress(status: OrderStatus): OrderTrackingProgress {
    if (status == OrderStatus.CANCELLED) {
      return OrderTrackingProgress(
        activeStepIndex = -1,
        progressFraction = 0f,
        isCancelled = true,
      )
    }
    val idx = orderedStages.indexOfFirst { it.status == status }.coerceAtLeast(0)
    val fraction = ((idx + 1).toFloat() / orderedStages.size.toFloat()).coerceIn(0f, 1f)
    return OrderTrackingProgress(
      activeStepIndex = idx,
      progressFraction = fraction,
      isCancelled = false,
    )
  }
}

@Composable
fun OrderStatusTrackerScreen(
  orderState: UiState<CafeOrder?>,
  currencyLabel: String,
  cafeOpen: Boolean = true,
  cancellingOrderIds: Set<String> = emptySet(),
  onCancelOrder: (String) -> Unit,
  onReorder: (CafeOrder) -> Unit = {},
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  Column(modifier = modifier.fillMaxSize().testTag("order_status_tracker_screen")) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("tracker_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "العودة إلى الطلبات",
        )
      }
      Spacer(Modifier.width(4.dp))
      Text(
        text = "متابعة حالة الطلب مباشرة",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.weight(1f),
      )
    }

    when (orderState) {
      is UiState.Loading -> {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(
            text = orderState.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
      is UiState.Success -> {
        val order = orderState.data
        if (order == null) {
          Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
              text = "تفاصيل الطلب غير متوفرة.",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          return
        }

        val currentStatus = OrderStatus.fromRaw(order.status)
        val payStatus = PaymentStatus.fromRaw(order.paymentStatus)
        val tracking = OrderStatusTrackerLogic.evaluateProgress(currentStatus)
        val animatedProgressState =
          animateFloatAsState(
            targetValue = tracking.progressFraction,
            animationSpec = tween(durationMillis = 500),
            label = "order_progress_anim",
          )

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item {
            Card(
              shape = RoundedCornerShape(24.dp),
              colors =
                CardDefaults.cardColors(
                  containerColor =
                    if (tracking.isCancelled) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                ),
              modifier = Modifier.fillMaxWidth().testTag("tracker_status_banner"),
            ) {
              Column(modifier = Modifier.padding(20.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                      text = "طلب #${order.id.take(8).uppercase()}",
                      style = MaterialTheme.typography.labelLarge,
                      color =
                        if (tracking.isCancelled) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                    Text(
                      text = "تاريخ ووقت الطلب: ${CafeFormatters.formatOrderDateTime(order.createdAt)}",
                      style = MaterialTheme.typography.bodyMedium,
                    )
                  }
                  OrderStatusBadge(status = currentStatus)
                }

                Spacer(Modifier.height(14.dp))

                if (tracking.isCancelled) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Filled.Cancel,
                      contentDescription = "طلب ملغي",
                      tint = CrimsonClosed,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                      text = "تم إلغاء هذا الطلب.",
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                  }
                } else {
                  LinearProgressIndicator(
                    progress = { animatedProgressState.value },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                    strokeCap = StrokeCap.Round,
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("order_status_progress_bar"),
                  )
                  Spacer(Modifier.height(14.dp))
                  OrderStatusStepIndicator(
                    currentStatus = currentStatus,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }

                if (order.statusNote.isNotBlank()) {
                  Spacer(Modifier.height(12.dp))
                  Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = "تحديث المقهى: ${order.statusNote}",
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                      modifier = Modifier.padding(10.dp),
                    )
                  }
                }
              }
            }
          }

          if (!tracking.isCancelled) {
            item {
              Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("tracker_timeline_card"),
              ) {
                Column(
                  modifier = Modifier.padding(18.dp),
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  Text("مراحل تحضير الطلب", style = MaterialTheme.typography.titleLarge)

                  OrderStatusTrackerLogic.orderedStages.forEachIndexed { idx, stage ->
                    val isCompleted = idx < tracking.activeStepIndex
                    val isActive = idx == tracking.activeStepIndex
                    val stageIcon = statusIconFor(stage.status)
                    val badgeColor =
                      when {
                        isActive && stage.status == OrderStatus.READY -> ForestOpen
                        isActive && stage.status == OrderStatus.PENDING -> AmberPending
                        isActive || isCompleted -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceVariant
                      }
                    val iconTint =
                      when {
                        isActive || isCompleted -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                      }

                    Row(
                      modifier = Modifier.fillMaxWidth().testTag("tracker_stage_${stage.status.name}"),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(badgeColor),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = stageIcon,
                          contentDescription = stage.title,
                          tint = iconTint,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                      Spacer(Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = stage.title,
                          style =
                            MaterialTheme.typography.titleMedium.copy(
                              fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            ),
                          color =
                            if (isActive || isCompleted) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = stage.subtitle,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      if (isActive) {
                        Surface(
                          color = MaterialTheme.colorScheme.secondaryContainer,
                          shape = RoundedCornerShape(8.dp),
                        ) {
                          Text(
                            text = "الآن",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          item {
            Card(
              shape = RoundedCornerShape(22.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth().testTag("tracker_items_card"),
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text("تفاصيل الطلب", style = MaterialTheme.typography.titleLarge)

                Text(
                  text = "تاريخ ووقت الطلب: ${CafeFormatters.formatOrderDateTime(order.createdAt)}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (order.shopName.isNotBlank() || order.floor.isNotBlank()) {
                  Text(
                    text =
                      "التوصيل إلى: " +
                        listOfNotNull(
                          order.shopName.takeIf { it.isNotBlank() },
                          order.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                        ).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }

                if (order.items.isNotEmpty()) {
                  order.items.forEach { item ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "${item.quantity}× ${item.name}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                      )
                      Text(
                        text = CafeFormatters.formatPrice(item.unitPrice * item.quantity, currencyLabel),
                        style = MaterialTheme.typography.bodyLarge,
                      )
                    }
                  }
                } else {
                  Text(order.itemsSummary, style = MaterialTheme.typography.bodyLarge)
                }

                if (order.note.isNotBlank()) {
                  Text(
                    text = "ملاحظة خاصة: ${order.note}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "المجموع الفرعي",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Text(
                    text = CafeFormatters.formatPrice(order.subtotal, currencyLabel),
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
                if (order.discountAmount > 0.0) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "الحسم المكتسب",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    Text(
                      text = "-${CafeFormatters.formatPrice(order.discountAmount, currencyLabel)}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "الإجمالي (${payStatus.label})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Text(
                    text = CafeFormatters.formatPrice(order.totalAmount, currencyLabel),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }

                if (currentStatus == OrderStatus.PENDING) {
                  val isCancelling = order.id in cancellingOrderIds
                  Spacer(Modifier.height(6.dp))
                  OutlinedButton(
                    onClick = { onCancelOrder(order.id) },
                    enabled = !isCancelling,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("tracker_cancel_button"),
                  ) {
                    if (isCancelling) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.error,
                      )
                      Spacer(Modifier.width(8.dp))
                      Text("جاري إلغاء الطلب...")
                    } else {
                      Text("إلغاء الطلب")
                    }
                  }
                } else if (!currentStatus.isActive() && order.items.isNotEmpty()) {
                  Spacer(Modifier.height(6.dp))
                  FilledTonalButton(
                    onClick = { onReorder(order) },
                    enabled = cafeOpen,
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("tracker_reorder_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Replay,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("إعادة الطلب بنفس التفاصيل")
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

@Composable
fun OrderStatusStepIndicator(
  currentStatus: OrderStatus,
  modifier: Modifier = Modifier,
) {
  val steps = listOf(OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.PREPARING, OrderStatus.READY)
  val activeIndex =
    when (currentStatus) {
      OrderStatus.COMPLETED -> steps.lastIndex
      OrderStatus.CANCELLED -> -1
      else -> steps.indexOf(currentStatus).coerceAtLeast(0)
    }

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    steps.forEachIndexed { idx, step ->
      val reached = idx <= activeIndex
      val isCurrent = idx == activeIndex
      val label =
        when (step) {
          OrderStatus.PENDING -> "انتظار"
          OrderStatus.CONFIRMED -> "تأكيد"
          OrderStatus.PREPARING -> "تحضير"
          OrderStatus.READY -> "جاهز"
          else -> step.label
        }
      val stepColor =
        when {
          isCurrent && step == OrderStatus.READY -> ForestOpen
          isCurrent && step == OrderStatus.PENDING -> AmberPending
          reached -> MaterialTheme.colorScheme.primary
          else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f),
      ) {
        Box(
          modifier = Modifier.size(30.dp).clip(CircleShape).background(stepColor),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = statusIconFor(step),
            contentDescription = label,
            tint =
              if (reached) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
        Spacer(Modifier.height(4.dp))
        Text(
          text = label,
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            ),
          color =
            if (reached) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun statusIconFor(status: OrderStatus): ImageVector =
  when (status) {
    OrderStatus.PENDING -> Icons.Filled.Schedule
    OrderStatus.CONFIRMED -> Icons.Filled.CheckCircle
    OrderStatus.PREPARING -> Icons.Filled.LocalCafe
    OrderStatus.READY -> Icons.Filled.NotificationsActive
    OrderStatus.COMPLETED -> Icons.Filled.Verified
    OrderStatus.CANCELLED -> Icons.Filled.Cancel
  }
