package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeConfig
import com.example.data.CafeFormatters
import com.example.data.CustomizationMode
import com.example.data.DrinkCustomizationLogic
import com.example.data.MenuCategory
import com.example.data.MenuCategoryLogic
import com.example.data.MenuItem
import com.example.data.UiState
import com.example.ui.components.CafeImage
import com.example.ui.components.EditableImagePickerRow
import com.example.ui.components.ImagePickerEncoder

private const val ADMIN_ALL_CATEGORY = "الكل"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMenuTab(
  cafeConfig: CafeConfig,
  menuItemsState: UiState<List<MenuItem>>,
  onSaveMenuItem: (String?, String, String, String, Double, String, Boolean, Boolean, Long, () -> Unit) -> Unit,
  onDeleteMenuItem: (String) -> Unit,
  onSaveCategories: (List<MenuCategory>, String?, String?, () -> Unit) -> Unit,
) {
  var editingItem by remember { mutableStateOf<MenuItem?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var showCategoryManager by remember { mutableStateOf(false) }
  var selectedCategoryFilter by remember { mutableStateOf(ADMIN_ALL_CATEGORY) }

  val rawItems = (menuItemsState as? UiState.Success)?.data ?: emptyList()
  val effectiveCategories =
    remember(cafeConfig.menuCategories, rawItems) {
      MenuCategoryLogic.effectiveCategoriesForAdmin(cafeConfig.menuCategories, rawItems)
    }
  val categoryOptions = remember(effectiveCategories) { effectiveCategories.map { it.name } }
  val sortedItems =
    remember(rawItems, effectiveCategories) {
      MenuCategoryLogic.sortMenuItemsByCategoryOrder(rawItems, effectiveCategories)
    }
  val filteredItems =
    remember(sortedItems, selectedCategoryFilter) {
      if (selectedCategoryFilter == ADMIN_ALL_CATEGORY) {
        sortedItems
      } else {
        sortedItems.filter { it.category.trim().equals(selectedCategoryFilter.trim(), ignoreCase = true) }
      }
    }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("admin_add_menu_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "إضافة صنف جديد")
      }
    },
  ) { inner ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(inner),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item(key = "admin_categories_header") {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("admin_categories_summary_card"),
        ) {
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(
              modifier = Modifier.padding(end = 8.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Category,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "التصنيفات (الكاتيجوري) والأصناف",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Text(
                text = "${effectiveCategories.size} تصنيف • ${rawItems.size} صنف في القائمة",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
            Button(
              onClick = { showCategoryManager = true },
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_manage_categories_button"),
            ) {
              Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("تخصيص الكاتيجوري")
            }
          }
        }
      }

      item(key = "admin_category_filter_chips") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item(key = "filter_all") {
            FilterChip(
              selected = selectedCategoryFilter == ADMIN_ALL_CATEGORY,
              onClick = { selectedCategoryFilter = ADMIN_ALL_CATEGORY },
              label = { Text("الكل (${rawItems.size})") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
          }
          items(effectiveCategories, key = { it.id }, contentType = { "admin_cat_chip" }) { cat ->
            val count = rawItems.count { it.category.trim().equals(cat.name.trim(), ignoreCase = true) }
            FilterChip(
              selected = selectedCategoryFilter.equals(cat.name, ignoreCase = true),
              onClick = { selectedCategoryFilter = cat.name },
              leadingIcon =
                if (!cat.active) {
                  {
                    Icon(
                      imageVector = Icons.Filled.VisibilityOff,
                      contentDescription = "مخفي",
                      modifier = Modifier.size(15.dp),
                    )
                  }
                } else null,
              label = { Text("${cat.name} ($count)") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                ),
              modifier = Modifier.testTag("admin_cat_filter_${cat.id}"),
            )
          }
        }
      }

      if (filteredItems.isEmpty()) {
        item(key = "admin_menu_empty") {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("لا توجد أصناف في هذا التصنيف بعد", style = MaterialTheme.typography.titleMedium)
              OutlinedButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("إضافة صنف")
              }
            }
          }
        }
      } else {
        items(filteredItems, key = { it.id }, contentType = { "admin_menu_item" }) { item ->
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().testTag("admin_menu_item_${item.id}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CafeImage(
                  imageKey = item.imageUrl,
                  contentDescription = item.name,
                  targetSizePx = 220,
                  modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    if (item.featured) {
                      Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "مميز",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                    Text(
                      text = item.name,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = "${item.category} • ${CafeFormatters.formatPrice(item.price, cafeConfig.currencyLabel)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = if (item.available) "متوفر للطلب" else "مخفي مؤقتاً",
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (item.available) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Switch(
                    checked = item.available,
                    onCheckedChange = { isAvail ->
                      onSaveMenuItem(
                        item.id,
                        item.name,
                        item.description,
                        item.category,
                        item.price,
                        item.imageUrl,
                        isAvail,
                        item.featured,
                        item.sortOrder,
                      ) {}
                    },
                    modifier = Modifier.testTag("admin_toggle_avail_${item.id}"),
                  )
                  IconButton(
                    onClick = { editingItem = item },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_edit_item_${item.id}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = "تعديل ${item.name}")
                  }
                  IconButton(
                    onClick = { onDeleteMenuItem(item.id) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_delete_item_${item.id}"),
                  ) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف ${item.name}")
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog || editingItem != null) {
    val defaultCat =
      editingItem?.category
        ?: if (selectedCategoryFilter != ADMIN_ALL_CATEGORY) selectedCategoryFilter
        else categoryOptions.firstOrNull() ?: "إسبريسو"
    MenuItemEditorDialog(
      existing = editingItem,
      initialCategory = defaultCat,
      categoryOptions = categoryOptions,
      currencyLabel = cafeConfig.currencyLabel,
      onDismiss = {
        showCreateDialog = false
        editingItem = null
      },
      onSave = { name, desc, cat, price, img, avail, feat, order ->
        onSaveMenuItem(editingItem?.id, name, desc, cat, price, img, avail, feat, order) {
          showCreateDialog = false
          editingItem = null
        }
      },
    )
  }

  if (showCategoryManager) {
    CategoryManagerSheet(
      categories = effectiveCategories,
      menuItems = rawItems,
      onSaveCategories = onSaveCategories,
      onDismiss = { showCategoryManager = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuItemEditorDialog(
  existing: MenuItem?,
  initialCategory: String,
  categoryOptions: List<String>,
  currencyLabel: String,
  onDismiss: () -> Unit,
  onSave: (String, String, String, Double, String, Boolean, Boolean, Long) -> Unit,
) {
  val dialogKey = existing?.id ?: "__new__"
  var name by remember(dialogKey) { mutableStateOf(existing?.name.orEmpty()) }
  var description by remember(dialogKey) { mutableStateOf(existing?.description.orEmpty()) }
  var category by remember(dialogKey, initialCategory) { mutableStateOf(existing?.category ?: initialCategory) }
  var priceStr by remember(dialogKey) { mutableStateOf(existing?.price?.toString() ?: "120") }
  var sortOrderStr by remember(dialogKey) { mutableStateOf((existing?.sortOrder ?: 10L).toString()) }
  var imageUrl by remember(dialogKey) { mutableStateOf(existing?.imageUrl ?: "preset:signature") }
  var available by remember(dialogKey) { mutableStateOf(existing?.available ?: true) }
  var featured by remember(dialogKey) { mutableStateOf(existing?.featured ?: false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "إضافة صنف للقائمة" else "تعديل الصنف") },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it.take(80) },
          label = { Text("اسم الصنف") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it.take(300) },
          label = { Text("الوصف") },
          modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "اختر التصنيف (الكاتيجوري) أو اكتب اسماً جديداً:",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          if (categoryOptions.isNotEmpty()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              categoryOptions.forEach { opt ->
                val selected = category.trim().equals(opt.trim(), ignoreCase = true)
                FilterChip(
                  selected = selected,
                  onClick = { category = opt },
                  label = { Text(opt) },
                  leadingIcon =
                    if (selected) {
                      { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    } else null,
                )
              }
            }
          }
          OutlinedTextField(
            value = category,
            onValueChange = { category = it.take(40) },
            label = { Text("التصنيف") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("menu_item_category_input"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = priceStr,
            onValueChange = { priceStr = it },
            label = { Text("السعر ($currencyLabel)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = sortOrderStr,
            onValueChange = { raw -> sortOrderStr = raw.filter { it.isDigit() }.take(5) },
            label = { Text("الترتيب") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        EditableImagePickerRow(
          label = "صورة الصنف",
          imageKey = imageUrl,
          onImageKeyChange = { imageUrl = it },
          testTagPrefix = "menu_item_image",
          preset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("متوفر للطلب", modifier = Modifier.weight(1f).padding(end = 8.dp))
          Switch(checked = available, onCheckedChange = { available = it })
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("صنف مميز", modifier = Modifier.weight(1f).padding(end = 8.dp))
          Switch(checked = featured, onCheckedChange = { featured = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            name,
            description,
            category.trim().ifBlank { categoryOptions.firstOrNull() ?: "إسبريسو" },
            priceStr.toDoubleOrNull() ?: 0.0,
            imageUrl,
            available,
            featured,
            sortOrderStr.toLongOrNull() ?: (existing?.sortOrder ?: 10L),
          )
        },
        enabled = name.isNotBlank() && category.isNotBlank(),
      ) { Text("حفظ") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerSheet(
  categories: List<MenuCategory>,
  menuItems: List<MenuItem>,
  onSaveCategories: (List<MenuCategory>, String?, String?, () -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var localCategories by remember(categories) { mutableStateOf(categories) }
  var editingCategory by remember { mutableStateOf<MenuCategory?>(null) }
  var showNewDialog by remember { mutableStateOf(false) }
  var deletingCategory by remember { mutableStateOf<MenuCategory?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(max = 580.dp)
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .testTag("category_manager_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
          Text(
            text = "تخصيص التصنيفات (الكاتيجوري)",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "رتّب، أضف، أعد التسمية (تتحدث الأصناف تلقائياً)، أو أخفِ تصنيفاً.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = { showNewDialog = true },
          enabled = localCategories.size < 25,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("add_category_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("تصنيف جديد")
        }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(localCategories.indices.toList(), key = { idx -> localCategories[idx].id.ifBlank { "cat_$idx" } }) { idx ->
          val cat = localCategories[idx]
          val itemCount = menuItems.count { it.category.trim().equals(cat.name.trim(), ignoreCase = true) }
          val modeLabel =
            if (cat.customizationMode == CustomizationMode.PASTRY.name) "طعام / معجنات"
            else "مشروبات (حجم وسكر)"

          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth().testTag("category_row_${cat.id}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(
                    onClick = {
                      if (idx > 0) {
                        val reordered =
                          localCategories.toMutableList().apply {
                            val item = removeAt(idx)
                            add(idx - 1, item)
                          }.mapIndexed { i, c -> c.copy(sortOrder = (i + 1L)) }
                        localCategories = reordered
                        onSaveCategories(reordered, null, null) {}
                      }
                    },
                    enabled = idx > 0,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("move_category_up_${cat.id}"),
                  ) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "تحريك ${cat.name} للأعلى")
                  }
                  IconButton(
                    onClick = {
                      if (idx < localCategories.lastIndex) {
                        val reordered =
                          localCategories.toMutableList().apply {
                            val item = removeAt(idx)
                            add(idx + 1, item)
                          }.mapIndexed { i, c -> c.copy(sortOrder = (i + 1L)) }
                        localCategories = reordered
                        onSaveCategories(reordered, null, null) {}
                      }
                    },
                    enabled = idx < localCategories.lastIndex,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("move_category_down_${cat.id}"),
                  ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "تحريك ${cat.name} للأسفل")
                  }
                }

                Box(
                  modifier =
                    Modifier.size(48.dp, 36.dp)
                      .clip(RoundedCornerShape(8.dp))
                ) {
                  CafeImage(
                    imageKey = cat.imageUrl,
                    contentDescription = cat.name,
                    targetSizePx = 200,
                    modifier = Modifier.fillMaxSize(),
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = cat.name,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                      Text(
                        text = "$itemCount صنف",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = if (cat.active) "$modeLabel • ظاهر للزبائن" else "$modeLabel • مخفي عن الزبائن",
                    style = MaterialTheme.typography.bodySmall,
                    color =
                      if (cat.active) MaterialTheme.colorScheme.onSurfaceVariant
                      else MaterialTheme.colorScheme.error,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
              ) {
                Text(
                  text = if (cat.active) "ظاهر" else "مخفي",
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (cat.active) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                  modifier = Modifier.padding(end = 8.dp),
                )
                Switch(
                  checked = cat.active,
                  onCheckedChange = { isActive ->
                    val updated =
                      localCategories.mapIndexed { i, c ->
                        if (i == idx) c.copy(active = isActive) else c
                      }
                    localCategories = updated
                    onSaveCategories(updated, null, null) {}
                  },
                  modifier = Modifier.testTag("toggle_category_active_${cat.id}"),
                )
                IconButton(
                  onClick = { editingCategory = cat },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_category_${cat.id}"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "تعديل تصنيف ${cat.name}")
                }
                if (localCategories.size > 1) {
                  IconButton(
                    onClick = { deletingCategory = cat },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_category_${cat.id}"),
                  ) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف تصنيف ${cat.name}")
                  }
                }
              }
            }
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }

  if (showNewDialog || editingCategory != null) {
    CategoryEditorDialog(
      existing = editingCategory,
      existingNames = localCategories.map { it.name.trim().lowercase() }.toSet(),
      onDismiss = {
        showNewDialog = false
        editingCategory = null
      },
      onSave = { newName, mode, active, imgUrl ->
        val oldTarget = editingCategory
        if (oldTarget == null) {
          val newCat =
            MenuCategory(
              id = "cat_${System.currentTimeMillis()}",
              name = newName.trim().take(40),
              active = active,
              customizationMode = mode,
              sortOrder = (localCategories.size + 1L),
              imageUrl = imgUrl,
            )
          val updated = (localCategories + newCat).mapIndexed { i, c -> c.copy(sortOrder = (i + 1L)) }
          localCategories = updated
          onSaveCategories(updated, null, null) {
            showNewDialog = false
          }
        } else {
          val cleanNew = newName.trim().take(40)
          val updated =
            localCategories.mapIndexed { i, c ->
              if (c.id == oldTarget.id && c.name == oldTarget.name) {
                c.copy(name = cleanNew, customizationMode = mode, active = active, imageUrl = imgUrl, sortOrder = (i + 1L))
              } else {
                c.copy(sortOrder = (i + 1L))
              }
            }
          localCategories = updated
          val renamedFrom = if (oldTarget.name.trim() != cleanNew) oldTarget.name.trim() else null
          val renamedTo = if (renamedFrom != null) cleanNew else null
          onSaveCategories(updated, renamedFrom, renamedTo) {
            editingCategory = null
          }
        }
      },
    )
  }

  val targetToDelete = deletingCategory
  if (targetToDelete != null) {
    val remaining = localCategories.filterNot { it.id == targetToDelete.id && it.name == targetToDelete.name }
    val fallbackCat = remaining.firstOrNull()?.name ?: "إسبريسو"
    val affectedCount =
      menuItems.count { it.category.trim().equals(targetToDelete.name.trim(), ignoreCase = true) }

    AlertDialog(
      onDismissRequest = { deletingCategory = null },
      title = { Text("حذف تصنيف «${targetToDelete.name}»") },
      text = {
        Text(
          if (affectedCount > 0) {
            "يوجد $affectedCount صنف ضمن هذا التصنيف. سيتم نقلهم تلقائياً إلى تصنيف «$fallbackCat» عند الحذف."
          } else {
            "هل تريد حذف تصنيف «${targetToDelete.name}» من القائمة؟"
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val reindexed = remaining.mapIndexed { i, c -> c.copy(sortOrder = (i + 1L)) }
            localCategories = reindexed
            val fromName = if (affectedCount > 0) targetToDelete.name else null
            val toName = if (affectedCount > 0) fallbackCat else null
            onSaveCategories(reindexed, fromName, toName) {
              deletingCategory = null
            }
          }
        ) { Text("حذف ونقل") }
      },
      dismissButton = {
        TextButton(onClick = { deletingCategory = null }) { Text("إلغاء") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
  existing: MenuCategory?,
  existingNames: Set<String>,
  onDismiss: () -> Unit,
  onSave: (name: String, mode: String, active: Boolean, imageUrl: String) -> Unit,
) {
  val dialogKey = existing?.id ?: "__new__"
  var name by remember(dialogKey) { mutableStateOf(existing?.name.orEmpty()) }
  var mode by remember(dialogKey) {
    mutableStateOf(existing?.customizationMode ?: CustomizationMode.DRINK.name)
  }
  var active by remember(dialogKey) { mutableStateOf(existing?.active ?: true) }
  var imageUrl by remember(dialogKey) { mutableStateOf(existing?.imageUrl ?: "preset:signature") }

  val trimmed = name.trim()
  val isDuplicate =
    trimmed.lowercase() in existingNames &&
      !trimmed.equals(existing?.name?.trim().orEmpty(), ignoreCase = true)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "إضافة تصنيف جديد" else "تعديل التصنيف") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it.take(40) },
          label = { Text("اسم التصنيف (الكاتيجوري)") },
          isError = isDuplicate,
          supportingText =
            if (isDuplicate) {
              { Text("يوجد تصنيف آخر بنفس الاسم") }
            } else null,
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("category_name_input"),
        )

        // Category Image Preview & Selector (supports gallery Photo Picker, presets, and URL)
        EditableImagePickerRow(
          label = "صورة التصنيف (تظهر في المستطيل)",
          imageKey = imageUrl,
          onImageKeyChange = { imageUrl = it },
          testTagPrefix = "category_image",
          preset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = imageUrl == "preset:signature",
            onClick = { imageUrl = "preset:signature" },
            label = { Text("توقيع القهوة") },
          )
          FilterChip(
            selected = imageUrl == "preset:hero",
            onClick = { imageUrl = "preset:hero" },
            label = { Text("غلاف المقهى") },
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "نوع خيارات التخصيص للزبون:",
            style = MaterialTheme.typography.labelLarge,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = mode == CustomizationMode.DRINK.name,
              onClick = { mode = CustomizationMode.DRINK.name },
              label = { Text("مشروبات (حجم وسكر)") },
            )
            FilterChip(
              selected = mode == CustomizationMode.PASTRY.name,
              onClick = { mode = CustomizationMode.PASTRY.name },
              label = { Text("معجنات / طعام") },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "إظهار التصنيف في القائمة",
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Switch(checked = active, onCheckedChange = { active = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(trimmed, mode, active, imageUrl) },
        enabled = trimmed.isNotEmpty() && !isDuplicate,
        modifier = Modifier.testTag("save_category_dialog_button"),
      ) { Text("حفظ") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("إلغاء") }
    },
  )
}
