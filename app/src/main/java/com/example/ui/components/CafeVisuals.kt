package com.example.ui.components

import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AccountStatus
import com.example.data.OrderStatus
import com.example.ui.theme.AmberPending
import com.example.ui.theme.CrimsonClosed
import com.example.ui.theme.ForestOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

object DataUriByteCache {
  private const val MAX_CACHE_KB = 8 * 1024
  private val cache =
    object : LruCache<String, ByteArray>(MAX_CACHE_KB) {
      override fun sizeOf(key: String, value: ByteArray): Int =
        (value.size / 1024).coerceAtLeast(1)
    }

  fun keyFor(dataUri: String): String {
    val len = dataUri.length
    val headHash = dataUri.take(96).hashCode()
    val midStart = (len / 2 - 24).coerceAtLeast(0)
    val midEnd = (midStart + 48).coerceAtMost(len)
    val midHash = if (midEnd > midStart) dataUri.substring(midStart, midEnd).hashCode() else 0
    val tailHash = dataUri.takeLast(64).hashCode()
    return "d_${len}_${headHash}_${midHash}_${tailHash}"
  }

  fun get(dataUri: String): ByteArray? = synchronized(cache) { cache.get(keyFor(dataUri)) }

  fun decodeAndPut(dataUri: String): ByteArray? {
    val cacheKey = keyFor(dataUri)
    synchronized(cache) { cache.get(cacheKey) }?.let { return it }
    val commaIndex = dataUri.indexOf(',')
    if (commaIndex <= 0 || commaIndex >= dataUri.lastIndex) return null
    val decoded =
      runCatching {
        Base64.decode(dataUri.substring(commaIndex + 1), Base64.DEFAULT)
      }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
    synchronized(cache) {
      cache.put(cacheKey, decoded)
    }
    return decoded
  }

  suspend fun prewarmDataUris(keys: Collection<String>) {
    val targets =
      keys.asSequence()
        .map { it.trim() }
        .filter { it.startsWith("data:image/") }
        .distinct()
        .take(16)
        .toList()
    for (key in targets) {
      decodeAndPut(key)
      yield()
    }
  }
}

internal sealed interface DataUriDecodeState {
  data object Loading : DataUriDecodeState
  data class Ready(val bytes: ByteArray, val cacheKey: String) : DataUriDecodeState
  data object Failed : DataUriDecodeState
}

@Composable
fun CafeImage(
  imageKey: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  targetSizePx: Int = 420,
) {
  val cleanKey = imageKey.trim()
  val isDataUri = cleanKey.startsWith("data:image/")
  val isHttp =
    cleanKey.startsWith("http://", ignoreCase = true) ||
      cleanKey.startsWith("https://", ignoreCase = true)
  val fallbackRes =
    if (cleanKey == "preset:hero") R.drawable.img_hero_cafe_1795786903944
    else R.drawable.img_signature_drink_1795786904085
  val context = LocalContext.current
  val boundedSize = targetSizePx.coerceIn(128, 1024)

  if (!isDataUri && !isHttp) {
    val presetRequest =
      remember(fallbackRes, boundedSize, context) {
        ImageRequest.Builder(context)
          .data(fallbackRes)
          .memoryCacheKey("preset_${fallbackRes}_$boundedSize")
          .size(boundedSize)
          .crossfade(false)
          .build()
      }
    AsyncImage(
      model = presetRequest,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
    return
  }

  if (isDataUri) {
    val cachedNow = remember(cleanKey) { DataUriByteCache.get(cleanKey) }
    if (cachedNow != null) {
      val cachedKey = remember(cleanKey) { DataUriByteCache.keyFor(cleanKey) }
      val dataRequest =
        remember(cachedKey, boundedSize, context) {
          ImageRequest.Builder(context)
            .data(cachedNow)
            .memoryCacheKey("${cachedKey}_$boundedSize")
            .size(boundedSize)
            .crossfade(false)
            .build()
        }
      AsyncImage(
        model = dataRequest,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
      return
    }

    val decodeState by
      produceState<DataUriDecodeState>(
        initialValue = DataUriDecodeState.Loading,
        key1 = cleanKey,
      ) {
        val hit = DataUriByteCache.get(cleanKey)
        if (hit != null) {
          value = DataUriDecodeState.Ready(hit, DataUriByteCache.keyFor(cleanKey))
        } else {
          val decoded = withContext(Dispatchers.Default) { DataUriByteCache.decodeAndPut(cleanKey) }
          value =
            if (decoded != null) {
              DataUriDecodeState.Ready(decoded, DataUriByteCache.keyFor(cleanKey))
            } else {
              DataUriDecodeState.Failed
            }
        }
      }

    when (val st = decodeState) {
      is DataUriDecodeState.Loading -> {
        // Never bind the dataUri cacheKey to a fallback drawable — render neutral placeholder until ready.
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
      }
      is DataUriDecodeState.Failed -> {
        val fallbackRequest =
          remember(fallbackRes, boundedSize, context) {
            ImageRequest.Builder(context)
              .data(fallbackRes)
              .memoryCacheKey("preset_${fallbackRes}_$boundedSize")
              .size(boundedSize)
              .crossfade(false)
              .build()
          }
        AsyncImage(
          model = fallbackRequest,
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = modifier,
        )
      }
      is DataUriDecodeState.Ready -> {
        val dataRequest =
          remember(st.cacheKey, boundedSize, context) {
            ImageRequest.Builder(context)
              .data(st.bytes)
              .memoryCacheKey("${st.cacheKey}_$boundedSize")
              .size(boundedSize)
              .crossfade(false)
              .build()
          }
        AsyncImage(
          model = dataRequest,
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = modifier,
        )
      }
    }
    return
  }

  val urlRequest =
    remember(cleanKey, boundedSize, fallbackRes, context) {
      ImageRequest.Builder(context)
        .data(cleanKey)
        .memoryCacheKey("url_${cleanKey.hashCode()}_${cleanKey.length}_$boundedSize")
        .size(boundedSize)
        .placeholder(fallbackRes)
        .error(fallbackRes)
        .crossfade(false)
        .build()
    }

  AsyncImage(
    model = urlRequest,
    contentDescription = contentDescription,
    contentScale = ContentScale.Crop,
    modifier = modifier,
  )
}

@Composable
fun CafeStatusPill(isOpen: Boolean, modifier: Modifier = Modifier) {
  val bg = if (isOpen) ForestOpen else CrimsonClosed
  val label =
    if (isOpen) stringResource(R.string.cafe_status_open) else stringResource(R.string.cafe_status_closed)

  Surface(
    color = bg,
    shape = RoundedCornerShape(50),
    border = BorderStroke(if (isOpen) 1.dp else 1.5.dp, Color.White.copy(alpha = if (isOpen) 0.35f else 0.65f)),
    shadowElevation = 4.dp,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
      Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color.White))
      Spacer(Modifier.width(7.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
      )
    }
  }
}

@Composable
fun CafeWorkingHoursPill(
  workingHoursText: String,
  modifier: Modifier = Modifier,
) {
  if (workingHoursText.isBlank()) return
  Surface(
    color = Color.Black.copy(alpha = 0.45f),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Schedule,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "أوقات الدوام: $workingHoursText",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
    }
  }
}

@Composable
fun CafeClosedStatusBanner(
  closedMessage: String,
  workingHoursText: String,
  showWorkingHours: Boolean,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.error,
          shape = CircleShape,
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onError,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.cafe_status_closed),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
          Text(
            text = closedMessage.ifBlank {
              "المقهى مغلق حالياً ولا يستقبل طلبات عن بُعد في الوقت الحالي."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.92f),
          )
        }
      }

      if (showWorkingHours && workingHoursText.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = "أوقات الدوام: $workingHoursText",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier) {
  val (tint, icon) =
    when (status) {
      OrderStatus.PENDING -> AmberPending to Icons.Filled.Schedule
      OrderStatus.CONFIRMED -> MaterialTheme.colorScheme.primary to Icons.Filled.CheckCircle
      OrderStatus.PREPARING -> MaterialTheme.colorScheme.secondary to Icons.Filled.LocalCafe
      OrderStatus.READY -> ForestOpen to Icons.Filled.CheckCircle
      OrderStatus.COMPLETED -> ForestOpen to Icons.Filled.CheckCircle
      OrderStatus.CANCELLED -> CrimsonClosed to Icons.Filled.Schedule
    }

  Surface(
    color = tint.copy(alpha = 0.14f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(14.dp),
      )
      Spacer(Modifier.width(5.dp))
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelLarge,
        color = tint,
      )
    }
  }
}

@Composable
fun AccountStatusBadge(status: AccountStatus, modifier: Modifier = Modifier) {
  val tint =
    when (status) {
      AccountStatus.CLEAR, AccountStatus.SETTLED -> ForestOpen
      AccountStatus.HAS_DUES -> CrimsonClosed
    }
  Surface(
    color = tint.copy(alpha = 0.14f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Text(
      text = status.label,
      style = MaterialTheme.typography.labelLarge,
      color = tint,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}
