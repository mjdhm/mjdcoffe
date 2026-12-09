package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.ReferralLogic
import com.example.data.ReferralRewardType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.CafeImage
import com.example.ui.components.ImagePickerEncoder
import java.util.Locale
import kotlinx.coroutines.launch

data class ProfileValidationResult(
  val isValid: Boolean,
  val nameError: String? = null,
  val phoneError: String? = null,
  val shopNameError: String? = null,
  val floorError: String? = null,
  val normalizedName: String = "",
  val normalizedPhone: String = "",
  val normalizedShopName: String = "",
  val normalizedFloor: String = "",
)

object UserProfileLogic {
  const val MAX_NAME_LENGTH = 80
  const val MAX_PHONE_LENGTH = 24
  const val MAX_SHOP_NAME_LENGTH = 80
  const val MAX_FLOOR_LENGTH = 40
  private val PHONE_ALLOWED_REGEX = Regex("^[+0-9()\\-\\s]*$")

  fun validate(
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
  ): ProfileValidationResult {
    val cleanName = fullName.trim()
    val cleanPhone = phone.trim()
    val cleanShopName = shopName.trim()
    val cleanFloor = floor.trim()

    val nameError =
      when {
        cleanName.isEmpty() -> "اسم الشخص مطلوب."
        cleanName.length > MAX_NAME_LENGTH -> "يجب ألا يتجاوز اسم الشخص $MAX_NAME_LENGTH حرفاً."
        else -> null
      }

    val phoneError =
      when {
        cleanPhone.isEmpty() -> "رقم الهاتف مطلوب."
        cleanPhone.length > MAX_PHONE_LENGTH ->
          "يجب ألا يتجاوز رقم الهاتف $MAX_PHONE_LENGTH حرفاً."
        !PHONE_ALLOWED_REGEX.matches(cleanPhone) ->
          "استخدم الأرقام والمسافات أو الرموز + - ( ) فقط."
        else -> null
      }

    val shopNameError =
      when {
        cleanShopName.isEmpty() -> "اسم المحل إجباري."
        cleanShopName.length > MAX_SHOP_NAME_LENGTH ->
          "يجب ألا يتجاوز اسم المحل $MAX_SHOP_NAME_LENGTH حرفاً."
        else -> null
      }

    val floorError =
      when {
        cleanFloor.isEmpty() -> "الطابق إجباري."
        cleanFloor.length > MAX_FLOOR_LENGTH ->
          "يجب ألا يتجاوز الطابق $MAX_FLOOR_LENGTH حرفاً."
        else -> null
      }

    return ProfileValidationResult(
      isValid =
        nameError == null &&
          phoneError == null &&
          shopNameError == null &&
          floorError == null,
      nameError = nameError,
      phoneError = phoneError,
      shopNameError = shopNameError,
      floorError = floorError,
      normalizedName = cleanName,
      normalizedPhone = cleanPhone,
      normalizedShopName = cleanShopName,
      normalizedFloor = cleanFloor,
    )
  }

  fun hasUnsavedChanges(
    profile: UserProfile,
    fullNameInput: String,
    phoneInput: String,
    shopNameInput: String,
    floorInput: String,
  ): Boolean {
    return fullNameInput.trim() != profile.fullName.trim() ||
      phoneInput.trim() != profile.phone.trim() ||
      shopNameInput.trim() != profile.shopName.trim() ||
      floorInput.trim() != profile.floor.trim()
  }

  fun initialsFor(fullName: String): String {
    val parts =
      fullName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
    return when {
      parts.isEmpty() -> "زم"
      parts.size == 1 -> parts.first().take(2).uppercase(Locale.getDefault())
      else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.getDefault())
    }
  }
}

@Composable
fun UserProfileScreen(
  cafeConfig: CafeConfig,
  userProfileState: UiState<UserProfile?>,
  isSaving: Boolean,
  isRedeemingReferral: Boolean = false,
  onSaveProfile: (
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    onDone: () -> Unit,
  ) -> Unit,
  onUpdateAvatar: (String) -> Unit = {},
  onRedeemReferralCode: (String, () -> Unit) -> Unit = { _, _ -> },
  onOpenAbout: () -> Unit = {},
  onSignOut: () -> Unit = {},
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  var showSignOutDialog by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.profile_back_cd),
            )
          }
          Text(
            text = stringResource(R.string.profile_screen_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f),
          )
        }
      }

      when (userProfileState) {
        is UiState.Loading -> {
          item {
            Card(
              shape = RoundedCornerShape(24.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.testTag("profile_loading_indicator"))
                Text(
                  text = stringResource(R.string.profile_loading),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        is UiState.Error -> {
          item {
            Card(
              shape = RoundedCornerShape(24.dp),
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
              modifier = Modifier.fillMaxWidth().testTag("profile_error_card"),
            ) {
              Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = userProfileState.message,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
        }

        is UiState.Success -> {
          val profile = userProfileState.data
          if (profile == null) {
            item {
              Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("profile_empty_card"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                  Text(
                    text = stringResource(R.string.profile_setting_up_title),
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = stringResource(R.string.profile_setting_up_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            item {
              ProfileIdentityHeroCard(
                profile = profile,
                currencyLabel = cafeConfig.currencyLabel,
                onUpdateAvatar = onUpdateAvatar,
              )
            }

            item {
              ProfileEditFormCard(
                profile = profile,
                isSaving = isSaving,
                onSaveProfile = onSaveProfile,
              )
            }

            item {
              ProfileReferralCodeCard(
                cafeConfig = cafeConfig,
                profile = profile,
                isRedeeming = isRedeemingReferral,
                onRedeemReferralCode = onRedeemReferralCode,
              )
            }

            if (cafeConfig.startCustomFields.any { it.inputRequiredForCustomer && it.label.isNotBlank() } &&
              profile.customFieldValues.isNotEmpty()
            ) {
              item {
                Card(
                  shape = RoundedCornerShape(22.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "بيانات إضافية",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    cafeConfig.startCustomFields
                      .filter { it.inputRequiredForCustomer && it.label.isNotBlank() }
                      .forEach { field ->
                        val v = profile.customFieldValues[field.id.ifBlank { field.label }].orEmpty()
                        if (v.isNotBlank()) {
                          Text(
                            text = "${field.label}: $v",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                  }
                }
              }
            }

            item {
              OutlinedButton(
                onClick = onOpenAbout,
                shape = RoundedCornerShape(18.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("profile_about_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Info,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = cafeConfig.aboutTitle.ifBlank { "حول التطبيق والحقوق" },
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
              }
            }
          }
        }
      }

      item(key = "profile_sign_out_section") {
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = { showSignOutDialog = true },
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.error,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("profile_sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.profile_sign_out),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          )
        }
        Spacer(Modifier.height(12.dp))
      }
    }

    if (showSignOutDialog) {
      AlertDialog(
        onDismissRequest = { showSignOutDialog = false },
        title = {
          Text(
            text = "تأكيد تسجيل الخروج",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text = "هل تريد تسجيل الخروج من حسابك الحالي؟ ستتمكن من العودة لاحقاً عبر حساب Google.",
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showSignOutDialog = false
              onSignOut()
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier = Modifier.testTag("confirm_sign_out_button"),
          ) {
            Text(stringResource(R.string.profile_sign_out))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showSignOutDialog = false },
            modifier = Modifier.testTag("cancel_sign_out_button"),
          ) {
            Text("إلغاء")
          }
        },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileIdentityHeroCard(
  profile: UserProfile,
  currencyLabel: String,
  onUpdateAvatar: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val latestOnUpdateAvatar by rememberUpdatedState(onUpdateAvatar)
  val initials = remember(profile.fullName) { UserProfileLogic.initialsFor(profile.fullName) }
  var isEncodingAvatar by remember { mutableStateOf(false) }
  var avatarError by remember { mutableStateOf<String?>(null) }

  val avatarPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          isEncodingAvatar = true
          avatarError = null
          val encoded =
            ImagePickerEncoder.encodeUriToDataUri(
              context = context,
              uri = uri,
              preset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
            )
          isEncodingAvatar = false
          if (!encoded.isNullOrBlank()) {
            latestOnUpdateAvatar(encoded)
          } else {
            avatarError = "تعذر قراءة الصورة المختارة، جرّب صورة أخرى."
          }
        }
      }
    }

  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
  val heroBrush =
    remember(primaryContainer, secondaryContainer) {
      Brush.linearGradient(colors = listOf(primaryContainer, secondaryContainer))
    }

  Card(
    shape = RoundedCornerShape(26.dp),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("profile_hero_card"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(heroBrush)
          .padding(20.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(modifier = Modifier.size(72.dp)) {
            Box(
              modifier =
                Modifier.size(66.dp)
                  .align(Alignment.Center)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary)
                  .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                  .clickable(enabled = !isEncodingAvatar) {
                    avatarPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
              contentAlignment = Alignment.Center,
            ) {
              if (profile.avatarImageUrl.isNotBlank()) {
                CafeImage(
                  imageKey = profile.avatarImageUrl,
                  contentDescription = "الصورة الشخصية لـ ${profile.fullName}",
                  targetSizePx = 220,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
              } else {
                Text(
                  text = initials,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }

            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface,
              shadowElevation = 2.dp,
              modifier =
                Modifier.align(Alignment.BottomEnd)
                  .size(28.dp)
                  .clickable(enabled = !isEncodingAvatar) {
                    avatarPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  }
                  .testTag("profile_pick_avatar_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                if (isEncodingAvatar) {
                  CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                  Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = "تغيير الصورة الشخصية",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = profile.fullName.ifBlank { stringResource(R.string.profile_default_guest) },
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (profile.shopName.isNotBlank() || profile.floor.isNotBlank()) {
              Text(
                text =
                  listOfNotNull(
                    profile.shopName.takeIf { it.isNotBlank() },
                    profile.floor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
                  ).joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
            Text(
              text =
                profile.phone.ifBlank {
                  stringResource(R.string.profile_no_phone_saved)
                },
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              avatarPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_change_avatar_button"),
          ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("تغيير الصورة")
          }
          if (profile.avatarImageUrl.isNotBlank()) {
            OutlinedButton(
              onClick = { onUpdateAvatar("") },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_remove_avatar_button"),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("إزالة الصورة")
            }
          }
        }

        if (avatarError != null) {
          Text(
            text = avatarError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          modifier = Modifier.fillMaxWidth().testTag("profile_balance_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.AccountBalanceWallet,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "الرصيد",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = CafeFormatters.formatPrice(profile.outstandingDues, currencyLabel),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (profile.balance != 0.0) {
              HorizontalDivider()
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "رصيد إضافي",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = CafeFormatters.formatPrice(profile.balance, currencyLabel),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            val validDiscount = CafeFormatters.effectiveDiscountPercent(profile)
            if (validDiscount > 0L) {
              val remainingDiscountMs = CafeFormatters.remainingDiscountExpiryMs(profile)
              Text(
                text =
                  stringResource(
                    R.string.profile_active_discount,
                    validDiscount,
                    CafeFormatters.formatRemainingDurationAr(remainingDiscountMs),
                  ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            val validReferralDiscount = CafeFormatters.effectiveReferralDiscountPercent(profile)
            if (validReferralDiscount > 0L) {
              Text(
                text = "حسم كود الدعوة الفعّال: $validReferralDiscount% على طلبك التالي (مستقل عن الدولاب)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("profile_referral_discount_label"),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileReferralCodeCard(
  cafeConfig: CafeConfig,
  profile: UserProfile,
  isRedeeming: Boolean,
  onRedeemReferralCode: (String, () -> Unit) -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  val context = LocalContext.current
  val myCode =
    remember(profile.userId, profile.referralCode) {
      profile.referralCode.ifBlank { ReferralLogic.generateCodeForUid(profile.userId) }
    }
  var friendCodeInput by remember { mutableStateOf("") }
  var copiedFeedback by remember { mutableStateOf(false) }
  val rewardDesc =
    if (cafeConfig.referralEnabled) {
      if (ReferralRewardType.fromRaw(cafeConfig.referralRewardType) == ReferralRewardType.FREE_DRINK) {
        "مشروباً مجانياً"
      } else {
        "حسم ${cafeConfig.referralDiscountPercent}%"
      }
    } else {
      ""
    }

  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("profile_referral_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.CardGiftcard,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "كود الدعوة الفريد",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      }

      if (cafeConfig.referralEnabled) {
        Text(
          text = "شارك كودك مع أصدقائك؛ يحصل صديقك على حسم ${cafeConfig.referralDiscountPercent}% فوراً عند ربط الكود، وتحصل أنت على $rewardDesc عند أول طلب له.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth().testTag("referral_activation_rule_notice"),
        ) {
          Text(
            text = "ملاحظة: يحصل الصديق المدعو على الحسم فور ربط الكود ويمكنه استخدامه في السلة، وتُفعّل مكافأتك تلقائياً فور قيامه بطلبه الأول من المقهى.",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "كودك الخاص",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Text(
              text = myCode.ifBlank { "جاري التوليد..." },
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("profile_my_referral_code_text"),
            )
          }
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                if (myCode.isNotBlank()) {
                  clipboardManager.setText(AnnotatedString(myCode))
                  copiedFeedback = true
                }
              },
              enabled = myCode.isNotBlank(),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_copy_referral_button"),
            ) {
              Icon(
                imageVector = if (copiedFeedback) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                contentDescription = "نسخ كود الدعوة",
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(if (copiedFeedback) "تم النسخ" else "نسخ")
            }
            Button(
              onClick = {
                if (myCode.isNotBlank()) {
                  shareReferralCodeViaWhatsApp(
                    context = context,
                    referralCode = myCode,
                    cafeName = cafeConfig.cafeName,
                    rewardDesc = rewardDesc,
                  )
                }
              },
              enabled = myCode.isNotBlank(),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .testTag("profile_share_whatsapp_referral_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = "مشاركة كود الدعوة عبر واتساب",
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("مشاركة عبر واتساب")
            }
          }
        }
      }

      if (profile.referredByUserId.isNotBlank() || profile.referredByCode.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                when {
                  profile.referralDiscountPercent > 0L ->
                    "تم ربط كود الدعوة (${profile.referredByCode}) — لديك حسم ${profile.referralDiscountPercent}% جاهز للاستخدام في السلة"
                  profile.totalOrders > 0L || profile.recentOrderIds.isNotEmpty() ->
                    "تم ربط وتفعيل كود الدعوة: ${profile.referredByCode}"
                  else ->
                    "تم ربط كود الدعوة (${profile.referredByCode}) — تُفعّل مكافأة صديقك فور طلبك الأول"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      } else if (cafeConfig.referralEnabled) {
        HorizontalDivider()
        Text(
          text = "هل دعاك صديق؟ أدخل كود الدعوة للحصول على حسم ${cafeConfig.referralDiscountPercent}% فوراً:",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = friendCodeInput,
            onValueChange = { friendCodeInput = it.uppercase(Locale.US).take(16) },
            label = { Text("كود الصديق (مثال: RO-XXXXXX)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("profile_referral_code_input"),
          )
          Button(
            onClick = {
              onRedeemReferralCode(friendCodeInput) {
                friendCodeInput = ""
              }
            },
            enabled = ReferralLogic.isValidCodeFormat(friendCodeInput) && !isRedeeming,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_redeem_referral_button"),
          ) {
            if (isRedeeming) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(6.dp))
            }
            Text("ربط كود الدعوة")
          }
        }
      }
    }
  }
}

private fun shareReferralCodeViaWhatsApp(
  context: Context,
  referralCode: String,
  cafeName: String,
  rewardDesc: String,
) {
  val cleanCafeName = cafeName.ifBlank { "majd caffe" }
  val shareMessage =
    buildString {
      append("جرّب $cleanCafeName واطلب مشروباتك المفضلة بسهولة!\n")
      append("استخدم كود الدعوة الخاص بي عند التسجيل أو قبل طلبك الأول: $referralCode")
      if (rewardDesc.isNotBlank()) {
        append("\n(تحصل على حسم فوري عند استخدام الكود)")
      }
    }
  val whatsappIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, shareMessage)
      setPackage("com.whatsapp")
    }
  try {
    context.startActivity(whatsappIntent)
    return
  } catch (_: ActivityNotFoundException) {
    // Fallback to WhatsApp Business
  }
  val businessIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, shareMessage)
      setPackage("com.whatsapp.w4b")
    }
  try {
    context.startActivity(businessIntent)
    return
  } catch (_: ActivityNotFoundException) {
    // Fallback to WhatsApp deep link
  }
  val waMeIntent =
    Intent(
      Intent.ACTION_VIEW,
      Uri.parse("https://wa.me/?text=${Uri.encode(shareMessage)}"),
    )
  try {
    context.startActivity(waMeIntent)
    return
  } catch (_: ActivityNotFoundException) {
    // Final fallback to system share chooser
  }
  val chooser =
    Intent.createChooser(
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareMessage)
      },
      "مشاركة كود الدعوة عبر واتساب",
    )
  runCatching { context.startActivity(chooser) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditFormCard(
  profile: UserProfile,
  isSaving: Boolean,
  onSaveProfile: (
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    onDone: () -> Unit,
  ) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var fullNameInput by remember(profile.userId) { mutableStateOf(profile.fullName) }
  var phoneInput by remember(profile.userId) { mutableStateOf(profile.phone) }
  var shopNameInput by remember(profile.userId) { mutableStateOf(profile.shopName) }
  var floorInput by remember(profile.userId) { mutableStateOf(profile.floor) }

  var lastSyncedName by remember(profile.userId) { mutableStateOf(profile.fullName) }
  var lastSyncedPhone by remember(profile.userId) { mutableStateOf(profile.phone) }
  var lastSyncedShop by remember(profile.userId) { mutableStateOf(profile.shopName) }
  var lastSyncedFloor by remember(profile.userId) { mutableStateOf(profile.floor) }
  var showSavedBanner by remember { mutableStateOf(false) }

  LaunchedEffect(profile.fullName, profile.phone, profile.shopName, profile.floor) {
    if (fullNameInput == lastSyncedName) fullNameInput = profile.fullName
    if (phoneInput == lastSyncedPhone) phoneInput = profile.phone
    if (shopNameInput == lastSyncedShop) shopNameInput = profile.shopName
    if (floorInput == lastSyncedFloor) floorInput = profile.floor
    lastSyncedName = profile.fullName
    lastSyncedPhone = profile.phone
    lastSyncedShop = profile.shopName
    lastSyncedFloor = profile.floor
  }

  val validation =
    remember(fullNameInput, phoneInput, shopNameInput, floorInput) {
      UserProfileLogic.validate(
        fullName = fullNameInput,
        phone = phoneInput,
        shopName = shopNameInput,
        floor = floorInput,
      )
    }
  val hasUnsavedChanges =
    remember(
      profile.fullName,
      profile.phone,
      profile.shopName,
      profile.floor,
      fullNameInput,
      phoneInput,
      shopNameInput,
      floorInput,
    ) {
      UserProfileLogic.hasUnsavedChanges(
        profile = profile,
        fullNameInput = fullNameInput,
        phoneInput = phoneInput,
        shopNameInput = shopNameInput,
        floorInput = floorInput,
      )
    }

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("profile_edit_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
          Text(
            text = stringResource(R.string.profile_personal_details_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          )
          Text(
            text = stringResource(R.string.profile_personal_details_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (hasUnsavedChanges) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text =
              if (hasUnsavedChanges) stringResource(R.string.profile_unsaved_badge)
              else stringResource(R.string.profile_synced_badge),
            style = MaterialTheme.typography.labelMedium,
            color =
              if (hasUnsavedChanges) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      AnimatedVisibility(visible = showSavedBanner && !hasUnsavedChanges) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("profile_saved_banner"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.profile_saved_confirmation),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      OutlinedTextField(
        value = fullNameInput,
        onValueChange = {
          fullNameInput = it
          showSavedBanner = false
        },
        label = { Text(stringResource(R.string.profile_full_name_label)) },
        placeholder = { Text(stringResource(R.string.profile_full_name_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
        singleLine = true,
        isError = validation.nameError != null,
        supportingText = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = validation.nameError ?: stringResource(R.string.profile_full_name_helper),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text("${fullNameInput.trim().length}/${UserProfileLogic.MAX_NAME_LENGTH}")
          }
        },
        keyboardOptions =
          KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
          ),
        modifier = Modifier.fillMaxWidth().testTag("profile_full_name_input"),
      )

      OutlinedTextField(
        value = phoneInput,
        onValueChange = {
          phoneInput = it
          showSavedBanner = false
        },
        label = { Text(stringResource(R.string.profile_phone_label)) },
        placeholder = { Text(stringResource(R.string.profile_phone_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
        singleLine = true,
        isError = validation.phoneError != null,
        supportingText = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = validation.phoneError ?: stringResource(R.string.profile_phone_helper),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text("${phoneInput.trim().length}/${UserProfileLogic.MAX_PHONE_LENGTH}")
          }
        },
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Next,
          ),
        modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
      )

      OutlinedTextField(
        value = shopNameInput,
        onValueChange = {
          shopNameInput = it
          showSavedBanner = false
        },
        label = { Text(stringResource(R.string.profile_shop_name_label)) },
        placeholder = { Text(stringResource(R.string.profile_shop_name_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
        singleLine = true,
        isError = validation.shopNameError != null,
        supportingText = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = validation.shopNameError ?: stringResource(R.string.profile_shop_name_helper),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text("${shopNameInput.trim().length}/${UserProfileLogic.MAX_SHOP_NAME_LENGTH}")
          }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("profile_shop_name_input"),
      )

      OutlinedTextField(
        value = floorInput,
        onValueChange = {
          floorInput = it
          showSavedBanner = false
        },
        label = { Text(stringResource(R.string.profile_floor_label)) },
        placeholder = { Text(stringResource(R.string.profile_floor_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
        singleLine = true,
        isError = validation.floorError != null,
        supportingText = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = validation.floorError ?: stringResource(R.string.profile_floor_helper),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text("${floorInput.trim().length}/${UserProfileLogic.MAX_FLOOR_LENGTH}")
          }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions =
          KeyboardActions(
            onDone = {
              focusManager.clearFocus()
              if (validation.isValid && hasUnsavedChanges && !isSaving) {
                onSaveProfile(
                  validation.normalizedName,
                  validation.normalizedPhone,
                  validation.normalizedShopName,
                  validation.normalizedFloor,
                ) {
                  showSavedBanner = true
                }
              }
            }
          ),
        modifier = Modifier.fillMaxWidth().testTag("profile_floor_input"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf("الأرضي", "الأول", "الثاني", "الثالث", "الرابع").forEach { preset ->
          FilterChip(
            selected = floorInput.trim() == preset,
            onClick = {
              floorInput = preset
              showSavedBanner = false
            },
            label = { Text(preset) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
              ),
          )
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            focusManager.clearFocus()
            fullNameInput = profile.fullName
            phoneInput = profile.phone
            shopNameInput = profile.shopName
            floorInput = profile.floor
            showSavedBanner = false
          },
          enabled = hasUnsavedChanges && !isSaving,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("profile_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.profile_reset_button))
        }

        Button(
          onClick = {
            focusManager.clearFocus()
            onSaveProfile(
              validation.normalizedName,
              validation.normalizedPhone,
              validation.normalizedShopName,
              validation.normalizedFloor,
            ) {
              showSavedBanner = true
            }
          },
          enabled = validation.isValid && hasUnsavedChanges && !isSaving,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("profile_save_button"),
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Save,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(Modifier.width(8.dp))
          Text(
            if (isSaving) stringResource(R.string.profile_saving_button)
            else stringResource(R.string.profile_save_button)
          )
        }
      }
    }
  }
}
