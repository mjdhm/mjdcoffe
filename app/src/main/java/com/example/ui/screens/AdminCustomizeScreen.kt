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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminEmail
import com.example.data.AdminEmailLogic
import com.example.data.CafeConfig
import com.example.data.CafeFontStyle
import com.example.data.MenuCategory
import com.example.data.MenuCategoryLogic
import com.example.data.MenuItem
import com.example.data.PromoAppPage
import com.example.data.PromoBannerAd
import com.example.data.PromoLinkType
import com.example.data.ReferralRewardType
import com.example.data.StartCustomField
import com.example.data.UiState
import com.example.data.WheelPrize
import com.example.ui.components.CafeClosedStatusBanner
import com.example.ui.components.EditableImagePickerRow
import com.example.ui.components.ImagePickerEncoder
import com.example.ui.theme.AccentColorSwatches
import com.example.ui.theme.BackgroundColorSwatches
import com.example.ui.theme.BrandThemePalettes
import com.example.ui.theme.WheelSliceColorSwatches
import com.example.ui.theme.isValidHexColor
import com.example.ui.theme.normalizeHexColorInput
import com.example.ui.theme.parseHexColorOrDefault

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCustomizeTab(
  cafeConfig: CafeConfig,
  menuItems: List<MenuItem> = emptyList(),
  adminEmailsState: UiState<List<AdminEmail>> = UiState.Success(emptyList()),
  onUpdateCafeConfig: (CafeConfig) -> Unit,
  onSaveCategories: (List<MenuCategory>, String?, String?, () -> Unit) -> Unit = { cats, _, _, done ->
    onUpdateCafeConfig(cafeConfig.copy(menuCategories = cats))
    done()
  },
  onSendBroadcast: (String, String, () -> Unit) -> Unit,
  onAddAdminEmail: (String, () -> Unit) -> Unit = { _, _ -> },
  onRemoveAdminEmail: (String) -> Unit = {},
) {
  var showCategoryManager by remember { mutableStateOf(false) }
  var cafeName by remember(cafeConfig.cafeName) { mutableStateOf(cafeConfig.cafeName) }
  var currency by remember(cafeConfig.currencyLabel) { mutableStateOf(cafeConfig.currencyLabel) }
  var statusNoticeVisible by remember(cafeConfig.statusNoticeVisible) { mutableStateOf(cafeConfig.statusNoticeVisible) }
  var workingHoursVisible by remember(cafeConfig.workingHoursVisible) { mutableStateOf(cafeConfig.workingHoursVisible) }
  var workingHoursText by remember(cafeConfig.workingHoursText) { mutableStateOf(cafeConfig.workingHoursText) }
  var closedStatusMessage by remember(cafeConfig.closedStatusMessage) { mutableStateOf(cafeConfig.closedStatusMessage) }
  var primaryHex by remember(cafeConfig.primaryColorHex) { mutableStateOf(cafeConfig.primaryColorHex) }
  var accentHex by remember(cafeConfig.accentColorHex) { mutableStateOf(cafeConfig.accentColorHex) }
  var backgroundHex by remember(cafeConfig.backgroundColorHex) { mutableStateOf(cafeConfig.backgroundColorHex) }
  var fontStyle by remember(cafeConfig.fontStyle) { mutableStateOf(cafeConfig.fontStyle) }
  var bannerKey by remember(cafeConfig.bannerImageKey) { mutableStateOf(cafeConfig.bannerImageKey) }
  var startHeroKey by remember(cafeConfig.startHeroImageKey) { mutableStateOf(cafeConfig.startHeroImageKey) }
  var signatureKey by remember(cafeConfig.signatureImageKey) { mutableStateOf(cafeConfig.signatureImageKey) }
  var promoAds by remember(cafeConfig.promoAds) { mutableStateOf(cafeConfig.promoAds) }
  var couponEnabled by remember(cafeConfig.couponFeatureEnabled) { mutableStateOf(cafeConfig.couponFeatureEnabled) }
  var wheelEnabled by remember(cafeConfig.wheelFeatureEnabled) { mutableStateOf(cafeConfig.wheelFeatureEnabled) }
  var wheelPrizes by remember(cafeConfig.wheelPrizes) { mutableStateOf(cafeConfig.wheelPrizes) }
  var referralEnabled by remember(cafeConfig.referralEnabled) { mutableStateOf(cafeConfig.referralEnabled) }
  var referralRewardType by remember(cafeConfig.referralRewardType) { mutableStateOf(cafeConfig.referralRewardType) }
  var referralDiscountPercent by remember(cafeConfig.referralDiscountPercent) { mutableStateOf(cafeConfig.referralDiscountPercent) }

  var startBadgeText by remember(cafeConfig.startBadgeText) { mutableStateOf(cafeConfig.startBadgeText) }
  var startTitle by remember(cafeConfig.startTitle) { mutableStateOf(cafeConfig.startTitle) }
  var startSubtitle by remember(cafeConfig.startSubtitle) { mutableStateOf(cafeConfig.startSubtitle) }
  var startCardTitle by remember(cafeConfig.startCardTitle) { mutableStateOf(cafeConfig.startCardTitle) }
  var startCardSubtitle by remember(cafeConfig.startCardSubtitle) { mutableStateOf(cafeConfig.startCardSubtitle) }
  var startHighlights by remember(cafeConfig.startHighlights) { mutableStateOf(cafeConfig.startHighlights) }
  var startCustomFields by remember(cafeConfig.startCustomFields) { mutableStateOf(cafeConfig.startCustomFields) }

  var aboutTitle by remember(cafeConfig.aboutTitle) { mutableStateOf(cafeConfig.aboutTitle) }
  var aboutBody by remember(cafeConfig.aboutBody) { mutableStateOf(cafeConfig.aboutBody) }
  var copyrightText by remember(cafeConfig.copyrightText) { mutableStateOf(cafeConfig.copyrightText) }

  var broadcastTitle by remember { mutableStateOf("") }
  var broadcastBody by remember { mutableStateOf("") }
  var newAdminEmailInput by remember { mutableStateOf("") }
  var showCustomHexEditor by remember { mutableStateOf(false) }

  fun buildUpdatedConfig(): CafeConfig {
    val safePrimaryHex =
      if (isValidHexColor(primaryHex)) primaryHex.trim().uppercase() else cafeConfig.primaryColorHex
    val safeAccentHex =
      if (isValidHexColor(accentHex)) accentHex.trim().uppercase() else cafeConfig.accentColorHex
    val safeBackgroundHex =
      if (isValidHexColor(backgroundHex)) backgroundHex.trim().uppercase() else cafeConfig.backgroundColorHex
    return cafeConfig.copy(
      cafeName = cafeName,
      currencyLabel = currency,
      statusNoticeVisible = statusNoticeVisible,
      workingHoursVisible = workingHoursVisible,
      workingHoursText = workingHoursText.trim().take(120),
      closedStatusMessage = closedStatusMessage.trim().take(160),
      primaryColorHex = safePrimaryHex,
      accentColorHex = safeAccentHex,
      backgroundColorHex = safeBackgroundHex,
      fontStyle = fontStyle,
      bannerImageKey = bannerKey,
      startHeroImageKey = startHeroKey,
      signatureImageKey = signatureKey,
      promoAds = promoAds,
      startBadgeText = startBadgeText,
      startTitle = startTitle,
      startSubtitle = startSubtitle,
      startCardTitle = startCardTitle,
      startCardSubtitle = startCardSubtitle,
      startHighlights = startHighlights,
      startCustomFields = startCustomFields,
      aboutTitle = aboutTitle,
      aboutBody = aboutBody,
      copyrightText = copyrightText,
      couponFeatureEnabled = couponEnabled,
      wheelFeatureEnabled = wheelEnabled,
      referralEnabled = referralEnabled,
      referralRewardType = referralRewardType,
      referralDiscountPercent = referralDiscountPercent.coerceIn(1L, 50L),
      wheelPrizes = wheelPrizes.map { p ->
        if (p.type == "DISCOUNT") p.copy(value = p.value.coerceIn(1L, 50L)) else p
      },
    )
  }

  val hasPendingAppearanceOrImageChanges by remember {
    derivedStateOf {
      cafeName != cafeConfig.cafeName ||
        currency != cafeConfig.currencyLabel ||
        statusNoticeVisible != cafeConfig.statusNoticeVisible ||
        workingHoursVisible != cafeConfig.workingHoursVisible ||
        workingHoursText != cafeConfig.workingHoursText ||
        closedStatusMessage != cafeConfig.closedStatusMessage ||
        !primaryHex.equals(cafeConfig.primaryColorHex, ignoreCase = true) ||
        !accentHex.equals(cafeConfig.accentColorHex, ignoreCase = true) ||
        !backgroundHex.equals(cafeConfig.backgroundColorHex, ignoreCase = true) ||
        fontStyle != cafeConfig.fontStyle ||
        bannerKey != cafeConfig.bannerImageKey ||
        startHeroKey != cafeConfig.startHeroImageKey ||
        signatureKey != cafeConfig.signatureImageKey ||
        promoAds != cafeConfig.promoAds
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (hasPendingAppearanceOrImageChanges) {
      item(key = "unsaved_customize_banner") {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("admin_unsaved_customize_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "لديك تعديلات صور أو ألوان غير محفوظة بعد",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Button(
              onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_save_customize_button"),
            ) {
              Text("حفظ الآن")
            }
          }
        }
      }
    }
    // 1. Identity, colors & features
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("هوية التطبيق والألوان والمزايا", style = MaterialTheme.typography.titleLarge)

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = cafeName,
              onValueChange = { cafeName = it },
              label = { Text("اسم المقهى") },
              singleLine = true,
              modifier = Modifier.weight(1.6f),
            )
            OutlinedTextField(
              value = currency,
              onValueChange = { currency = it },
              label = { Text("العملة") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("مجموعات الألوان الجاهزة (بنقرة واحدة)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandThemePalettes.chunked(2).forEach { rowPalettes ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                rowPalettes.forEach { palette ->
                  val isSelected =
                    primaryHex.equals(palette.primaryHex, ignoreCase = true) &&
                      accentHex.equals(palette.accentHex, ignoreCase = true) &&
                      backgroundHex.equals(palette.backgroundHex, ignoreCase = true)
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color =
                      if (isSelected) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier =
                      Modifier.weight(1f)
                        .border(
                          width = if (isSelected) 2.dp else 1.dp,
                          color =
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                          shape = RoundedCornerShape(16.dp),
                        )
                        .clickable {
                          primaryHex = palette.primaryHex
                          accentHex = palette.accentHex
                          backgroundHex = palette.backgroundHex
                        }
                        .testTag("theme_palette_${palette.id}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = palette.label,
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          maxLines = 2,
                          modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                          Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "مختارة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        palette.swatchesHex.forEach { swatchHex ->
                          Box(
                            modifier =
                              Modifier.size(18.dp)
                                .clip(CircleShape)
                                .background(parseHexColorOrDefault(swatchHex, MaterialTheme.colorScheme.primary))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                          )
                        }
                      }
                    }
                  }
                }
                if (rowPalettes.size == 1) {
                  Spacer(Modifier.weight(1f))
                }
              }
            }
          }

          Text("اللون الأساسي (الأزرار والعناوين)", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AccentColorSwatches.forEach { hex ->
              ColorSwatchCircle(
                hex = hex,
                selected = primaryHex.equals(hex, ignoreCase = true),
                onClick = { primaryHex = hex },
              )
            }
          }

          Text("لون التمييز الثانوي", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AccentColorSwatches.forEach { hex ->
              ColorSwatchCircle(
                hex = hex,
                selected = accentHex.equals(hex, ignoreCase = true),
                onClick = { accentHex = hex },
              )
            }
          }

          Text("لون الخلفية العامة", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BackgroundColorSwatches.forEach { hex ->
              ColorSwatchCircle(
                hex = hex,
                selected = backgroundHex.equals(hex, ignoreCase = true),
                onClick = { backgroundHex = hex },
              )
            }
          }

          TextButton(
            onClick = { showCustomHexEditor = !showCustomHexEditor },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("toggle_custom_hex_editor"),
          ) {
            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (showCustomHexEditor) "إخفاء التخصيص اليدوي (#HEX)"
              else "تخصيص يدوي بأكواد الألوان (#HEX)",
            )
          }

          if (showCustomHexEditor) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              HexColorInputField(
                label = "كود اللون الأساسي (#RRGGBB)",
                value = primaryHex,
                onValueChange = { primaryHex = normalizeHexColorInput(it) },
                modifier = Modifier.fillMaxWidth().testTag("custom_primary_hex_input"),
              )
              HexColorInputField(
                label = "كود لون التمييز (#RRGGBB)",
                value = accentHex,
                onValueChange = { accentHex = normalizeHexColorInput(it) },
                modifier = Modifier.fillMaxWidth().testTag("custom_accent_hex_input"),
              )
              HexColorInputField(
                label = "كود لون الخلفية (#RRGGBB)",
                value = backgroundHex,
                onValueChange = { backgroundHex = normalizeHexColorInput(it) },
                modifier = Modifier.fillMaxWidth().testTag("custom_background_hex_input"),
              )
            }
          }

          val previewBg = parseHexColorOrDefault(backgroundHex, MaterialTheme.colorScheme.background)
          val previewPrimary = parseHexColorOrDefault(primaryHex, MaterialTheme.colorScheme.primary)
          val previewAccent = parseHexColorOrDefault(accentHex, MaterialTheme.colorScheme.secondary)
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = previewBg,
            modifier =
              Modifier.fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .testTag("theme_live_preview_box"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = "معاينة الثيم المباشرة",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = if (previewBg.luminance() > 0.42f) previewPrimary else Color.White,
                )
                Text(
                  text = cafeName.ifBlank { "majd caffe" },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (previewBg.luminance() > 0.42f) previewAccent else Color.White.copy(alpha = 0.85f),
                )
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = previewPrimary,
              ) {
                Text(
                  text = "زر رئيسي",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (previewPrimary.luminance() > 0.42f) Color.Black else Color.White,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }
          }

          Text("نمط الخط", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CafeFontStyle.entries.forEach { style ->
              FilterChip(
                selected = fontStyle == style.name,
                onClick = { fontStyle = style.name },
                label = { Text(style.label) },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "إظهار بطاقة الولاء (10 طلبات)",
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(checked = couponEnabled, onCheckedChange = { couponEnabled = it })
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "تفعيل دولاب الحظ",
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(checked = wheelEnabled, onCheckedChange = { wheelEnabled = it })
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_cafe_customization_button"),
          ) {
            Text("تطبيق الألوان والإعدادات فوراً")
          }
        }
      }
    }

    // 1a. Closed Notice & Customizable Working Hours Card
    item(key = "admin_working_hours_settings") {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_working_hours_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("عبارة الإغلاق وأوقات الدوام", style = MaterialTheme.typography.titleLarge)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text("إظهار شارة وعبارة «مغلق حالياً / مفتوح الآن»", style = MaterialTheme.typography.bodyLarge)
              Text(
                text = "عطّل هذا الخيار لإخفاء عبارة الإغلاق وشارة الحالة عن الزبائن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = statusNoticeVisible,
              onCheckedChange = { statusNoticeVisible = it },
              modifier = Modifier.testTag("admin_status_notice_visible_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text("إظهار أوقات الدوام", style = MaterialTheme.typography.bodyLarge)
              Text(
                text = "تظهر أوقات الدوام ضمن تنبيه الإغلاق وأعلى القائمة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = workingHoursVisible,
              onCheckedChange = { workingHoursVisible = it },
              modifier = Modifier.testTag("admin_working_hours_visible_switch"),
            )
          }

          OutlinedTextField(
            value = workingHoursText,
            onValueChange = { workingHoursText = it.take(120) },
            label = { Text("أوقات الدوام المخصصة") },
            placeholder = { Text("مثال: يومياً من 8:00 صباحاً حتى 10:00 مساءً") },
            supportingText = { Text("${workingHoursText.length}/120") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_working_hours_input"),
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(
              "يومياً من 8:00 صباحاً حتى 10:00 مساءً",
              "يومياً من 9:00 صباحاً حتى 11:00 مساءً",
              "السبت - الخميس: 8:00 ص - 9:00 م",
            ).forEachIndexed { idx, preset ->
              AssistChip(
                onClick = { workingHoursText = preset },
                label = { Text(preset) },
                modifier = Modifier.testTag("working_hours_preset_$idx"),
              )
            }
          }

          OutlinedTextField(
            value = closedStatusMessage,
            onValueChange = { closedStatusMessage = it.take(160) },
            label = { Text("عبارة التوضيح عند الإغلاق") },
            placeholder = { Text("مثال: المقهى مغلق حالياً ولا يستقبل طلبات عن بُعد") },
            supportingText = { Text("${closedStatusMessage.length}/160") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("admin_closed_message_input"),
          )

          if (statusNoticeVisible) {
            Text(
              text = "معاينة شكل عبارة الإغلاق للزبائن:",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
            CafeClosedStatusBanner(
              closedMessage = closedStatusMessage,
              workingHoursText = workingHoursText,
              showWorkingHours = workingHoursVisible,
              modifier = Modifier.testTag("admin_closed_notice_preview"),
            )
          } else {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "عبارة «مغلق حالياً» وأوقات الدوام مخفية حالياً عن شاشات الزبائن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_working_hours_button"),
          ) {
            Text("حفظ حالة الإغلاق وأوقات الدوام")
          }
        }
      }
    }

    // 1b. Wide Rectangular Promotional Banner Ads Editor
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_promo_ads_editor_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.padding(end = 8.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("إعلانات العروض والحسم (${promoAds.size}/10)", style = MaterialTheme.typography.titleLarge)
              }
              Text(
                text = "تظهر كـ بنر مستطيل عريض للزبائن في الصفحة الرئيسية مع صورة المنتج والعبارة وقيمة الحسم.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (promoAds.size < 10) {
              TextButton(
                onClick = {
                  promoAds =
                    promoAds + PromoBannerAd(
                      id = "promo_${System.currentTimeMillis()}_${promoAds.size}",
                      title = "عرض خاص اليوم",
                      subtitle = "اطلب مشروبك المفضل الآن",
                      discountBadge = "حسم 20%",
                      imageUrl = "preset:signature",
                      active = true,
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("add_promo_ad_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة إعلان")
              }
            }
          }

          fun updateAdAt(idx: Int, adId: String, transform: (PromoBannerAd) -> PromoBannerAd) {
            promoAds =
              promoAds.mapIndexed { i, current ->
                val matched = if (adId.isNotBlank()) current.id == adId else i == idx
                if (matched) transform(current) else current
              }
          }

          promoAds.forEachIndexed { idx, ad ->
            key(ad.id.ifBlank { "ad_$idx" }) {
              val targetId = ad.id
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "إعلان رقم ${idx + 1}",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Switch(
                        checked = ad.active,
                        onCheckedChange = { checked ->
                          updateAdAt(idx, targetId) { it.copy(active = checked) }
                        },
                      )
                      IconButton(
                        onClick = {
                          promoAds =
                            promoAds.filterIndexed { i, current ->
                              if (targetId.isNotBlank()) current.id != targetId else i != idx
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف الإعلان ${idx + 1}")
                      }
                    }
                  }

                  EditableImagePickerRow(
                    label = "صورة المنتج في الإعلان",
                    imageKey = ad.imageUrl,
                    onImageKeyChange = { newImg ->
                      updateAdAt(idx, targetId) { it.copy(imageUrl = newImg) }
                    },
                    testTagPrefix = "promo_ad_image_$idx",
                    preset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
                  )

                  OutlinedTextField(
                    value = ad.title,
                    onValueChange = { v ->
                      updateAdAt(idx, targetId) { it.copy(title = v.take(80)) }
                    },
                    label = { Text("العبارة الرئيسية للإعلان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("promo_ad_title_$idx"),
                  )

                  OutlinedTextField(
                    value = ad.subtitle,
                    onValueChange = { v ->
                      updateAdAt(idx, targetId) { it.copy(subtitle = v.take(160)) }
                    },
                    label = { Text("وصف مختصر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("promo_ad_subtitle_$idx"),
                  )

                  OutlinedTextField(
                    value = ad.discountBadge,
                    onValueChange = { v ->
                      updateAdAt(idx, targetId) { it.copy(discountBadge = v.take(30)) }
                    },
                    label = { Text("نص الحسم (مثال: حسم 25% أو عرض 1+1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("promo_ad_discount_$idx"),
                  )

                  val selectedLinkType = PromoLinkType.fromRaw(ad.linkType)
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Link,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Text("ربط الإعلان عند الضغط", style = MaterialTheme.typography.labelLarge)
                  }
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    PromoLinkType.entries.forEach { linkOpt ->
                      FilterChip(
                        selected = selectedLinkType == linkOpt,
                        onClick = {
                          updateAdAt(idx, targetId) { current ->
                            val currentType = PromoLinkType.fromRaw(current.linkType)
                            val defaultTarget =
                              when (linkOpt) {
                                PromoLinkType.NONE -> ""
                                PromoLinkType.MENU_ITEM ->
                                  menuItems.firstOrNull { it.id == current.linkTarget }?.id
                                    ?: menuItems.firstOrNull()?.id.orEmpty()
                                PromoLinkType.APP_PAGE ->
                                  if (PromoAppPage.entries.any { it.name == current.linkTarget }) current.linkTarget
                                  else PromoAppPage.MENU.name
                                PromoLinkType.EXTERNAL_URL ->
                                  if (currentType == PromoLinkType.EXTERNAL_URL) current.linkTarget else ""
                              }
                            current.copy(linkType = linkOpt.name, linkTarget = defaultTarget)
                          }
                        },
                        label = { Text(linkOpt.label) },
                        modifier = Modifier.testTag("promo_ad_link_type_${idx}_${linkOpt.name}"),
                      )
                    }
                  }

                  when (selectedLinkType) {
                    PromoLinkType.NONE -> Unit
                    PromoLinkType.MENU_ITEM -> {
                      if (menuItems.isEmpty()) {
                        Text(
                          text = "أضف أصنافاً في القائمة لربط هذا الإعلان بأحدها.",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      } else {
                        FlowRow(
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                          verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          menuItems.take(24).forEach { item ->
                            FilterChip(
                              selected = ad.linkTarget == item.id,
                              onClick = {
                                updateAdAt(idx, targetId) { it.copy(linkTarget = item.id) }
                              },
                              label = { Text(item.name) },
                              modifier = Modifier.testTag("promo_ad_link_item_${idx}_${item.id}"),
                            )
                          }
                        }
                      }
                    }
                    PromoLinkType.APP_PAGE -> {
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        PromoAppPage.entries.forEach { page ->
                          FilterChip(
                            selected = ad.linkTarget == page.name,
                            onClick = {
                              updateAdAt(idx, targetId) { it.copy(linkTarget = page.name) }
                            },
                            label = { Text(page.label) },
                            modifier = Modifier.testTag("promo_ad_link_page_${idx}_${page.name}"),
                          )
                        }
                      }
                    }
                    PromoLinkType.EXTERNAL_URL -> {
                      OutlinedTextField(
                        value = ad.linkTarget,
                        onValueChange = { url ->
                          updateAdAt(idx, targetId) { it.copy(linkTarget = url.take(300)) }
                        },
                        label = { Text("الرابط الخارجي (https://...)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth().testTag("promo_ad_link_url_$idx"),
                      )
                    }
                  }
                }
              }
            }
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_promo_ads_button"),
          ) {
            Text("حفظ الإعلانات العريضة")
          }
        }
      }
    }

    // 1c. Menu Categories (الكاتيجوري) quick customizer card
    item {
      val effectiveCats =
        remember(cafeConfig.menuCategories, menuItems) {
          MenuCategoryLogic.effectiveCategoriesForAdmin(cafeConfig.menuCategories, menuItems)
        }
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_customize_categories_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("تصنيفات القائمة (الكاتيجوري)", style = MaterialTheme.typography.titleLarge)
          }
          Text(
            text = "أضف تصنيفات، غيّر أسماءها وأماكن ترتيبها، أو أخفِ أي تصنيف مع جميع أصنافه عن الزبائن.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            effectiveCats.forEach { cat ->
              Surface(
                shape = RoundedCornerShape(999.dp),
                color =
                  if (cat.active) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = if (cat.active) cat.name else "${cat.name} (مخفي)",
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (cat.active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }
          }
          OutlinedButton(
            onClick = { showCategoryManager = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("customize_open_categories_button"),
          ) {
            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("إدارة وتخصيص الكاتيجوري")
          }
        }
      }
    }

    // 2. All Editable Images (Start Hero, Menu Banner, Rewards Signature)
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_images_editor_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("صور التطبيق (جميعها قابلة للتعديل)", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "عدّل صورة واجهة البداية وغلاف القائمة وصورة المكافآت من المعرض أو عبر رابط URL.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          EditableImagePickerRow(
            label = "صورة واجهة البداية",
            imageKey = startHeroKey,
            onImageKeyChange = { startHeroKey = it },
            testTagPrefix = "start_hero_image",
            preset = ImagePickerEncoder.ImagePreset.BANNER,
          )

          EditableImagePickerRow(
            label = "صورة غلاف القائمة الرئيسية",
            imageKey = bannerKey,
            onImageKeyChange = { bannerKey = it },
            testTagPrefix = "banner_image",
            preset = ImagePickerEncoder.ImagePreset.BANNER,
          )

          EditableImagePickerRow(
            label = "صورة صفحة المكافآت ودولاب الحظ",
            imageKey = signatureKey,
            onImageKeyChange = { signatureKey = it },
            testTagPrefix = "signature_image",
            preset = ImagePickerEncoder.ImagePreset.BANNER,
          )

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("save_images_button"),
          ) {
            Text("حفظ جميع الصور")
          }
        }
      }
    }

    // 3. Editable Start Interface Texts, Highlights, & Dynamic Custom Fields
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_start_interface_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("واجهة البداية (نصوص وحقول قابلة للتعديل)", style = MaterialTheme.typography.titleLarge)

          OutlinedTextField(
            value = startBadgeText,
            onValueChange = { startBadgeText = it.take(80) },
            label = { Text("شارة الغلاف العلوية") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = startTitle,
            onValueChange = { startTitle = it.take(80) },
            label = { Text("عنوان واجهة البداية") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = startSubtitle,
            onValueChange = { startSubtitle = it.take(300) },
            label = { Text("الوصف الترحيبي في الغلاف") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = startCardTitle,
            onValueChange = { startCardTitle = it.take(100) },
            label = { Text("عنوان بطاقة الدخول") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = startCardSubtitle,
            onValueChange = { startCardSubtitle = it.take(300) },
            label = { Text("نص الشرح في بطاقة الدخول") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )

          HorizontalDivider()

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "نقاط المميزات (${startHighlights.size}/10)",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              modifier = Modifier.padding(end = 8.dp),
            )
            if (startHighlights.size < 10) {
              TextButton(
                onClick = { startHighlights = startHighlights + "ميزة جديدة" },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة نقطة")
              }
            }
          }

          startHighlights.forEachIndexed { idx, line ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = line,
                onValueChange = { updated ->
                  startHighlights = startHighlights.toMutableList().also { it[idx] = updated.take(200) }
                },
                label = { Text("نقطة ${idx + 1}") },
                modifier = Modifier.weight(1f),
              )
              if (startHighlights.size > 1) {
                IconButton(
                  onClick = { startHighlights = startHighlights.toMutableList().also { it.removeAt(idx) } },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Filled.Delete, contentDescription = "حذف النقطة ${idx + 1}")
                }
              }
            }
          }

          HorizontalDivider()

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Column(modifier = Modifier.padding(end = 8.dp)) {
              Text("حقول مخصصة (${startCustomFields.size}/12)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
              Text(
                text = "أضف حقول عرض في شاشة البداية (مثل أوقات الدوام) أو حقول إدخال إضافية للزبون عند التسجيل.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (startCustomFields.size < 12) {
              TextButton(
                onClick = {
                  val nextIdx = startCustomFields.size + 1
                  startCustomFields =
                    startCustomFields + StartCustomField(
                      id = "field_${System.currentTimeMillis()}_$nextIdx",
                      label = "معلومة إضافية",
                      value = "",
                      inputRequiredForCustomer = false,
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("add_start_custom_field_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة حقل")
              }
            }
          }

          startCustomFields.forEachIndexed { idx, field ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = field.label,
                    onValueChange = { v ->
                      startCustomFields = startCustomFields.toMutableList().also {
                        it[idx] = field.copy(label = v.take(60))
                      }
                    },
                    label = { Text("عنوان الحقل ${idx + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(
                    onClick = { startCustomFields = startCustomFields.toMutableList().also { it.removeAt(idx) } },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف الحقل ${idx + 1}")
                  }
                }
                OutlinedTextField(
                  value = field.value,
                  onValueChange = { v ->
                    startCustomFields = startCustomFields.toMutableList().also {
                      it[idx] = field.copy(value = v.take(200))
                    }
                  },
                  label = {
                    Text(if (field.inputRequiredForCustomer) "نص تلميحي للزبون" else "القيمة الظاهرة في البداية")
                  },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = if (field.inputRequiredForCustomer) "حقل إدخال في تسجيل الزبون" else "حقل عرض في شاشة البداية",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                  )
                  Switch(
                    checked = field.inputRequiredForCustomer,
                    onCheckedChange = { checked ->
                      startCustomFields = startCustomFields.toMutableList().also {
                        it[idx] = field.copy(inputRequiredForCustomer = checked)
                      }
                    },
                  )
                }
              }
            }
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("save_start_interface_button"),
          ) {
            Text("حفظ واجهة البداية والحقول")
          }
        }
      }
    }

    // 4. Editable About & Copyrights Section
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_about_editor_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("قسم حول التطبيق والحقوق", style = MaterialTheme.typography.titleLarge)
          OutlinedTextField(
            value = aboutTitle,
            onValueChange = { aboutTitle = it.take(100) },
            label = { Text("عنوان قسم حول") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("about_title_input"),
          )
          OutlinedTextField(
            value = aboutBody,
            onValueChange = { aboutBody = it.take(1500) },
            label = { Text("نص التعريف والمعلومات") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("about_body_input"),
          )
          OutlinedTextField(
            value = copyrightText,
            onValueChange = { copyrightText = it.take(200) },
            label = { Text("نص الحقوق والملكية") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("about_copyright_input"),
          )
          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("save_about_button"),
          ) {
            Text("حفظ نصوص حول والحقوق")
          }
        }
      }
    }

    // 5. Spin wheel segments editor
    item {
      val slicePalette = WheelSliceColorSwatches
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_wheel_editor_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.padding(end = 8.dp)) {
              Text("أقسام دولاب الحظ (${wheelPrizes.size}/12)", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "خصّص الجوائز ونسب الحسم والألوان وتُحدّث فوراً من Firestore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (wheelPrizes.size < 12) {
              TextButton(
                onClick = {
                  val nextColor = slicePalette[wheelPrizes.size % slicePalette.size]
                  wheelPrizes =
                    wheelPrizes + WheelPrize(
                      label = "حسم 10%",
                      type = "DISCOUNT",
                      value = 10L,
                      colorHex = nextColor,
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("add_wheel_segment_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة")
              }
            }
          }

          wheelPrizes.forEachIndexed { idx, prize ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier.size(28.dp)
                        .clip(CircleShape)
                        .background(parseHexColorOrDefault(prize.colorHex, MaterialTheme.colorScheme.primary))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable {
                          val nextIdx = (slicePalette.indexOfFirst { it.equals(prize.colorHex, true) } + 1) % slicePalette.size
                          wheelPrizes = wheelPrizes.toMutableList().also {
                            it[idx] = prize.copy(colorHex = slicePalette[nextIdx])
                          }
                        }
                  )
                  OutlinedTextField(
                    value = prize.label,
                    onValueChange = { newLabel ->
                      wheelPrizes = wheelPrizes.toMutableList().also {
                        it[idx] = prize.copy(label = newLabel.take(24))
                      }
                    },
                    label = { Text("عنوان القسم ${idx + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                  if (wheelPrizes.size > 2) {
                    IconButton(
                      onClick = {
                        wheelPrizes = wheelPrizes.toMutableList().also { it.removeAt(idx) }
                      },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(Icons.Filled.Delete, contentDescription = "حذف القسم ${idx + 1}")
                    }
                  }
                }

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = prize.type == "DISCOUNT",
                    onClick = {
                      wheelPrizes = wheelPrizes.toMutableList().also {
                        it[idx] = prize.copy(type = "DISCOUNT", value = prize.value.coerceIn(5L, 50L))
                      }
                    },
                    label = { Text("حسم") },
                  )
                  FilterChip(
                    selected = prize.type == "FREE_DRINK",
                    onClick = {
                      wheelPrizes = wheelPrizes.toMutableList().also {
                        it[idx] = prize.copy(type = "FREE_DRINK", value = 1L)
                      }
                    },
                    label = { Text("مشروب مجاني") },
                  )
                  FilterChip(
                    selected = prize.type == "TRY_AGAIN",
                    onClick = {
                      wheelPrizes = wheelPrizes.toMutableList().also {
                        it[idx] = prize.copy(type = "TRY_AGAIN", value = 0L)
                      }
                    },
                    label = { Text("حظ أوفر") },
                  )
                }

                if (prize.type == "DISCOUNT") {
                  OutlinedTextField(
                    value = if (prize.value > 0L) prize.value.toString() else "",
                    onValueChange = { raw ->
                      val parsed = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                      wheelPrizes = wheelPrizes.toMutableList().also {
                        it[idx] = prize.copy(value = parsed.coerceIn(0L, 50L))
                      }
                    },
                    label = { Text("نسبة الحسم % (الحد الأقصى 50)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_wheel_segments_button"),
          ) {
            Text("حفظ أقسام الدولاب")
          }
        }
      }
    }

    // 5b. Referral Program Rewards Settings
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_referral_settings_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("برنامج كود الإحالة (دعوة الأصدقاء)", style = MaterialTheme.typography.titleLarge)
          }
          Text(
            text = "يحصل كل زبون على كود فريد؛ وعند استخدامه من زبون آخر تُمنح مكافأة الدعوة للزبون الأول تلقائياً.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "تفعيل نظام كود الدعوة للزبائن",
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(
              checked = referralEnabled,
              onCheckedChange = { referralEnabled = it },
              modifier = Modifier.testTag("referral_enabled_switch"),
            )
          }

          val activeRewardType = ReferralRewardType.fromRaw(referralRewardType)
          Text("نوع مكافأة الزبون الداعي", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ReferralRewardType.entries.forEach { rewardType ->
              FilterChip(
                selected = activeRewardType == rewardType,
                onClick = { referralRewardType = rewardType.name },
                label = { Text(rewardType.label) },
                modifier = Modifier.testTag("referral_reward_type_${rewardType.name}"),
              )
            }
          }

          if (activeRewardType == ReferralRewardType.DISCOUNT) {
            OutlinedTextField(
              value = if (referralDiscountPercent > 0L) referralDiscountPercent.toString() else "",
              onValueChange = { raw ->
                val parsed = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                referralDiscountPercent = parsed.coerceIn(0L, 50L)
              },
              label = { Text("نسبة الحسم % للداعي (1 - 50)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("referral_discount_input"),
            )
          }

          Button(
            onClick = { onUpdateCafeConfig(buildUpdatedConfig()) },
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_referral_settings_button"),
          ) {
            Text("حفظ إعدادات الدعوة")
          }
        }
      }
    }

    // 6. Broadcast composer
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("إرسال إشعار عام لجميع الزبائن", style = MaterialTheme.typography.titleLarge)
          OutlinedTextField(
            value = broadcastTitle,
            onValueChange = { broadcastTitle = it },
            label = { Text("عنوان الإشعار") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input"),
          )
          OutlinedTextField(
            value = broadcastBody,
            onValueChange = { broadcastBody = it },
            label = { Text("نص الرسالة") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("broadcast_body_input"),
          )
          Button(
            onClick = {
              onSendBroadcast(broadcastTitle, broadcastBody) {
                broadcastTitle = ""
                broadcastBody = ""
              }
            },
            enabled = broadcastTitle.isNotBlank() && broadcastBody.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("send_broadcast_button"),
          ) {
            Text("إرسال الإشعار للجميع")
          }
        }
      }
    }

    // 7. Multi-Admin Email Access Management
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_emails_manager_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("مشرفو لوحة التحكم (صلاحيات كاملة)", style = MaterialTheme.typography.titleLarge)
          }
          Text(
            text = "أي بريد إلكتروني مضاف هنا يفتح لوحة التحكم بجميع الصلاحيات الكاملة فور تسجيل الدخول بحساب Google.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = AdminEmailLogic.PRIMARY_ADMIN_EMAIL,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text = "المشرف الأساسي • محمي ولا يمكن حذفه",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          when (adminEmailsState) {
            is UiState.Loading -> {
              Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp))
              }
            }
            is UiState.Error -> {
              Text(
                text = adminEmailsState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            is UiState.Success -> {
              val extraAdmins =
                adminEmailsState.data.filterNot { AdminEmailLogic.isProtectedPrimary(it.email.ifBlank { it.id }) }
              extraAdmins.forEach { adminEntry ->
                val emailText = adminEntry.email.ifBlank { adminEntry.id }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.fillMaxWidth().testTag("admin_email_row_$emailText"),
                ) {
                  Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = emailText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                      )
                      Text(
                        text = "صلاحيات كاملة لإدارة المقهى",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(
                      onClick = { onRemoveAdminEmail(emailText) },
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .testTag("remove_admin_email_$emailText"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "إزالة المشرف $emailText",
                        tint = MaterialTheme.colorScheme.error,
                      )
                    }
                  }
                }
              }
            }
          }

          OutlinedTextField(
            value = newAdminEmailInput,
            onValueChange = { newAdminEmailInput = it.take(120) },
            label = { Text("بريد المشرف الجديد (Gmail)") },
            placeholder = { Text("admin@example.com") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_email_input"),
          )

          Button(
            onClick = {
              onAddAdminEmail(newAdminEmailInput) {
                newAdminEmailInput = ""
              }
            },
            enabled = AdminEmailLogic.isValidEmail(newAdminEmailInput),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("add_admin_email_button"),
          ) {
            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("إضافة مشرف")
          }
        }
      }
    }
  }

  if (showCategoryManager) {
    val effectiveCats =
      remember(cafeConfig.menuCategories, menuItems) {
        MenuCategoryLogic.effectiveCategoriesForAdmin(cafeConfig.menuCategories, menuItems)
      }
    CategoryManagerSheet(
      categories = effectiveCats,
      menuItems = menuItems,
      onSaveCategories = onSaveCategories,
      onDismiss = { showCategoryManager = false },
    )
  }
}

@Composable
private fun HexColorInputField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isValid = isValidHexColor(value)
  val previewColor = parseHexColorOrDefault(value, MaterialTheme.colorScheme.primary)
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    singleLine = true,
    isError = value.isNotEmpty() && !isValid,
    supportingText = {
      if (value.isNotEmpty() && !isValid) {
        Text("أدخل 6 خانات سداسية عشرية بصيغة #RRGGBB")
      }
    },
    leadingIcon = {
      Box(
        modifier =
          Modifier.size(22.dp)
            .clip(CircleShape)
            .background(previewColor)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
      )
    },
    modifier = modifier,
  )
}

@Composable
private fun ColorSwatchCircle(
  hex: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val swatchColor = parseHexColorOrDefault(hex, MaterialTheme.colorScheme.primary)
  Box(
    modifier =
      Modifier.size(38.dp)
        .clip(CircleShape)
        .background(swatchColor)
        .border(
          width = if (selected) 3.dp else 1.dp,
          color =
            if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.outline,
          shape = CircleShape,
        )
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    if (selected) {
      Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = "مختار",
        tint = if (swatchColor.luminance() > 0.42f) Color.Black else Color.White,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

