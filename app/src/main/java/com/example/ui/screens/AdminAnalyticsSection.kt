package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.ForestOpen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AnalyticsPeriod(val label: String) {
  TODAY("اليوم"),
  WEEK("آخر 7 أيام"),
  MONTH("آخر 30 يوماً"),
  ALL("الكل"),
}

data class TopProductStat(
  val key: String,
  val name: String,
  val unitsSold: Long,
  val orderCount: Int,
  val revenue: Double,
)

data class DailyVolumePoint(
  val dayKey: Long,
  val label: String,
  val orderCount: Int,
  val unitsCount: Long,
  val revenue: Double,
)

data class CafeAnalyticsSummary(
  val totalOrdersInRange: Int,
  val validOrdersCount: Int,
  val completedOrdersCount: Int,
  val cancelledOrdersCount: Int,
  val totalUnitsSold: Long,
  val grossSales: Double,
  val totalDiscounts: Double,
  val netSales: Double,
  val estimatedProfit: Double,
  val estimatedCost: Double,
  val collectedPaidSales: Double,
  val pendingAndTabSales: Double,
  val averageOrderValue: Double,
  val completionRatePercent: Int,
  val topProducts: List<TopProductStat>,
  val dailySeries: List<DailyVolumePoint>,
)

object AdminAnalyticsLogic {
  private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

  fun computeAnalytics(
    orders: List<CafeOrder>,
    period: AnalyticsPeriod,
    profitMarginPercent: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): CafeAnalyticsSummary {
    val cutoffMs =
      when (period) {
        AnalyticsPeriod.TODAY -> {
          Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }.timeInMillis
        }
        AnalyticsPeriod.WEEK -> nowMs - 7L * ONE_DAY_MS
        AnalyticsPeriod.MONTH -> nowMs - 30L * ONE_DAY_MS
        AnalyticsPeriod.ALL -> 0L
      }

    val ordersInRange =
      orders.filter { order ->
        if (period == AnalyticsPeriod.ALL) true
        else {
          val orderMs = order.createdAt?.toDate()?.time ?: nowMs
          orderMs >= cutoffMs
        }
      }

    val validOrders = ordersInRange.filter { OrderStatus.fromRaw(it.status) != OrderStatus.CANCELLED }
    val completedCount = validOrders.count { OrderStatus.fromRaw(it.status) == OrderStatus.COMPLETED }
    val cancelledCount = ordersInRange.size - validOrders.size

    val grossSales = validOrders.sumOf { it.subtotal.coerceAtLeast(0.0) }
    val totalDiscounts = validOrders.sumOf { it.discountAmount.coerceAtLeast(0.0) }
    val netSales = validOrders.sumOf { it.totalAmount.coerceAtLeast(0.0) }

    val safeMargin = profitMarginPercent.coerceIn(5, 95) / 100.0
    val estimatedProfit = netSales * safeMargin
    val estimatedCost = (netSales - estimatedProfit).coerceAtLeast(0.0)

    val collectedPaid =
      validOrders
        .filter { PaymentStatus.fromRaw(it.paymentStatus) == PaymentStatus.PAID }
        .sumOf { it.totalAmount.coerceAtLeast(0.0) }
    val pendingAndTab = (netSales - collectedPaid).coerceAtLeast(0.0)

    val totalUnits =
      validOrders.sumOf { order ->
        if (order.items.isNotEmpty()) {
          order.items.sumOf { it.quantity.coerceAtLeast(1L) }
        } else {
          1L
        }
      }

    val averageOrder = if (validOrders.isNotEmpty()) netSales / validOrders.size else 0.0
    val completionRate =
      if (validOrders.isNotEmpty()) ((completedCount * 100.0) / validOrders.size).toInt().coerceIn(0, 100)
      else 0

    // Aggregate top-selling products
    data class MutableProductAcc(
      val key: String,
      var name: String,
      var unitsSold: Long = 0L,
      val orderIds: MutableSet<String> = mutableSetOf(),
      var revenue: Double = 0.0,
    )

    val productMap = linkedMapOf<String, MutableProductAcc>()
    validOrders.forEachIndexed { orderIdx, order ->
      val orderUniqueKey = order.id.ifBlank { "order_$orderIdx" }
      order.items.forEach { item ->
        val cleanName = item.name.trim().ifBlank { "صنف غير محدد" }
        val key = item.menuItemId.trim().ifBlank { cleanName.lowercase(Locale.ROOT) }
        val qty = item.quantity.coerceAtLeast(1L)
        val itemRevenue = item.unitPrice.coerceAtLeast(0.0) * qty
        val acc = productMap.getOrPut(key) { MutableProductAcc(key = key, name = cleanName) }
        acc.unitsSold += qty
        acc.orderIds.add(orderUniqueKey)
        acc.revenue += itemRevenue
      }
    }

    val topProducts =
      productMap.values
        .map {
          TopProductStat(
            key = it.key,
            name = it.name,
            unitsSold = it.unitsSold,
            orderCount = it.orderIds.size,
            revenue = it.revenue,
          )
        }
        .sortedWith(compareByDescending<TopProductStat> { it.unitsSold }.thenByDescending { it.revenue })

    // Aggregate daily sales volume series (reuse single Calendar to handle thousands of orders fast)
    val dayLabelFmt = SimpleDateFormat("d MMM", Locale("ar"))
    val dayCal = Calendar.getInstance()
    data class MutableDayAcc(
      val dayKey: Long,
      val label: String,
      var orders: Int = 0,
      var units: Long = 0L,
      var revenue: Double = 0.0,
    )
    val dayMap = linkedMapOf<Long, MutableDayAcc>()
    validOrders.forEach { order ->
      val ms = order.createdAt?.toDate()?.time ?: nowMs
      dayCal.timeInMillis = ms
      dayCal.set(Calendar.HOUR_OF_DAY, 0)
      dayCal.set(Calendar.MINUTE, 0)
      dayCal.set(Calendar.SECOND, 0)
      dayCal.set(Calendar.MILLISECOND, 0)
      val dayStart = dayCal.timeInMillis
      val acc =
        dayMap.getOrPut(dayStart) {
          MutableDayAcc(dayKey = dayStart, label = dayLabelFmt.format(dayCal.time))
        }
      acc.orders += 1
      acc.units +=
        if (order.items.isNotEmpty()) order.items.sumOf { it.quantity.coerceAtLeast(1L) } else 1L
      acc.revenue += order.totalAmount.coerceAtLeast(0.0)
    }

    val dailySeries =
      dayMap.values
        .sortedBy { it.dayKey }
        .takeLast(7)
        .map {
          DailyVolumePoint(
            dayKey = it.dayKey,
            label = it.label,
            orderCount = it.orders,
            unitsCount = it.units,
            revenue = it.revenue,
          )
        }

    return CafeAnalyticsSummary(
      totalOrdersInRange = ordersInRange.size,
      validOrdersCount = validOrders.size,
      completedOrdersCount = completedCount,
      cancelledOrdersCount = cancelledCount,
      totalUnitsSold = totalUnits,
      grossSales = grossSales,
      totalDiscounts = totalDiscounts,
      netSales = netSales,
      estimatedProfit = estimatedProfit,
      estimatedCost = estimatedCost,
      collectedPaidSales = collectedPaid,
      pendingAndTabSales = pendingAndTab,
      averageOrderValue = averageOrder,
      completionRatePercent = completionRate,
      topProducts = topProducts,
      dailySeries = dailySeries,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAnalyticsTab(
  currencyLabel: String,
  ordersState: UiState<List<CafeOrder>>,
) {
  var selectedPeriod by remember { mutableStateOf(AnalyticsPeriod.MONTH) }
  var profitMarginPercent by remember { mutableIntStateOf(60) }

  when (ordersState) {
    is UiState.Loading -> {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(Modifier.fillMaxSize().padding(16.dp)) {
        Text(ordersState.message, color = MaterialTheme.colorScheme.error)
      }
    }
    is UiState.Success -> {
      val orders = ordersState.data
      val summary by
        produceState(
          initialValue =
            remember(orders.size) {
              AdminAnalyticsLogic.computeAnalytics(
                orders = if (orders.size <= 40) orders else emptyList(),
                period = selectedPeriod,
                profitMarginPercent = profitMarginPercent,
              )
            },
          key1 = orders,
          key2 = selectedPeriod,
          key3 = profitMarginPercent,
        ) {
          value =
            withContext(Dispatchers.Default) {
              AdminAnalyticsLogic.computeAnalytics(
                orders = orders,
                period = selectedPeriod,
                profitMarginPercent = profitMarginPercent,
              )
            }
        }

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_analytics_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.Analytics,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "تحليلات المبيعات والأرباح",
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
              Text(
                text = "متابعة المبيعات والأرباح وحجم الطلبات والمنتجات الأكثر طلباً مباشرة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f),
              )
            }
          }
        }

        // Period Filter Chips
        item {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("analytics_period_row"),
          ) {
            items(AnalyticsPeriod.entries) { period ->
              FilterChip(
                selected = selectedPeriod == period,
                onClick = { selectedPeriod = period },
                label = { Text(period.label) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                  ),
                modifier = Modifier.testTag("analytics_period_${period.name.lowercase()}"),
              )
            }
          }
        }

        // 2x2 Primary KPI Grid
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AnalyticsKpiCard(
                title = "صافي المبيعات",
                value = CafeFormatters.formatPrice(summary.netSales, currencyLabel),
                subtitle = "إجمالي قبل الحسم: ${CafeFormatters.formatPrice(summary.grossSales, currencyLabel)}",
                icon = Icons.Filled.AttachMoney,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).testTag("analytics_kpi_sales"),
              )
              AnalyticsKpiCard(
                title = "الأرباح التقديرية",
                value = CafeFormatters.formatPrice(summary.estimatedProfit, currencyLabel),
                subtitle = "هامش $profitMarginPercent% • تكلفة ${CafeFormatters.formatPrice(summary.estimatedCost, currencyLabel)}",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                accentColor = ForestOpen,
                modifier = Modifier.weight(1f).testTag("analytics_kpi_profit"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AnalyticsKpiCard(
                title = "حجم المبيعات",
                value = "${summary.validOrdersCount} طلب",
                subtitle = "${summary.totalUnitsSold} منتج مباع • مكتمل ${summary.completedOrdersCount}",
                icon = Icons.Filled.Inventory2,
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f).testTag("analytics_kpi_volume"),
              )
              AnalyticsKpiCard(
                title = "متوسط السلة",
                value = CafeFormatters.formatPrice(summary.averageOrderValue, currencyLabel),
                subtitle = "نسبة الإتمام: ${summary.completionRatePercent}%",
                icon = Icons.Filled.Payments,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).testTag("analytics_kpi_avg"),
              )
            }
          }
        }

        // Profit Margin Selector + Cash Collection Breakdown
        item {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "تفصيل الأرباح والتحصيل",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = "نسبة هامش الربح التقديري:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                listOf(35, 45, 55, 60, 70, 80).forEach { margin ->
                  FilterChip(
                    selected = profitMarginPercent == margin,
                    onClick = { profitMarginPercent = margin },
                    label = { Text("$margin%") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                      ),
                  )
                }
              }

              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

              AnalyticsMetricRow(
                label = "المبيعات المحصّلة (مدفوعة)",
                value = CafeFormatters.formatPrice(summary.collectedPaidSales, currencyLabel),
                highlightColor = ForestOpen,
              )
              AnalyticsMetricRow(
                label = "ذمم وعلى الحساب / بانتظار الدفع",
                value = CafeFormatters.formatPrice(summary.pendingAndTabSales, currencyLabel),
                highlightColor = MaterialTheme.colorScheme.secondary,
              )
              AnalyticsMetricRow(
                label = "مجموع الحسومات والمشروبات المجانية",
                value = CafeFormatters.formatPrice(summary.totalDiscounts, currencyLabel),
                highlightColor = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              AnalyticsMetricRow(
                label = "الطلبات الملغاة (مستبعدة من المبيعات)",
                value = "${summary.cancelledOrdersCount}",
                highlightColor = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        // Sales Volume Trend Chart
        item {
          DailySalesVolumeChartCard(
            dailySeries = summary.dailySeries,
            currencyLabel = currencyLabel,
          )
        }

        // Best Selling Products Ranked List
        item {
          TopSellingProductsCard(
            topProducts = summary.topProducts,
            currencyLabel = currencyLabel,
          )
        }
      }
    }
  }
}

@Composable
private fun AnalyticsKpiCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 6.dp),
        )
        Surface(
          color = accentColor.copy(alpha = 0.14f),
          shape = CircleShape,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.padding(6.dp).size(16.dp),
          )
        }
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AnalyticsMetricRow(
  label: String,
  value: String,
  highlightColor: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(8.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = highlightColor,
    )
  }
}

@Composable
private fun DailySalesVolumeChartCard(
  dailySeries: List<DailyVolumePoint>,
  currencyLabel: String,
) {
  val barPrimary = MaterialTheme.colorScheme.primary
  val barSecondary = MaterialTheme.colorScheme.secondary
  val trackColor = MaterialTheme.colorScheme.surfaceVariant

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("analytics_volume_chart_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "حجم المبيعات اليومي (آخر 7 أيام نشطة)",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )

      if (dailySeries.isEmpty()) {
        Text(
          text = "لا توجد مبيعات مسجلة ضمن الفترة المحددة.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        val maxRevenue = (dailySeries.maxOfOrNull { it.revenue } ?: 1.0).coerceAtLeast(1.0)
        Canvas(
          modifier = Modifier.fillMaxWidth().height(130.dp),
        ) {
          val count = dailySeries.size.coerceAtLeast(1)
          val slotWidth = size.width / count
          val barWidth = (slotWidth * 0.48f).coerceAtMost(44.dp.toPx())

          dailySeries.forEachIndexed { idx, point ->
            val ratio = (point.revenue / maxRevenue).toFloat().coerceIn(0.08f, 1f)
            val barHeight = size.height * ratio
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
              color = trackColor,
              topLeft = Offset(x, 0f),
              size = Size(barWidth, size.height),
              cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
            drawRoundRect(
              color = if (idx == dailySeries.lastIndex) barPrimary else barSecondary,
              topLeft = Offset(x, size.height - barHeight),
              size = Size(barWidth, barHeight),
              cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          dailySeries.forEach { point ->
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = point.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${point.orderCount} ط",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
              )
            }
          }
        }

        val peakDay = dailySeries.maxByOrNull { it.revenue }
        if (peakDay != null) {
          Text(
            text =
              "أعلى يوم مبيعاً: ${peakDay.label} بمبلغ ${CafeFormatters.formatPrice(peakDay.revenue, currencyLabel)} (${peakDay.unitsCount} صنف)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
private fun TopSellingProductsCard(
  topProducts: List<TopProductStat>,
  currencyLabel: String,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("analytics_top_products_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.EmojiEvents,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "المنتجات الأكثر مبيعاً",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      }

      if (topProducts.isEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.LocalCafe,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "لا توجد مبيعات أصناف مسجلة حتى الآن ضمن هذه الفترة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        val topUnits = topProducts.first().unitsSold.coerceAtLeast(1L).toFloat()
        topProducts.take(10).forEachIndexed { index, product ->
          val share = (product.unitsSold.toFloat() / topUnits).coerceIn(0f, 1f)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Box(
                  modifier =
                    Modifier.size(26.dp)
                      .clip(CircleShape)
                      .background(
                        if (index == 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color =
                      if (index == 0) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                  Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "الكمية المباعة: ${product.unitsSold} • ضمن ${product.orderCount} طلب",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(Modifier.width(8.dp))
              Text(
                text = CafeFormatters.formatPrice(product.revenue, currencyLabel),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            }

            LinearProgressIndicator(
              progress = { share },
              color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              strokeCap = StrokeCap.Round,
              modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
            )
          }
        }
      }
    }
  }
}
