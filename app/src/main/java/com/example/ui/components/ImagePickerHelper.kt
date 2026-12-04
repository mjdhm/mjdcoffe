package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ImagePickerEncoder {
  enum class ImagePreset(
    val maxDimPx: Int,
    val maxEncodedBytes: Int,
    val initialQuality: Int,
  ) {
    THUMBNAIL(maxDimPx = 420, maxEncodedBytes = 22_000, initialQuality = 74),
    BANNER(maxDimPx = 640, maxEncodedBytes = 42_000, initialQuality = 76),
  }

  /**
   * Pure helper for selecting bitmap downsample power-of-2 factor so decoding large camera
   * images never allocates unnecessary heap memory.
   */
  fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDimPx: Int): Int {
    val maxSide = maxOf(rawWidth, rawHeight).coerceAtLeast(1)
    var sampleSize = 1
    while (maxSide / (sampleSize * 2) >= maxDimPx) {
      sampleSize *= 2
    }
    return sampleSize
  }

  /**
   * Pure helper determining quality levels to attempt in order while fitting within byte budget.
   */
  fun compressionQualitySteps(initialQuality: Int): List<Int> =
    listOf(initialQuality, 62, 50, 40, 32).filter { it <= initialQuality }.distinct()

  suspend fun encodeUriToDataUri(
    context: Context,
    uri: Uri,
    preset: ImagePreset = ImagePreset.THUMBNAIL,
  ): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
          return@runCatching null
        }

        val orientation =
          runCatching {
            resolver.openInputStream(uri)?.use { stream ->
              ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
              )
            }
          }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val sampleSize =
          calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, preset.maxDimPx)
        val decodeOpts =
          BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
          }
        val decodedBitmap =
          resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
          } ?: return@runCatching null

        val orientedBitmap = applyExifOrientation(decodedBitmap, orientation)
        if (orientedBitmap !== decodedBitmap) {
          decodedBitmap.recycle()
        }

        var working = scaleDownToMaxDim(orientedBitmap, preset.maxDimPx)
        if (working !== orientedBitmap) {
          orientedBitmap.recycle()
        }

        val out = ByteArrayOutputStream()
        var compressedBytes: ByteArray? = null
        var dimFactor = 1.0f

        repeat(3) { pass ->
          if (pass > 0) {
            dimFactor *= 0.78f
            val targetMax = (preset.maxDimPx * dimFactor).toInt().coerceAtLeast(180)
            val smaller = scaleDownToMaxDim(working, targetMax)
            if (smaller !== working) {
              working.recycle()
              working = smaller
            }
          }
          for (q in compressionQualitySteps(preset.initialQuality)) {
            out.reset()
            working.compress(Bitmap.CompressFormat.JPEG, q, out)
            val bytes = out.toByteArray()
            compressedBytes = bytes
            if (bytes.size <= preset.maxEncodedBytes) {
              working.recycle()
              val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
              return@runCatching "data:image/jpeg;base64,$encoded"
            }
          }
        }

        working.recycle()
        val fallbackBytes = compressedBytes ?: return@runCatching null
        val encoded = Base64.encodeToString(fallbackBytes, Base64.NO_WRAP)
        "data:image/jpeg;base64,$encoded"
      }.getOrNull()
    }

  private fun scaleDownToMaxDim(bitmap: Bitmap, maxDimPx: Int): Bitmap {
    val maxSide = maxOf(bitmap.width, bitmap.height)
    if (maxSide <= maxDimPx) return bitmap
    val scale = maxDimPx.toFloat() / maxSide.toFloat()
    return Bitmap.createScaledBitmap(
      bitmap,
      (bitmap.width * scale).toInt().coerceAtLeast(1),
      (bitmap.height * scale).toInt().coerceAtLeast(1),
      true,
    )
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.postRotate(90f)
        matrix.preScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.postRotate(270f)
        matrix.preScale(-1f, 1f)
      }
      else -> return bitmap
    }
    return runCatching {
      Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditableImagePickerRow(
  label: String,
  imageKey: String,
  onImageKeyChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "image_picker",
  preset: ImagePickerEncoder.ImagePreset = ImagePickerEncoder.ImagePreset.THUMBNAIL,
  allowClearToEmpty: Boolean = false,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val latestOnImageKeyChange by rememberUpdatedState(onImageKeyChange)
  val latestPreset by rememberUpdatedState(preset)

  var isProcessing by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          isProcessing = true
          errorText = null
          val encoded = ImagePickerEncoder.encodeUriToDataUri(context, uri, latestPreset)
          isProcessing = false
          if (!encoded.isNullOrBlank()) {
            latestOnImageKeyChange(encoded)
          } else {
            errorText = "تعذر قراءة الصورة المختارة، جرّب صورة أخرى أو رابط URL."
          }
        }
      }
    }
  val isDataUri = imageKey.trim().startsWith("data:image/")

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
          contentAlignment = Alignment.Center,
        ) {
          CafeImage(
            imageKey = imageKey,
            contentDescription = label,
            targetSizePx = 240,
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
          )
          if (isProcessing) {
            CircularProgressIndicator(
              modifier = Modifier.size(26.dp),
              strokeWidth = 2.5.dp,
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          )
          OutlinedButton(
            enabled = !isProcessing,
            onClick = {
              errorText = null
              launcher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier =
              Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("${testTagPrefix}_gallery_button"),
          ) {
            if (isProcessing) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Spacer(Modifier.width(6.dp))
              Text("جاري ضغط الصورة...")
            } else {
              Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("اختيار صورة من المعرض")
            }
          }
        }
      }

      if (errorText != null) {
        Text(
          text = errorText.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      OutlinedTextField(
        value = if (isDataUri) "" else imageKey,
        onValueChange = {
          errorText = null
          latestOnImageKeyChange(it.trim())
        },
        label = {
          Text(
            if (isDataUri) {
              val approxKb = ((imageKey.length * 3) / 4 / 1024).coerceAtLeast(1)
              "تم اختيار صورة (${approxKb} ك.ب) — أو الصق رابط URL"
            } else {
              "رابط الصورة أو preset:hero / preset:signature"
            }
          )
        },
        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_url_input"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AssistChip(
          onClick = {
            errorText = null
            latestOnImageKeyChange("preset:hero")
          },
          label = { Text("غلاف المقهى الافتراضي") },
        )
        AssistChip(
          onClick = {
            errorText = null
            latestOnImageKeyChange("preset:signature")
          },
          label = { Text("مشروب التوقيع الافتراضي") },
        )
        if (allowClearToEmpty && imageKey.isNotBlank()) {
          AssistChip(
            onClick = {
              errorText = null
              latestOnImageKeyChange("")
            },
            leadingIcon = {
              Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("إزالة الصورة") },
          )
        }
      }
    }
  }
}
