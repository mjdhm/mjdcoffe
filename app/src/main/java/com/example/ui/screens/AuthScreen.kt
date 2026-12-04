package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.data.CafeConfig
import com.example.ui.components.CafeImage

@Composable
fun AuthScreen(
  cafeConfig: CafeConfig = CafeConfig(),
  onAuthSuccess: () -> Unit,
) {
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var showAboutDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    modifier = Modifier.fillMaxSize().testTag("auth_screen"),
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.Center,
    ) {
      val isWide = maxWidth >= 720.dp
      if (isWide) {
        Row(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = 1040.dp)
              .padding(horizontal = 24.dp, vertical = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(24.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AuthHeroBanner(
            cafeConfig = cafeConfig,
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(max = 560.dp),
          )
          Box(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
          ) {
            AuthSignInCard(
              cafeConfig = cafeConfig,
              errorMessage = errorMessage,
              onDismissError = { errorMessage = null },
              onOpenAbout = { showAboutDialog = true },
              onAuthSuccess = {
                errorMessage = null
                onAuthSuccess()
              },
              onAuthError = { msg -> errorMessage = msg },
            )
          }
        }
      } else {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = 560.dp)
              .verticalScroll(rememberScrollState())
              .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          AuthHeroBanner(
            cafeConfig = cafeConfig,
            modifier = Modifier.fillMaxWidth().heightIn(min = 250.dp, max = 330.dp),
          )
          AuthSignInCard(
            cafeConfig = cafeConfig,
            errorMessage = errorMessage,
            onDismissError = { errorMessage = null },
            onOpenAbout = { showAboutDialog = true },
            onAuthSuccess = {
              errorMessage = null
              onAuthSuccess()
            },
            onAuthError = { msg -> errorMessage = msg },
          )
        }
      }
    }
  }

  if (showAboutDialog) {
    AboutAppDialog(
      cafeConfig = cafeConfig,
      onDismiss = { showAboutDialog = false },
    )
  }
}

@Composable
private fun AuthHeroBanner(
  cafeConfig: CafeConfig,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(28.dp))
        .background(MaterialTheme.colorScheme.primary),
  ) {
    CafeImage(
      imageKey = cafeConfig.startHeroImageKey.ifBlank { cafeConfig.bannerImageKey },
      contentDescription = cafeConfig.startTitle.ifBlank { cafeConfig.cafeName },
      targetSizePx = 720,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
            )
          )
    )
    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(24.dp),
    ) {
      val badgeText = cafeConfig.startBadgeText.ifBlank { "قهوة مختصة وتوصيل سريع" }
      Surface(
        color = MaterialTheme.colorScheme.secondary,
        shape = RoundedCornerShape(50),
      ) {
        Text(
          text = badgeText,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSecondary,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = cafeConfig.startTitle.ifBlank { cafeConfig.cafeName },
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = cafeConfig.startSubtitle.ifBlank {
          "اطلب مشروباتك بالليرة السورية الجديدة، تابع وقت وحالة طلبك، ولف الدولاب كل 24 ساعة."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.92f),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthSignInCard(
  cafeConfig: CafeConfig,
  errorMessage: String?,
  onDismissError: () -> Unit,
  onOpenAbout: () -> Unit,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
) {
  val displayFields =
    remember(cafeConfig.startCustomFields) {
      cafeConfig.startCustomFields.filter { !it.inputRequiredForCustomer && it.label.isNotBlank() }
    }
  val highlights =
    remember(cafeConfig.startHighlights) {
      cafeConfig.startHighlights.ifEmpty { CafeConfig.defaultStartHighlights() }
    }
  val highlightIcons = listOf(Icons.Filled.Storefront, Icons.Filled.Coffee, Icons.Filled.AdminPanelSettings)

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(50),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.VerifiedUser,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.auth_provider_badge),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        TextButton(
          onClick = onOpenAbout,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("start_about_button"),
        ) {
          Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("حول")
        }
      }

      Text(
        text = cafeConfig.startCardTitle.ifBlank { stringResource(R.string.auth_card_title) },
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = cafeConfig.startCardSubtitle.ifBlank { stringResource(R.string.auth_card_subtitle) },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (displayFields.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          displayFields.forEach { field ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(12.dp),
            ) {
              Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                  text = field.label,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                if (field.value.isNotBlank()) {
                  Text(
                    text = field.value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(2.dp))

      highlights.forEachIndexed { idx, line ->
        FeatureLine(
          icon = highlightIcons[idx % highlightIcons.size],
          text = line,
        )
      }

      AnimatedVisibility(visible = errorMessage != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = errorMessage.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            IconButton(
              onClick = onDismissError,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("dismiss_auth_error_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.auth_dismiss_error_cd),
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(2.dp))

      GoogleSignInButton(
        onAuthSuccess = onAuthSuccess,
        onAuthError = onAuthError,
      )
    }
  }
}

@Composable
private fun FeatureLine(icon: ImageVector, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      shape = RoundedCornerShape(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(8.dp).size(18.dp),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}
