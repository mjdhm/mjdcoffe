package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.CafeConfig
import com.example.data.LoyaltyCoupon
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WheelPrize
import com.example.ui.components.CafeImage
import com.example.ui.components.SpinWheelCard

@Composable
fun LoyaltyAndWheelScreen(
  cafeConfig: CafeConfig,
  userProfile: UserProfile?,
  couponState: UiState<LoyaltyCoupon?>,
  isClaimingWheel: Boolean = false,
  onSpinPrize: (WheelPrize) -> Unit,
) {
  val coupon = (couponState as? UiState.Success)?.data

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item(key = "rewards_hero", contentType = "rewards_hero") {
      Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(modifier = Modifier.fillMaxWidth().height(136.dp).clip(RoundedCornerShape(22.dp))) {
          CafeImage(
            imageKey = cafeConfig.signatureImageKey,
            contentDescription = "صورة مكافآت ${cafeConfig.cafeName}",
            targetSizePx = 720,
            modifier = Modifier.fillMaxSize(),
          )
          Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
          ) {
            Text(
              text = "نقاط الولاء ودولاب الحظ",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
      }
    }

    item(key = "rewards_wallet_header", contentType = "rewards_wallet") {
      RewardsWalletHeaderCard(
        coupon = coupon,
        userProfile = userProfile,
      )
    }

    item(key = "loyalty_program_section", contentType = "loyalty_section") {
      LoyaltyProgramSection(
        cafeConfig = cafeConfig,
        couponState = couponState,
      )
    }

    // Customizable Spin the Wheel component backed by CafeConfig in Firestore
    if (cafeConfig.wheelFeatureEnabled && cafeConfig.wheelPrizes.isNotEmpty()) {
      item(key = "spin_wheel_section", contentType = "spin_wheel") {
        SpinWheelCard(
          prizes = cafeConfig.wheelPrizes,
          lastSpinAt = userProfile?.lastSpinAt,
          userId = userProfile?.userId.orEmpty(),
          spinCount = userProfile?.spinCount ?: 0L,
          lastFreeDrinkSpinCount = userProfile?.lastFreeDrinkSpinCount ?: 0L,
          isClaiming = isClaimingWheel,
          onPrizeWon = onSpinPrize,
        )
      }
    }
  }
}
