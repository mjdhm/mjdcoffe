package com.example

import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.auth.AuthErrorMapper
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorMapperTest {

  @Test
  fun mapNoCredentialExceptionReturnsHelpfulArabicGuidance() {
    val msg = AuthErrorMapper.mapSignInError(NoCredentialException("no account"))
    assertTrue(msg.contains("Google"))
    assertTrue(msg.contains("إعدادات الجهاز"))
  }

  @Test
  fun mapProviderConfigExceptionMentionsGooglePlayServices() {
    val msg =
      AuthErrorMapper.mapSignInError(GetCredentialProviderConfigurationException("missing play"))
    assertTrue(msg.contains("Google Play"))
  }

  @Test
  fun mapUnsupportedExceptionReturnsArabicMessage() {
    val msg = AuthErrorMapper.mapSignInError(GetCredentialUnsupportedException("unsupported"))
    assertTrue(msg.contains("لا يدعم"))
  }

  @Test
  fun mapTokenParsingExceptionReturnsArabicMessage() {
    val msg = AuthErrorMapper.mapSignInError(GoogleIdTokenParsingException(RuntimeException("bad")))
    assertTrue(msg.contains("رمز التحقق"))
  }

  @Test
  fun mapGenericGetCredentialExceptionUsesMessageOrFallback() {
    val withMsg = AuthErrorMapper.mapSignInError(GetCredentialInterruptedException("interrupted"))
    assertTrue(withMsg == "interrupted")

    val emptyMsg = AuthErrorMapper.mapSignInError(GetCredentialInterruptedException(""))
    assertTrue(emptyMsg.contains("Google"))

    val fallback = AuthErrorMapper.mapSignInError(IllegalStateException())
    assertTrue(fallback.contains("Google"))
  }
}
