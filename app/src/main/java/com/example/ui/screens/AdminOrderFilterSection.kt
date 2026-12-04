package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeOrder
import com.example.data.OrderStatus
import com.example.ui.theme.AmberPending
import com.example.ui.theme.ForestOpen

enum class AdminOrderFilter(
  val label: String,
  val emptyHint: String,
) {
  ACTIVE("الطلبات النشطة", "لا توجد طلبات نشطة قيد العمل حالياً."),
  PENDING("قيد الانتظار", "لا توجد طلبات بانتظار التأكيد."),
  CONFIRMED("تم التأكيد", "لا توجد طلبات مؤكدة بانتظار التحضير."),
  PREPARING("قيد التحضير", "لا توجد طلبات قيد التحضير حالياً."),
  READY("جاهز", "لا توجد طلبات جاهزة للتسليم حالياً."),
  COMPLETED("مكتمل", "لا توجد طلبات مكتملة بعد."),
  CANCELLED("ملغي", "لا توجد طلبات ملغاة."),
  ALL("كل الطلبات", "لم يتم تسجيل أي طلبات بعد."),
}

data class AdminOrderCounts(
  val active: Int = 0,
  val pending: Int = 0,
  val confirmed: Int = 0,
  val preparing: Int = 0,
  val ready: Int = 0,
  val completed: Int = 0,
  val cancelled: Int = 0,
  val all: Int = 0,
) {
  fun countFor(filter: AdminOrderFilter): Int =
    when (filter) {
      AdminOrderFilter.ACTIVE -> active
      AdminOrderFilter.PENDING -> pending
      AdminOrderFilter.CONFIRMED -> confirmed
      AdminOrderFilter.PREPARING -> preparing
      AdminOrderFilter.READY -> ready
      AdminOrderFilter.COMPLETED -> completed
      AdminOrderFilter.CANCELLED -> cancelled
      AdminOrderFilter.ALL -> all
    }
}

object AdminOrderFilterLogic {
  fun computeCounts(orders: List<CafeOrder>): AdminOrderCounts {
    var pending = 0
    var confirmed = 0
    var preparing = 0
    var ready = 0
    var completed = 0
    var cancelled = 0

    for (order in orders) {
      when (OrderStatus.fromRaw(order.status)) {
        OrderStatus.PENDING -> pending++
        OrderStatus.CONFIRMED -> confirmed++
        OrderStatus.PREPARING -> preparing++
        OrderStatus.READY -> ready++
        OrderStatus.COMPLETED -> completed++
        OrderStatus.CANCELLED -> cancelled++
      }
    }

    return AdminOrderCounts(
      active = pending + confirmed + preparing + ready,
      pending = pending,
      confirmed = confirmed,
      preparing = preparing,
      ready = ready,
      completed = completed,
      cancelled = cancelled,
      all = orders.size,
    )
  }

  fun filterOrders(
    orders: List<CafeOrder>,
    filter: AdminOrderFilter,
    searchQuery: String = "",
  ): List<CafeOrder> {
    val cleanQuery = searchQuery.trim()
    return orders.filter { order ->
      val status = OrderStatus.fromRaw(order.status)
      val matchesStatus =
        when (filter) {
          AdminOrderFilter.ACTIVE ->
            status != OrderStatus.COMPLETED && status != OrderStatus.CANCELLED
          AdminOrderFilter.PENDING -> status == OrderStatus.PENDING
          AdminOrderFilter.CONFIRMED -> status == OrderStatus.CONFIRMED
          AdminOrderFilter.PREPARING -> status == OrderStatus.PREPARING
          AdminOrderFilter.READY -> status == OrderStatus.READY
          AdminOrderFilter.COMPLETED -> status == OrderStatus.COMPLETED
          AdminOrderFilter.CANCELLED -> status == OrderStatus.CANCELLED
          AdminOrderFilter.ALL -> true
        }
      if (!matchesStatus) return@filter false

      if (cleanQuery.isEmpty()) return@filter true

      order.customerName.contains(cleanQuery, ignoreCase = true) ||
        order.customerPhone.contains(cleanQuery, ignoreCase = true) ||
        order.shopName.contains(cleanQuery, ignoreCase = true) ||
        order.floor.contains(cleanQuery, ignoreCase = true) ||
        order.itemsSummary.contains(cleanQuery, ignoreCase = true) ||
        order.note.contains(cleanQuery, ignoreCase = true) ||
        order.id.contains(cleanQuery, ignoreCase = true)
    }
  }
}

@Composable
fun AdminWorkflowSummaryRow(
  counts: AdminOrderCounts,
  selectedFilter: AdminOrderFilter,
  onSelectFilter: (AdminOrderFilter) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    WorkflowMetricCard(
      label = "انتظار",
      count = counts.pending,
      selected = selectedFilter == AdminOrderFilter.PENDING,
      accentColor = AmberPending,
      onClick = {
        onSelectFilter(
          if (selectedFilter == AdminOrderFilter.PENDING) AdminOrderFilter.ACTIVE
          else AdminOrderFilter.PENDING
        )
      },
      modifier = Modifier.weight(1f).testTag("admin_metric_pending"),
    )
    WorkflowMetricCard(
      label = "تحضير",
      count = counts.preparing,
      selected = selectedFilter == AdminOrderFilter.PREPARING,
      accentColor = MaterialTheme.colorScheme.primary,
      onClick = {
        onSelectFilter(
          if (selectedFilter == AdminOrderFilter.PREPARING) AdminOrderFilter.ACTIVE
          else AdminOrderFilter.PREPARING
        )
      },
      modifier = Modifier.weight(1f).testTag("admin_metric_preparing"),
    )
    WorkflowMetricCard(
      label = "جاهز",
      count = counts.ready,
      selected = selectedFilter == AdminOrderFilter.READY,
      accentColor = ForestOpen,
      onClick = {
        onSelectFilter(
          if (selectedFilter == AdminOrderFilter.READY) AdminOrderFilter.ACTIVE
          else AdminOrderFilter.READY
        )
      },
      modifier = Modifier.weight(1f).testTag("admin_metric_ready"),
    )
    WorkflowMetricCard(
      label = "مكتمل",
      count = counts.completed,
      selected = selectedFilter == AdminOrderFilter.COMPLETED,
      accentColor = MaterialTheme.colorScheme.secondary,
      onClick = {
        onSelectFilter(
          if (selectedFilter == AdminOrderFilter.COMPLETED) AdminOrderFilter.ACTIVE
          else AdminOrderFilter.COMPLETED
        )
      },
      modifier = Modifier.weight(1f).testTag("admin_metric_completed"),
    )
  }
}

@Composable
private fun WorkflowMetricCard(
  label: String,
  count: Int,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(16.dp)
  Surface(
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surface,
    shape = shape,
    tonalElevation = if (selected) 3.dp else 1.dp,
    border =
      if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
      else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    modifier =
      modifier
        .clip(shape)
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "$count",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = if (selected) MaterialTheme.colorScheme.primary else accentColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOrderFilterControls(
  selectedFilter: AdminOrderFilter,
  counts: AdminOrderCounts,
  searchQuery: String,
  filteredCount: Int,
  onSelectFilter: (AdminOrderFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchQueryChange,
      placeholder = { Text("ابحث بالاسم، المحل، الطابق، الصنف أو الملاحظة...") },
      leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(
            onClick = { onSearchQueryChange("") },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_order_search_clear"),
          ) {
            Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_order_search_input"),
    )

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(vertical = 2.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_status_filter_row"),
    ) {
      items(AdminOrderFilter.entries) { filter ->
        val count = counts.countFor(filter)
        val isSelected = selectedFilter == filter
        FilterChip(
          selected = isSelected,
          onClick = { onSelectFilter(filter) },
          leadingIcon = {
            val icon =
              when (filter) {
                AdminOrderFilter.PENDING -> Icons.Filled.Schedule
                AdminOrderFilter.READY -> Icons.Filled.NotificationsActive
                AdminOrderFilter.COMPLETED -> Icons.Filled.DoneAll
                AdminOrderFilter.ACTIVE -> Icons.Filled.LocalCafe
                else -> Icons.Filled.FilterList
              }
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text("${filter.label} ($count)") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
            ),
          modifier = Modifier.testTag("admin_filter_${filter.name.lowercase()}"),
        )
      }
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text =
          if (searchQuery.isBlank()) {
            "عرض $filteredCount في: ${selectedFilter.label}"
          } else {
            "عرض $filteredCount نتيجة ضمن: ${selectedFilter.label}"
          },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 8.dp).testTag("admin_filtered_count_label"),
      )

      if (selectedFilter != AdminOrderFilter.ACTIVE || searchQuery.isNotBlank()) {
        TextButton(
          onClick = {
            onSelectFilter(AdminOrderFilter.ACTIVE)
            onSearchQueryChange("")
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_filter_reset_button"),
        ) {
          Text("إعادة ضبط")
        }
      }
    }
  }
}

@Composable
fun AdminEmptyFilterCard(
  selectedFilter: AdminOrderFilter,
  hasAnyOrders: Boolean,
  searchQuery: String,
  onResetFilter: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("admin_empty_filter_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.LocalCafe,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(36.dp),
      )
      Text(
        text =
          if (searchQuery.isNotBlank()) "لا توجد طلبات تطابق \"$searchQuery\"."
          else selectedFilter.emptyHint,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (hasAnyOrders && (selectedFilter != AdminOrderFilter.ALL || searchQuery.isNotBlank())) {
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = onResetFilter,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_empty_reset_button"),
        ) {
          Text(
            if (searchQuery.isNotBlank()) "مسح البحث وعرض النشطة"
            else "عرض جميع الطلبات"
          )
        }
      }
    }
  }
}
