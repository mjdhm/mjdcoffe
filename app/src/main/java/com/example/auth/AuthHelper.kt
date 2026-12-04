package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object PhoneAuthFormatter {
  private val E164_REGEX = Regex("^\\+[1-9]\\d{7,14}$")

  fun normalizeToE164(rawPhone: String): String? {
    val cleaned =
      rawPhone
        .trim()
        .replace(Regex("[\\s\\-()]"), "")
        .let { if (it.startsWith("00")) "+${it.drop(2)}" else it }
    if (cleaned.isEmpty()) return null

    val normalized =
      when {
        cleaned.startsWith("+") -> cleaned
        cleaned.startsWith("09") && cleaned.length == 10 && cleaned.all { it.isDigit() } ->
          "+963${cleaned.drop(1)}"
        cleaned.startsWith("9") && cleaned.length == 9 && cleaned.all { it.isDigit() } ->
          "+963$cleaned"
        cleaned.startsWith("963") && cleaned.length >= 11 && cleaned.all { it.isDigit() } ->
          "+$cleaned"
        else -> return null
      }

    return if (E164_REGEX.matches(normalized)) normalized else null
  }
}

object AuthErrorMapper {
  fun mapSignInError(throwable: Throwable): String =
    when (throwable) {
      is NoCredentialException ->
        "لم يتم العثور على حساب Google مسجّل على هذا الجهاز. أضف حساب Google من إعدادات الجهاز ثم أعد المحاولة."
      is GetCredentialProviderConfigurationException ->
        "مزوّد تسجيل الدخول عبر Google غير مهيّأ على هذا الجهاز. يرجى تحديث خدمات Google Play."
      is GetCredentialUnsupportedException ->
        "هذا الجهاز لا يدعم نافذة تسجيل الدخول السريع عبر Google."
      is GoogleIdTokenParsingException ->
        "تعذر قراءة رمز التحقق من حساب Google. يرجى المحاولة مجدداً."
      is FirebaseAuthInvalidCredentialsException ->
        "بيانات اعتماد Google غير صالحة أو انتهت صلاحيتها. حاول مرة أخرى."
      is FirebaseNetworkException ->
        "تعذر الاتصال بالشبكة أثناء تسجيل الدخول. تحقق من الإنترنت وأعد المحاولة."
      is GetCredentialException ->
        throwable.errorMessage?.toString()?.takeIf { it.isNotBlank() }
          ?: "تعذر إكمال التحقق عبر حساب Google."
      else ->
        throwable.localizedMessage?.takeIf { it.isNotBlank() }
          ?: "تعذر إتمام تسجيل الدخول عبر Google."
    }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun GoogleSignInButton(
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }

  Button(
    onClick = {
      isLoading = true
      onGoogleSignInClicked(
        context = context,
        credentialManager = CredentialManager.create(context),
        onAuthSuccess = {
          isLoading = false
          onAuthSuccess()
        },
        onAuthError = { msg ->
          isLoading = false
          onAuthError(msg)
        },
        scope = scope,
        onAuthCancelled = { isLoading = false },
      )
    },
    enabled = !isLoading,
    shape = RoundedCornerShape(16.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
        disabledContentColor = MaterialTheme.colorScheme.onPrimary,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .height(56.dp)
        .minimumInteractiveComponentSize()
        .testTag("google_sign_in_button"),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = MaterialTheme.colorScheme.onPrimary,
        strokeWidth = 2.dp,
      )
      Spacer(Modifier.width(10.dp))
      Text(
        text = stringResource(R.string.auth_signing_in),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      )
    } else {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(28.dp),
      ) {
        Box(modifier = Modifier.fillMaxSize().padding(5.dp), contentAlignment = Alignment.Center) {
          GoogleGMark(modifier = Modifier.fillMaxSize())
        }
      }
      Spacer(Modifier.width(12.dp))
      Text(
        text = stringResource(R.string.sign_in_with_google),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val strokeWidth = size.minDimension * 0.22f
    val arcInset = strokeWidth / 2f
    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
    val topLeft = Offset(arcInset, arcInset)

    drawArc(
      color = Color(0xFF4285F4),
      startAngle = -35f,
      sweepAngle = 125f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFF34A853),
      startAngle = 88f,
      sweepAngle = 92f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFFFBBC05),
      startAngle = 178f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFFEA4335),
      startAngle = 230f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
    )
    val centerY = size.height / 2f
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(size.width * 0.52f, centerY),
      end = Offset(size.width - arcInset * 0.35f, centerY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Butt,
    )
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {},
) {
  val clientId =
    try {
      context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
      onAuthError("تعذر تهيئة التحقق من الحساب في هذا المشروع")
      return
    }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val activity = context.findActivity()
      if (activity == null) {
        onAuthError("تعذر فتح نافذة التحقق من خارج الشاشة الحالية.")
        return@launch
      }
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("نوع بيانات التحقق غير متوقع.")
      }
    } catch (e: CancellationException) {
      Log.w("Auth", "Google Sign-In cancelled or scope left: ${e.message}")
      onAuthCancelled()
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(AuthErrorMapper.mapSignInError(e))
    }
  }
}

fun signOutUser(
  context: Context,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {},
) {
  val credentialManager = CredentialManager.create(context)
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}
