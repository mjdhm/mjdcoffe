package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CafeConfig
import com.example.data.UserProfile
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerRegistrationScreen(
  cafeConfig: CafeConfig,
  userProfile: UserProfile,
  savedFallback: com.example.data.CachedCustomerRegistration? = null,
  isSaving: Boolean,
  onCompleteRegistration: (
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    customFieldValues: Map<String, String>,
    referralCode: String,
  ) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val initialName =
    remember(userProfile.userId, savedFallback) {
      val current =
        if (userProfile.fullName == "زبون المقهى" || userProfile.fullName == "Cafe Guest") ""
        else userProfile.fullName
      current.ifBlank { savedFallback?.fullName.orEmpty() }
    }
  var fullNameInput by remember(userProfile.userId) { mutableStateOf(initialName) }
  var phoneInput by remember(userProfile.userId) {
    mutableStateOf(userProfile.phone.ifBlank { savedFallback?.phone.orEmpty() })
  }
  var shopNameInput by remember(userProfile.userId) {
    mutableStateOf(userProfile.shopName.ifBlank { savedFallback?.shopName.orEmpty() })
  }
  var floorInput by remember(userProfile.userId) {
    mutableStateOf(userProfile.floor.ifBlank { savedFallback?.floor.orEmpty() })
  }
  var referralInput by remember(userProfile.userId) { mutableStateOf("") }
  val dynamicInputFields =
    remember(cafeConfig.startCustomFields) {
      cafeConfig.startCustomFields.filter { it.inputRequiredForCustomer && it.label.isNotBlank() }
    }
  val dynamicValues = remember(userProfile.userId) {
    mutableStateMapOf<String, String>().apply {
      putAll(savedFallback?.customFieldValues ?: emptyMap())
      putAll(userProfile.customFieldValues)
    }
  }
  var attemptedSubmit by remember { mutableStateOf(false) }

  val validation =
    remember(fullNameInput, phoneInput, shopNameInput, floorInput) {
      UserProfileLogic.validate(
        fullName = fullNameInput,
        phone = phoneInput,
        shopName = shopNameInput,
        floor = floorInput,
      )
    }

  val floorPresets = listOf("الأرضي", "الأول", "الثاني", "الثالث", "الرابع")

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 580.dp).testTag("customer_registration_screen"),
      contentPadding = PaddingValues(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
              color = MaterialTheme.colorScheme.primary,
              shape = RoundedCornerShape(50),
            ) {
              Text(
                text = cafeConfig.cafeName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              )
            }
            Text(
              text = "إكمال بيانات التسجيل",
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text =
                "التسجيل بالبريد الإلكتروني غير مطلوب. يرجى إدخال اسم الشخص ورقم الهاتف واسم المحل والطابق (جميع الحقول إجبارية) للبدء بالطلب.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
            )
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            OutlinedTextField(
              value = fullNameInput,
              onValueChange = { fullNameInput = it },
              label = { Text("اسم الشخص (إجباري)") },
              placeholder = { Text("مثال: محمد الأحمد") },
              leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
              singleLine = true,
              isError = (attemptedSubmit || fullNameInput.isNotEmpty()) && validation.nameError != null,
              supportingText = {
                if ((attemptedSubmit || fullNameInput.isNotEmpty()) && validation.nameError != null) {
                  Text(validation.nameError)
                } else {
                  Text("الاسم الثلاثي أو اسم الزبون")
                }
              },
              keyboardOptions =
                KeyboardOptions(
                  capitalization = KeyboardCapitalization.Words,
                  imeAction = ImeAction.Next,
                ),
              modifier = Modifier.fillMaxWidth().testTag("reg_full_name_input"),
            )

            OutlinedTextField(
              value = phoneInput,
              onValueChange = { phoneInput = it },
              label = { Text("رقم الهاتف (إجباري)") },
              placeholder = { Text("09XXXXXXXX") },
              leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
              singleLine = true,
              isError = (attemptedSubmit || phoneInput.isNotEmpty()) && validation.phoneError != null,
              supportingText = {
                if ((attemptedSubmit || phoneInput.isNotEmpty()) && validation.phoneError != null) {
                  Text(validation.phoneError)
                } else {
                  Text("للتواصل عند تجهيز وتوصيل الطلب")
                }
              },
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Phone,
                  imeAction = ImeAction.Next,
                ),
              modifier = Modifier.fillMaxWidth().testTag("reg_phone_input"),
            )

            OutlinedTextField(
              value = shopNameInput,
              onValueChange = { shopNameInput = it },
              label = { Text("اسم المحل (إجباري)") },
              placeholder = { Text("مثال: محل الأناقة / مكتب النور") },
              leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
              singleLine = true,
              isError = (attemptedSubmit || shopNameInput.isNotEmpty()) && validation.shopNameError != null,
              supportingText = {
                if ((attemptedSubmit || shopNameInput.isNotEmpty()) && validation.shopNameError != null) {
                  Text(validation.shopNameError)
                } else {
                  Text("اسم المحل أو المكتب الذي يتم التوصيل إليه")
                }
              },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              modifier = Modifier.fillMaxWidth().testTag("reg_shop_name_input"),
            )

            OutlinedTextField(
              value = floorInput,
              onValueChange = { floorInput = it },
              label = { Text("الطابق (إجباري)") },
              placeholder = { Text("مثال: الأرضي، الأول، الثاني...") },
              leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
              singleLine = true,
              isError = (attemptedSubmit || floorInput.isNotEmpty()) && validation.floorError != null,
              supportingText = {
                if ((attemptedSubmit || floorInput.isNotEmpty()) && validation.floorError != null) {
                  Text(validation.floorError)
                } else {
                  Text("اختر الطابق من الأسفل أو اكتبه يدوياً")
                }
              },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              modifier = Modifier.fillMaxWidth().testTag("reg_floor_input"),
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              floorPresets.forEach { preset ->
                FilterChip(
                  selected = floorInput.trim() == preset,
                  onClick = { floorInput = preset },
                  label = { Text(preset) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primary,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                      containerColor = MaterialTheme.colorScheme.surface,
                      labelColor = MaterialTheme.colorScheme.onSurface,
                    ),
                  modifier = Modifier.testTag("reg_floor_chip_$preset"),
                )
              }
            }

            dynamicInputFields.forEach { customField ->
              val key = customField.id.ifBlank { customField.label }
              val currentVal = dynamicValues[key].orEmpty()
              OutlinedTextField(
                value = currentVal,
                onValueChange = { dynamicValues[key] = it.take(200) },
                label = { Text(customField.label) },
                placeholder = {
                  if (customField.value.isNotBlank()) Text(customField.value)
                },
                leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("reg_custom_field_$key"),
              )
            }

            if (cafeConfig.referralEnabled) {
              OutlinedTextField(
                value = referralInput,
                onValueChange = { referralInput = it.uppercase(Locale.US).take(16) },
                label = { Text("كود دعوة صديق (اختياري)") },
                placeholder = { Text("RO-XXXXXX") },
                supportingText = { Text("تحصل على حسم فوري عند إدخال الكود، وتُفعّل مكافأة صديقك فور طلبك الأول") },
                leadingIcon = { Icon(Icons.Filled.CardGiftcard, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("reg_referral_code_input"),
              )
            }

            Spacer(Modifier.height(4.dp))

            Button(
              onClick = {
                attemptedSubmit = true
                focusManager.clearFocus()
                if (validation.isValid && !isSaving) {
                  val cleanCustom =
                    dynamicInputFields.associate { field ->
                      val k = field.id.ifBlank { field.label }
                      k to (dynamicValues[k].orEmpty().trim())
                    }.filterValues { it.isNotBlank() }
                  onCompleteRegistration(
                    validation.normalizedName,
                    validation.normalizedPhone,
                    validation.normalizedShopName,
                    validation.normalizedFloor,
                    cleanCustom,
                    referralInput.trim(),
                  )
                }
              },
              enabled = !isSaving,
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 54.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("reg_submit_button"),
            ) {
              if (isSaving) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("جاري حفظ البيانات...")
              } else {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "إتمام التسجيل والدخول للمقهى",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
          }
        }
      }
    }
  }
}
