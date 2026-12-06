package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CafeFormatters
import com.example.data.WheelPrize
import com.example.ui.theme.CardWarmWhite
import com.example.ui.theme.CreamSand
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.parseHexColorOrDefault
import com.google.firebase.Timestamp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object SpinWheelMath {
  fun computeTargetRotation(
    currentRotation: Float,
    chosenIndex: Int,
    segmentCount: Int,
    extraSpins: Int = 5,
  ): Float {
    require(segmentCount > 0) { "segmentCount must be positive" }
    val safeIndex = chosenIndex.coerceIn(0, segmentCount - 1)
    val sweep = 360f / segmentCount
    val sliceCenterOffset = safeIndex * sweep + sweep / 2f
    val baseTarget = (360f - (sliceCenterOffset % 360f)) % 360f
    val currentMod = ((currentRotation % 360f) + 360f) % 360f
    val delta = ((baseTarget - currentMod) + 360f) % 360f + 360f * extraSpins.coerceAtLeast(1)
    return currentRotation + delta
  }
}

object SpinWheelSelectionLogic {
  const val MIN_SPINS_PER_FREE_DRINK = 10L
  const val MAX_SPINS_PER_FREE_DRINK = 12L

  fun cycleThreshold(
    userId: String,
    lastFreeDrinkSpinCount: Long,
  ): Long {
    val span = (MAX_SPINS_PER_FREE_DRINK - MIN_SPINS_PER_FREE_DRINK + 1L) // 3 (10, 11, 12)
    val seed = (userId.hashCode().toLong() * 31L) + (lastFreeDrinkSpinCount.coerceAtLeast(0L) * 17L)
    val offset = kotlin.math.abs(seed % span)
    return MIN_SPINS_PER_FREE_DRINK + offset
  }

  fun shouldAwardFreeDrinkOnNextSpin(
    userId: String,
    currentSpinCount: Long,
    lastFreeDrinkSpinCount: Long,
  ): Boolean {
    val safeCurrent = currentSpinCount.coerceAtLeast(0L)
    val safeLast = lastFreeDrinkSpinCount.coerceIn(0L, safeCurrent)
    val nextSpinInCycle = (safeCurrent - safeLast) + 1L
    return nextSpinInCycle >= cycleThreshold(userId, safeLast)
  }

  fun selectPrizeIndex(
    prizes: List<WheelPrize>,
    userId: String,
    currentSpinCount: Long,
    lastFreeDrinkSpinCount: Long,
    random: Random = Random,
  ): Int {
    if (prizes.isEmpty()) return 0
    val freeDrinkIndices = prizes.indices.filter { prizes[it].type == "FREE_DRINK" }
    val nonFreeIndices = prizes.indices.filter { prizes[it].type != "FREE_DRINK" }
    if (freeDrinkIndices.isEmpty() || nonFreeIndices.isEmpty()) {
      return random.nextInt(prizes.size)
    }
    return if (shouldAwardFreeDrinkOnNextSpin(userId, currentSpinCount, lastFreeDrinkSpinCount)) {
      freeDrinkIndices[random.nextInt(freeDrinkIndices.size)]
    } else {
      nonFreeIndices[random.nextInt(nonFreeIndices.size)]
    }
  }
}

@Composable
fun SpinWheelCard(
  prizes: List<WheelPrize>,
  lastSpinAt: Timestamp? = null,
  userId: String = "",
  spinCount: Long = 0L,
  lastFreeDrinkSpinCount: Long = 0L,
  isClaiming: Boolean = false,
  onPrizeWon: (WheelPrize) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val rotation = remember { Animatable(0f) }
  var isSpinning by remember { mutableStateOf(false) }
  var lastResult by remember { mutableStateOf<WheelPrize?>(null) }
  var localLockedSpinAt by remember(userId) { mutableStateOf<Timestamp?>(null) }
  var previousRemoteSpinMs by remember(userId) { mutableLongStateOf(lastSpinAt?.toDate()?.time ?: 0L) }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  LaunchedEffect(lastSpinAt) {
    val remoteMs = lastSpinAt?.toDate()?.time ?: 0L
    if (remoteMs != previousRemoteSpinMs) {
      previousRemoteSpinMs = remoteMs
      localLockedSpinAt = null
    }
  }

  val effectiveLastSpinAt =
    remember(lastSpinAt, localLockedSpinAt) {
      val remoteMs = lastSpinAt?.toDate()?.time ?: 0L
      val localMs = localLockedSpinAt?.toDate()?.time ?: 0L
      when {
        localMs > remoteMs -> localLockedSpinAt
        else -> lastSpinAt
      }
    }

  LaunchedEffect(effectiveLastSpinAt) {
    nowMs = System.currentTimeMillis()
    while (true) {
      val rem = CafeFormatters.remainingSpinCooldownMs(effectiveLastSpinAt, nowMs)
      if (rem <= 0L) break
      val stepDelay = if (rem <= 60_000L) 1_000L else minOf(30_000L, rem - 60_000L).coerceAtLeast(1_000L)
      delay(stepDelay)
      nowMs = System.currentTimeMillis()
    }
  }

  val remainingCooldownMs = CafeFormatters.remainingSpinCooldownMs(effectiveLastSpinAt, nowMs)
  val canSpinNow = remainingCooldownMs == 0L
  val spinsInCycle = (spinCount.coerceAtLeast(0L) - lastFreeDrinkSpinCount.coerceIn(0L, spinCount.coerceAtLeast(0L)))

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.fillMaxWidth().testTag("spin_wheel_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Casino,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text("دولاب الحظ اليومي", style = MaterialTheme.typography.headlineSmall)
      }
      Spacer(Modifier.height(4.dp))
      Text(
        text = "لف الدولاب مرة كل 24 ساعة — يتوقف على المشروب المجاني مرة كل 10 إلى 12 لفة (لفات دورتك الحالية: $spinsInCycle).",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(Modifier.height(14.dp))

      Surface(
        color =
          if (canSpinNow) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("spin_cooldown_banner"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Schedule,
            contentDescription = null,
            tint =
              if (canSpinNow) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              if (canSpinNow) {
                "متاح الآن! لف الدولاب واربح حسمك التالي"
              } else {
                "اللفة القادمة متاحة بعد ${CafeFormatters.formatRemainingDurationAr(remainingCooldownMs)}"
              },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color =
              if (canSpinNow) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
      }

      Spacer(Modifier.height(16.dp))

      SpinWheel(
        prizes = prizes,
        rotationDegrees = rotation.value,
        modifier = Modifier.size(270.dp).testTag("spin_wheel_canvas"),
      )

      Spacer(Modifier.height(16.dp))

      AnimatedVisibility(visible = lastResult != null) {
        lastResult?.let { result ->
          val rewardSummary =
            when (result.type) {
              "FREE_DRINK" -> "${result.label} — أُضيف إلى رصيدك!"
              "DISCOUNT" -> "${result.label} (${result.value}%) — صالح للطلب التالي خلال 24 ساعة!"
              else -> result.label
            }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("spin_wheel_result_badge"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Celebration,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = rewardSummary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          }
        }
      }

      Button(
        onClick = {
          if (isSpinning || isClaiming || prizes.isEmpty() || !canSpinNow) return@Button
          isSpinning = true
          scope.launch {
            try {
              val chosenIdx =
                SpinWheelSelectionLogic.selectPrizeIndex(
                  prizes = prizes,
                  userId = userId,
                  currentSpinCount = spinCount,
                  lastFreeDrinkSpinCount = lastFreeDrinkSpinCount,
                )
              val targetRotation =
                SpinWheelMath.computeTargetRotation(
                  currentRotation = rotation.value,
                  chosenIndex = chosenIdx,
                  segmentCount = prizes.size,
                )
              rotation.animateTo(
                targetValue = targetRotation,
                animationSpec = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
              )
              val won = prizes[chosenIdx]
              val spunAt = Timestamp.now()
              lastResult = won
              localLockedSpinAt = spunAt
              nowMs = spunAt.toDate().time
              onPrizeWon(won)
            } finally {
              isSpinning = false
            }
          }
        },
        enabled = !isSpinning && !isClaiming && prizes.isNotEmpty() && canSpinNow,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .minimumInteractiveComponentSize()
            .testTag("spin_wheel_button"),
      ) {
        Text(
          text =
            when {
              isSpinning || isClaiming -> "جاري تدوير الدولاب..."
              !canSpinNow -> "تم استخدام لفة اليوم (كل 24 ساعة)"
              else -> "لف الدولاب الآن"
            },
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
  }
}

private data class PreparedWheelSlice(
  val color: Color,
  val textLayout: androidx.compose.ui.text.TextLayoutResult,
)

@Composable
fun SpinWheel(
  prizes: List<WheelPrize>,
  rotationDegrees: Float,
  modifier: Modifier = Modifier,
) {
  if (prizes.isEmpty()) return
  val textMeasurer: TextMeasurer = rememberTextMeasurer()
  val fallbackPrimary = MaterialTheme.colorScheme.primary
  val rimColor = MaterialTheme.colorScheme.secondary
  val dividerColor = CardWarmWhite.copy(alpha = 0.85f)
  val pointerColor = MaterialTheme.colorScheme.onSurface
  val fontSizeSp = if (prizes.size > 8) 10.sp else 11.sp

  val preparedSlices =
    remember(prizes, textMeasurer, fallbackPrimary, fontSizeSp) {
      prizes.map { prize ->
        val sliceColor = parseHexColorOrDefault(prize.colorHex, fallbackPrimary)
        val labelColor = if (sliceColor.luminance() > 0.55f) EspressoDark else CreamSand
        val displayLabel =
          when {
            prize.label.isNotBlank() -> prize.label.take(14)
            prize.type == "FREE_DRINK" -> "مشروب مجاني"
            prize.type == "DISCOUNT" -> "حسم ${prize.value}%"
            else -> "حظ أوفر"
          }
        val measured =
          textMeasurer.measure(
            text = displayLabel,
            style =
              TextStyle(
                color = labelColor,
                fontSize = fontSizeSp,
                fontWeight = FontWeight.Bold,
              ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        PreparedWheelSlice(color = sliceColor, textLayout = measured)
      }
    }

  val pointerPath = remember { Path() }

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val diameter = size.minDimension
      val radius = diameter / 2f
      val center = Offset(size.width / 2f, size.height / 2f)
      val wheelTopLeft = Offset(center.x - radius, center.y - radius)
      val wheelSize = Size(diameter, diameter)
      val sweep = 360f / preparedSlices.size

      rotate(degrees = rotationDegrees, pivot = center) {
        preparedSlices.forEachIndexed { index, slice ->
          val startAngle = index * sweep - 90f

          drawArc(
            color = slice.color,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = true,
            topLeft = wheelTopLeft,
            size = wheelSize,
          )

          val lineRad = Math.toRadians(startAngle.toDouble())
          drawLine(
            color = dividerColor,
            start = center,
            end =
              Offset(
                x = center.x + (radius * cos(lineRad)).toFloat(),
                y = center.y + (radius * sin(lineRad)).toFloat(),
              ),
            strokeWidth = 3f,
          )

          val midRad = Math.toRadians((startAngle + sweep / 2f).toDouble())
          val textRadius = radius * 0.60f
          val tx = center.x + (textRadius * cos(midRad)).toFloat()
          val ty = center.y + (textRadius * sin(midRad)).toFloat()
          drawText(
            textLayoutResult = slice.textLayout,
            topLeft =
              Offset(
                tx - slice.textLayout.size.width / 2f,
                ty - slice.textLayout.size.height / 2f,
              ),
          )
        }
      }

      drawCircle(
        color = rimColor,
        radius = radius - 3f,
        center = center,
        style = Stroke(width = 6f),
      )

      pointerPath.reset()
      pointerPath.moveTo(center.x, center.y - radius + 22f)
      pointerPath.lineTo(center.x - 14f, center.y - radius - 4f)
      pointerPath.lineTo(center.x + 14f, center.y - radius - 4f)
      pointerPath.close()
      drawPath(pointerPath, color = pointerColor)

      drawCircle(color = CardWarmWhite, radius = radius * 0.12f, center = center)
      drawCircle(
        color = rimColor,
        radius = radius * 0.12f,
        center = center,
        style = Stroke(width = 4f),
      )
    }
  }
}
