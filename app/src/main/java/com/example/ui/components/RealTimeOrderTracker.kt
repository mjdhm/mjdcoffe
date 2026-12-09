package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeFormatters
import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.ui.screens.OrderStatusStepIndicator
import com.example.ui.screens.OrderStatusTrackerLogic
import com.example.ui.theme.AmberPending
import com.example.ui.theme.ForestOpen

@Composable
fun RealTimeOrderTrackingSection(
  activeOrderState: UiState<CafeOrder?>,
  currencyLabel: String,
  onTrackDetails: (String) -> Unit,
  onCancelOrder: (String) -> Unit,
  cancellingOrderIds: Set<String> = emptySet(),
  modifier: Modifier = Modifier,
) {
  val activeOrder = (activeOrderState as? UiState.Success)?.data
  val errorMessage = (activeOrderState as? UiState.Error)?.message

  Column(modifier = modifier.fillMaxWidth().testTag("realtime_order_tracker_section")) {
    AnimatedVisibility(
      visible = activeOrder != null,
      enter = fadeIn(tween(240)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
      exit = fadeOut(tween(200)) + shrinkVertically(),
    ) {
      if (activeOrder != null) {
        RealTimeActiveOrderCard(
          order = activeOrder,
          currencyLabel = currencyLabel,
          onTrackDetails = { onTrackDetails(activeOrder.id) },
          onCancelOrder = { onCancelOrder(activeOrder.id) },
          isCancelling = activeOrder.id in cancellingOrderIds,
        )
      }
    }

    AnimatedVisibility(visible = activeOrder == null && !errorMessage.isNullOrBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("realtime_order_tracker_error"),
      ) {
        Text(
          text = errorMessage.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(14.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RealTimeActiveOrderCard(
  order: CafeOrder,
  currencyLabel: String,
  onTrackDetails: () -> Unit,
  onCancelOrder: () -> Unit,
  isCancelling: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val currentStatus = OrderStatus.fromRaw(order.status)
  val tracking = OrderStatusTrackerLogic.evaluateProgress(currentStatus)
  val animatedProgressState =
    animateFloatAsState(
      targetValue = tracking.progressFraction,
      animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      label = "realtime_order_progress",
    )

  val stageMessage =
    when (currentStatus) {
      OrderStatus.PENDING -> "وصل طلبك للمقهى — بانتظار تأكيد الباريستا"
      OrderStatus.CONFIRMED -> "تم تأكيد طلبك وسيبدأ التحضير خلال لحظات"
      OrderStatus.PREPARING -> "الباريستا يحضّر مشروباتك الآن"
      OrderStatus.READY -> "طلبك جاهز للاستلام أو التوصيل لمحلك!"
      OrderStatus.COMPLETED -> "تم تسليم الطلب بنجاح"
      OrderStatus.CANCELLED -> "تم إلغاء الطلب"
    }

  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
  val cardBrush =
    androidx.compose.runtime.remember(primaryContainer, secondaryContainer) {
      Brush.verticalGradient(
        colors =
          listOf(
            primaryContainer,
            secondaryContainer.copy(alpha = 0.72f),
          )
      )
    }
  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = primaryContainer),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (currentStatus == OrderStatus.READY) ForestOpen.copy(alpha = 0.5f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onTrackDetails)
        .testTag("active_order_tracker"),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(cardBrush)
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          LiveFirestoreSyncPill(status = currentStatus)
          OrderStatusBadge(status = currentStatus)
        }

        AnimatedContent(
          targetState = stageMessage,
          transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
          label = "realtime_stage_headline",
        ) { headline ->
          Text(
            text = headline,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }

        LinearProgressIndicator(
          progress = { animatedProgressState.value },
          color =
            when (currentStatus) {
              OrderStatus.READY -> ForestOpen
              OrderStatus.PENDING -> AmberPending
              else -> MaterialTheme.colorScheme.primary
            },
          trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
          strokeCap = StrokeCap.Round,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(999.dp))
              .testTag("realtime_order_progress"),
        )

        OrderStatusStepIndicator(
          currentStatus = currentStatus,
          modifier = Modifier.fillMaxWidth(),
        )

        if (order.statusNote.isNotBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("realtime_order_status_note"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = order.statusNote,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = order.itemsSummary,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "#${order.id.take(8).uppercase()} • ${CafeFormatters.formatOrderDateTime(order.createdAt)}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
          }
          if (order.shopName.isNotBlank() || order.floor.isNotBlank()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.LocalShipping,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text =
                  listOfNotNull(
                    order.shopName.takeIf { it.isNotBlank() },
                    order.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                  ).joinToString(" • "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "الإجمالي: ${CafeFormatters.formatPrice(order.totalAmount, currencyLabel)}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(end = 8.dp),
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (currentStatus == OrderStatus.PENDING) {
              OutlinedButton(
                onClick = onCancelOrder,
                enabled = !isCancelling,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("cancel_active_order_button"),
              ) {
                if (isCancelling) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.error,
                  )
                  Spacer(Modifier.width(6.dp))
                  Text("جاري الإلغاء...")
                } else {
                  Text("إلغاء")
                }
              }
            }
            Button(
              onClick = onTrackDetails,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("track_live_order_button"),
            ) {
              Text("تتبع مباشر")
              Spacer(Modifier.width(4.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LiveFirestoreSyncPill(
  status: OrderStatus,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "live_order_pulse")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.85f,
      targetValue = 1.25f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_scale",
    )
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.55f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )
  val dotColor =
    when (status) {
      OrderStatus.READY -> ForestOpen
      OrderStatus.PENDING -> AmberPending
      else -> MaterialTheme.colorScheme.primary
    }

  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    shape = RoundedCornerShape(50),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(9.dp)
            .scale(pulseScale)
            .alpha(pulseAlpha)
            .clip(CircleShape)
            .background(dotColor),
      )
      Text(
        text = "تحديث مباشر",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
