package com.example.ui.components

import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Schedule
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

internal object DataUriByteCache {
  private val cache = LruCache<String, ByteArray>(72)

  fun keyFor(dataUri: String): String {
    val len = dataUri.length
    val headHash = dataUri.take(96).hashCode()
    val tailHash = dataUri.takeLast(64).hashCode()
    return "d_${len}_${dataUri.hashCode()}_${headHash}_${tailHash}"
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
    val decodeState by
      produceState<DataUriDecodeState>(
        initialValue =
          if (cachedNow != null) DataUriDecodeState.Ready(cachedNow, DataUriByteCache.keyFor(cleanKey))
          else DataUriDecodeState.Loading,
        key1 = cleanKey,
      ) {
        val hit = DataUriByteCache.get(cleanKey)
        if (hit != null) {
          value = DataUriDecodeState.Ready(hit, DataUriByteCache.keyFor(cleanKey))
        } else {
          value = DataUriDecodeState.Loading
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
  val bg = if (isOpen) ForestOpen.copy(alpha = 0.14f) else CrimsonClosed.copy(alpha = 0.14f)
  val dot = if (isOpen) ForestOpen else CrimsonClosed
  val label =
    if (isOpen) stringResource(R.string.cafe_status_open) else stringResource(R.string.cafe_status_closed)

  Surface(
    color = bg,
    shape = RoundedCornerShape(50),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = dot,
      )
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
