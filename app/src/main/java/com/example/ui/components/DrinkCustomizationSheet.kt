package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.CafeFormatters
import com.example.data.CustomizationMode
import com.example.data.DrinkCustomizationLogic
import com.example.data.MenuCategory
import com.example.data.MenuItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DrinkCustomizationSheet(
  item: MenuItem,
  menuCategories: List<MenuCategory> = emptyList(),
  currencyLabel: String,
  cafeOpen: Boolean,
  statusNoticeVisible: Boolean = true,
  initialQuantity: Int = 1,
  initialSummary: String = "",
  confirmActionLabel: String = "إضافة للسلة",
  onConfirmAdd: (quantity: Int, customizationSummary: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val mode =
    remember(item.category, menuCategories) {
      DrinkCustomizationLogic.modeForCategory(item.category, menuCategories)
    }
  val parsedInitial =
    remember(item.id, initialSummary, mode) {
      DrinkCustomizationLogic.parseSummary(initialSummary, mode)
    }

  var selectedSize by remember(item.id, initialSummary) { mutableStateOf(parsedInitial.size) }
  var selectedSugar by remember(item.id, initialSummary) { mutableStateOf(parsedInitial.sugar) }
  var selectedPastryOption by remember(item.id, initialSummary) {
    mutableStateOf(parsedInitial.pastryOption)
  }
  var customNote by remember(item.id, initialSummary) { mutableStateOf(parsedInitial.customNote) }
  var quantity by remember(item.id, initialQuantity) { mutableIntStateOf(initialQuantity.coerceIn(1, 20)) }

  val summaryText =
    remember(mode, selectedSize, selectedSugar, selectedPastryOption, customNote) {
      if (mode == CustomizationMode.DRINK) {
        DrinkCustomizationLogic.buildDrinkSummary(
          size = selectedSize,
          sugar = selectedSugar,
          customNote = customNote,
        )
      } else {
        DrinkCustomizationLogic.buildPastrySummary(
          servingOption = selectedPastryOption,
          customNote = customNote,
        )
      }
    }
  val effectiveUnitPrice =
    remember(item.price, summaryText) {
      DrinkCustomizationLogic.effectiveUnitPrice(item.price, summaryText)
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("drink_customization_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CafeImage(
          imageKey = item.imageUrl,
          contentDescription = item.name,
          modifier = Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (item.category.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            ) {
              Text(
                text = item.category,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = CafeFormatters.formatPrice(effectiveUnitPrice, currencyLabel),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      if (item.description.isNotBlank()) {
        Text(
          text = item.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      HorizontalDivider()

      val chipColors =
        FilterChipDefaults.filterChipColors(
          selectedContainerColor = MaterialTheme.colorScheme.primary,
          selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
          selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          labelColor = MaterialTheme.colorScheme.onSurface,
        )

      if (mode == CustomizationMode.DRINK) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "الحجم",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "عادي بالسعر المسجل (${CafeFormatters.formatPrice(item.price, currencyLabel)}) • دبل يضاعف السعر (${CafeFormatters.formatPrice(item.price * 2.0, currencyLabel)})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DrinkCustomizationLogic.drinkSizes.forEach { size ->
              val isSelected = selectedSize == size
              FilterChip(
                selected = isSelected,
                onClick = { selectedSize = size },
                label = { Text(size) },
                leadingIcon =
                  if (isSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("customize_size_$size"),
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "مستوى السكر",
            style = MaterialTheme.typography.titleMedium,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DrinkCustomizationLogic.drinkSugarLevels.forEach { sugar ->
              val isSelected = selectedSugar == sugar
              FilterChip(
                selected = isSelected,
                onClick = { selectedSugar = if (isSelected) "" else sugar },
                label = { Text(sugar) },
                leadingIcon =
                  if (isSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("customize_sugar_$sugar"),
              )
            }
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "طريقة التقديم",
            style = MaterialTheme.typography.titleMedium,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DrinkCustomizationLogic.pastryOptions.forEach { option ->
              val isSelected = selectedPastryOption == option
              FilterChip(
                selected = isSelected,
                onClick = { selectedPastryOption = option },
                label = { Text(option) },
                leadingIcon =
                  if (isSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                colors = chipColors,
                modifier = Modifier.testTag("customize_pastry_$option"),
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = customNote,
        onValueChange = { if (it.length <= 50) customNote = it },
        label = { Text("ملاحظات إضافية (اختياري)") },
        placeholder = { Text("مثال: كوب إضافي، حرارة أخف...") },
        leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
        singleLine = true,
        supportingText = {
          Text("${customNote.length}/50")
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().testTag("customize_manual_note_input"),
      )

      if (summaryText.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth().testTag("customize_summary_preview"),
        ) {
          Text(
            text = "المواصفات المختارة: $summaryText",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          )
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { if (quantity > 1) quantity-- },
              enabled = cafeOpen && quantity > 1,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("customize_qty_minus"),
            ) {
              Icon(Icons.Filled.Remove, contentDescription = "إنقاص الكمية")
            }
            Text(
              text = "$quantity",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              modifier = Modifier.padding(horizontal = 8.dp),
            )
            IconButton(
              onClick = { if (quantity < 20) quantity++ },
              enabled = cafeOpen && quantity < 20,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("customize_qty_plus"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "زيادة الكمية")
            }
          }
        }

        val canConfirm = cafeOpen && item.available
        Button(
          onClick = {
            onConfirmAdd(quantity, summaryText)
            onDismiss()
          },
          enabled = canConfirm,
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 52.dp)
              .minimumInteractiveComponentSize()
              .testTag("confirm_customize_add_button"),
        ) {
          Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              when {
                !item.available -> "غير متوفر حالياً"
                cafeOpen -> "$confirmActionLabel • ${CafeFormatters.formatPrice(effectiveUnitPrice * quantity, currencyLabel)}"
                statusNoticeVisible -> "المقهى مغلق حالياً"
                else -> "استقبال الطلبات متوقف حالياً"
              },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          )
        }
      }
      Spacer(Modifier.height(16.dp))
    }
  }
}
