package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.LoyaltyCoupon
import com.example.data.UiState
import com.example.data.UserProfile

data class LoyaltyProgressMetrics(
  val stamps: Int,
  val target: Int,
  val remainingOrders: Int,
  val progressFraction: Float,
  val isVisibleToCustomer: Boolean,
)

object LoyaltyProgramLogic {
  fun evaluate(cafeConfig: CafeConfig, coupon: LoyaltyCoupon?): LoyaltyProgressMetrics {
    val target = (coupon?.targetStamps ?: 10L).toInt().coerceIn(1, 20)
    val stamps = (coupon?.stampsCount ?: 0L).toInt().coerceIn(0, target)
    val remaining = (target - stamps).coerceAtLeast(0)
    val fraction = (stamps.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val visible = cafeConfig.couponFeatureEnabled && (coupon?.couponVisible ?: true)
    return LoyaltyProgressMetrics(
      stamps = stamps,
      target = target,
      remainingOrders = remaining,
      progressFraction = fraction,
      isVisibleToCustomer = visible,
    )
  }
}

@Composable
fun RewardsWalletHeaderCard(
  coupon: LoyaltyCoupon?,
  userProfile: UserProfile?,
) {
  val totalFreeDrinks = (coupon?.freeDrinksAvailable ?: 0L) + (userProfile?.freeDrinkCredits ?: 0L)
  val effectiveDiscount = CafeFormatters.effectiveDiscountPercent(userProfile)
  val effectiveReferralDiscount = CafeFormatters.effectiveReferralDiscountPercent(userProfile)
  val remainingDiscountMs = CafeFormatters.remainingDiscountExpiryMs(userProfile)
  val expiredDiscount = CafeFormatters.isDiscountExpired(userProfile)

  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("rewards_wallet_card"),
  ) {
    Row(
      modifier = Modifier.padding(18.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("محفظة المكافآت والحسومات", style = MaterialTheme.typography.titleLarge)
        val discountParts =
          buildList {
            if (effectiveDiscount > 0L) {
              add("حسم الدولاب: $effectiveDiscount% (${CafeFormatters.formatRemainingDurationAr(remainingDiscountMs)})")
            }
            if (effectiveReferralDiscount > 0L) {
              add("حسم كود الدعوة: $effectiveReferralDiscount%")
            }
          }
        Text(
          text =
            when {
              discountParts.isNotEmpty() ->
                "مشروبات مجانية: $totalFreeDrinks • " + discountParts.joinToString(" + ")
              expiredDiscount ->
                "مشروبات مجانية: $totalFreeDrinks • انتهت صلاحية حسم الدولاب السابق بعد مرور 24 ساعة"
              else ->
                "مشروبات مجانية: $totalFreeDrinks • لا يوجد حسم فعّال حالياً"
            },
          style = MaterialTheme.typography.bodyMedium,
          color =
            if (expiredDiscount && effectiveReferralDiscount == 0L) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(Modifier.width(10.dp))
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = CircleShape,
      ) {
        Icon(
          imageVector = Icons.Filled.CardGiftcard,
          contentDescription = "محفظة المكافآت",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(12.dp).size(24.dp),
        )
      }
    }
  }
}

@Composable
fun LoyaltyProgramSection(
  cafeConfig: CafeConfig,
  couponState: UiState<LoyaltyCoupon?>,
  modifier: Modifier = Modifier,
) {
  when (couponState) {
    is UiState.Loading -> {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth().testTag("loyalty_loading_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(22.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
          Spacer(Modifier.width(12.dp))
          Text("جاري تحميل تقدم برنامج الولاء...", style = MaterialTheme.typography.bodyMedium)
        }
      }
    }
    is UiState.Error -> {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = modifier.fillMaxWidth().testTag("loyalty_error_card"),
      ) {
        Text(
          text = couponState.message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(18.dp),
        )
      }
    }
    is UiState.Success -> {
      val coupon = couponState.data ?: LoyaltyCoupon()
      val metrics = LoyaltyProgramLogic.evaluate(cafeConfig = cafeConfig, coupon = coupon)

      Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = metrics.isVisibleToCustomer) {
          LoyaltyGoalProgressCard(coupon = coupon, metrics = metrics)
        }
        AnimatedVisibility(visible = !metrics.isVisibleToCustomer) {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().testTag("loyalty_paused_card"),
          ) {
            Row(
              modifier = Modifier.padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.VisibilityOff,
                contentDescription = "بطاقة الولاء مخفية",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.width(12.dp))
              Text(
                text = "بطاقة طوابع الولاء مخفية حالياً من قِبل إدارة المقهى.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LoyaltyGoalProgressCard(
  coupon: LoyaltyCoupon,
  metrics: LoyaltyProgressMetrics,
) {
  val animatedProgressState =
    animateFloatAsState(
      targetValue = metrics.progressFraction,
      animationSpec = tween(durationMillis = 550),
      label = "loyalty_progress_anim",
    )
  val primaryColor = MaterialTheme.colorScheme.primary
  val cardBrush =
    androidx.compose.runtime.remember(primaryColor) {
      Brush.linearGradient(
        colors = listOf(
          primaryColor,
          primaryColor.copy(alpha = 0.85f),
        )
      )
    }

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = primaryColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("loyalty_coupon_card"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(cardBrush)
          .padding(20.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "بطاقة ولاء (${metrics.target} طلبات)",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text =
              when {
                coupon.freeDrinksAvailable > 0L ->
                  "مبروك! لديك ${coupon.freeDrinksAvailable} مشروب مجاني جاهز للاستخدام في السلة • التقدم التالي: ${metrics.stamps} من ${metrics.target}"
                metrics.remainingOrders == 0 ->
                  "اكتمل الهدف! مشروبك المجاني جاهز للاستخدام في السلة الآن."
                else ->
                  "${metrics.stamps} من ${metrics.target} طلبات • متبقي ${metrics.remainingOrders} لربح مشروب مجاني"
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
          )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
          color = MaterialTheme.colorScheme.secondary,
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(
            text = "${coupon.freeDrinksAvailable} مجاني",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      LinearProgressIndicator(
        progress = { animatedProgressState.value },
        color = MaterialTheme.colorScheme.secondary,
        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
        strokeCap = StrokeCap.Round,
        modifier =
          Modifier.fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .testTag("loyalty_progress_indicator"),
      )

      Spacer(Modifier.height(16.dp))

      val rows = androidx.compose.runtime.remember(metrics.target) { (0 until metrics.target).chunked(5) }
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowIndices ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowIndices.forEach { index ->
              val stamped = index < metrics.stamps
              Box(
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                      if (stamped) MaterialTheme.colorScheme.secondary
                      else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center,
              ) {
                if (stamped) {
                  Icon(
                    imageVector = Icons.Filled.LocalCafe,
                    contentDescription = "طلب مكتمل ${index + 1}",
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(22.dp),
                  )
                } else {
                  Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                  )
                }
              }
            }
          }
        }
      }

      if (coupon.totalRedeemed > 0L) {
        Spacer(Modifier.height(12.dp))
        Text(
          text = "المشروبات المجانية المستبدلة حتى الآن: ${coupon.totalRedeemed}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
        )
      }
    }
  }
}
