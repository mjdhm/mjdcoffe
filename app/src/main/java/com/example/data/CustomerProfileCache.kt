package com.example.data

import android.content.Context
import android.content.SharedPreferences

data class CachedCustomerRegistration(
  val userId: String,
  val fullName: String,
  val phone: String,
  val shopName: String,
  val floor: String,
  val customFieldValues: Map<String, String> = emptyMap(),
  val avatarImageUrl: String = "",
  val referralCode: String = "",
  val referredByCode: String = "",
  val referredByUserId: String = "",
) {
  fun isComplete(): Boolean =
    fullName.isNotBlank() &&
      phone.isNotBlank() &&
      shopName.isNotBlank() &&
      floor.isNotBlank()

  fun toUserProfile(): UserProfile =
    UserProfile(
      id = userId,
      userId = userId,
      fullName = fullName.trim(),
      phone = phone.trim(),
      shopName = shopName.trim(),
      floor = floor.trim(),
      avatarImageUrl = avatarImageUrl,
      referralCode = referralCode,
      referredByCode = referredByCode,
      referredByUserId = referredByUserId,
      customFieldValues = customFieldValues,
    )

  fun mergeInto(remote: UserProfile?): UserProfile =
    remote?.copy(
      fullName = fullName.trim(),
      phone = phone.trim(),
      shopName = shopName.trim(),
      floor = floor.trim(),
      avatarImageUrl = remote.avatarImageUrl.ifBlank { avatarImageUrl },
      referralCode = remote.referralCode.ifBlank { referralCode },
      referredByCode = remote.referredByCode.ifBlank { referredByCode },
      referredByUserId = remote.referredByUserId.ifBlank { referredByUserId },
      customFieldValues = if (remote.customFieldValues.isEmpty()) customFieldValues else remote.customFieldValues,
    ) ?: toUserProfile()

  fun toJsonString(): String =
    SimpleJson.encodeObject(
      linkedMapOf(
        "userId" to userId,
        "fullName" to fullName.trim(),
        "phone" to phone.trim(),
        "shopName" to shopName.trim(),
        "floor" to floor.trim(),
        "avatarImageUrl" to avatarImageUrl,
        "referralCode" to referralCode,
        "referredByCode" to referredByCode,
        "referredByUserId" to referredByUserId,
        "customFieldValues" to customFieldValues,
      )
    )

  companion object {
    fun fromJsonString(raw: String?): CachedCustomerRegistration? {
      val json = SimpleJson.decodeObject(raw) ?: return null
      val customMap = linkedMapOf<String, String>()
      val customObj = json["customFieldValues"] as? Map<*, *>
      customObj?.forEach { (k, v) ->
        if (k is String && v != null) {
          customMap[k] = v.toString()
        }
      }
      val reg =
        CachedCustomerRegistration(
          userId = (json["userId"] as? String) ?: "",
          fullName = (json["fullName"] as? String) ?: "",
          phone = (json["phone"] as? String) ?: "",
          shopName = (json["shopName"] as? String) ?: "",
          floor = (json["floor"] as? String) ?: "",
          customFieldValues = customMap,
          avatarImageUrl = (json["avatarImageUrl"] as? String) ?: "",
          referralCode = (json["referralCode"] as? String) ?: "",
          referredByCode = (json["referredByCode"] as? String) ?: "",
          referredByUserId = (json["referredByUserId"] as? String) ?: "",
        )
      return if (reg.isComplete()) reg else null
    }
  }
}

object CustomerProfileResolver {
  fun resolve(
    remoteState: UiState<UserProfile?>,
    cachedForUid: CachedCustomerRegistration?,
  ): UiState<UserProfile?> =
    when (remoteState) {
      is UiState.Loading -> {
        if (cachedForUid != null && cachedForUid.isComplete()) {
          UiState.Success(cachedForUid.toUserProfile())
        } else {
          UiState.Loading
        }
      }
      is UiState.Error -> {
        if (cachedForUid != null && cachedForUid.isComplete()) {
          UiState.Success(cachedForUid.toUserProfile())
        } else {
          remoteState
        }
      }
      is UiState.Success -> {
        val remote = remoteState.data
        when {
          remote != null && remote.isRegistrationComplete() -> remoteState
          cachedForUid != null && cachedForUid.isComplete() ->
            UiState.Success(cachedForUid.mergeInto(remote))
          else -> remoteState
        }
      }
    }

  fun needsRemoteSync(
    remote: UserProfile?,
    cachedForUid: CachedCustomerRegistration?,
  ): Boolean {
    if (cachedForUid == null || !cachedForUid.isComplete()) return false
    return remote == null || !remote.isRegistrationComplete()
  }
}

class CustomerProfileCache(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun save(
    userId: String,
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    customFieldValues: Map<String, String> = emptyMap(),
    avatarImageUrl: String = "",
  ): CachedCustomerRegistration? {
    val cleanUid = userId.trim()
    val existing = getForUid(cleanUid)
    val existingAvatar =
      if (avatarImageUrl.isNotBlank()) avatarImageUrl
      else existing?.avatarImageUrl.orEmpty()
    val entry =
      CachedCustomerRegistration(
        userId = cleanUid,
        fullName = fullName.trim(),
        phone = phone.trim(),
        shopName = shopName.trim(),
        floor = floor.trim(),
        customFieldValues = customFieldValues,
        avatarImageUrl = existingAvatar,
        referralCode = existing?.referralCode.orEmpty(),
        referredByCode = existing?.referredByCode.orEmpty(),
        referredByUserId = existing?.referredByUserId.orEmpty(),
      )
    if (!entry.isComplete() || entry.userId.isBlank()) return null
    val json = entry.toJsonString()
    prefs.edit()
      .putString(keyForUid(entry.userId), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return entry
  }

  fun save(profile: UserProfile): CachedCustomerRegistration? {
    val uid = profile.userId.ifBlank { profile.id }
    val cleanUid = uid.trim()
    val existing = getForUid(cleanUid)
    val entry =
      CachedCustomerRegistration(
        userId = cleanUid,
        fullName = profile.fullName.trim(),
        phone = profile.phone.trim(),
        shopName = profile.shopName.trim(),
        floor = profile.floor.trim(),
        customFieldValues = profile.customFieldValues,
        avatarImageUrl = profile.avatarImageUrl.ifBlank { existing?.avatarImageUrl.orEmpty() },
        referralCode = profile.referralCode.ifBlank { existing?.referralCode.orEmpty() },
        referredByCode = profile.referredByCode.ifBlank { existing?.referredByCode.orEmpty() },
        referredByUserId = profile.referredByUserId.ifBlank { existing?.referredByUserId.orEmpty() },
      )
    if (!entry.isComplete() || entry.userId.isBlank()) return null
    val json = entry.toJsonString()
    prefs.edit()
      .putString(keyForUid(entry.userId), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return entry
  }

  fun markReferredBy(
    userId: String,
    referralCodeUsed: String,
    referrerUserId: String,
  ): CachedCustomerRegistration? {
    val existing = getForUid(userId.trim()) ?: return null
    val updated =
      existing.copy(
        referredByCode = referralCodeUsed.trim(),
        referredByUserId = referrerUserId.trim(),
      )
    val json = updated.toJsonString()
    prefs.edit()
      .putString(keyForUid(updated.userId), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return updated
  }

  fun updateAvatar(userId: String, avatarImageUrl: String): CachedCustomerRegistration? {
    val existing = getForUid(userId) ?: return null
    val updated = existing.copy(avatarImageUrl = avatarImageUrl)
    val json = updated.toJsonString()
    prefs.edit()
      .putString(keyForUid(updated.userId), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return updated
  }

  fun getForUid(userId: String): CachedCustomerRegistration? {
    if (userId.isBlank()) return null
    return CachedCustomerRegistration.fromJsonString(prefs.getString(keyForUid(userId), null))
  }

  fun getLastSaved(): CachedCustomerRegistration? =
    CachedCustomerRegistration.fromJsonString(prefs.getString(KEY_LAST_SAVED, null))

  fun isCachedAdmin(userId: String): Boolean {
    if (userId.isBlank()) return false
    return prefs.getBoolean(adminKeyForUid(userId), false)
  }

  fun setCachedAdmin(userId: String, isAdmin: Boolean) {
    if (userId.isBlank()) return
    prefs.edit().putBoolean(adminKeyForUid(userId), isAdmin).apply()
  }

  private companion object {
    const val PREFS_NAME = "roast_order_customer_cache"
    const val KEY_LAST_SAVED = "last_saved_customer_profile"
    fun keyForUid(uid: String) = "profile_$uid"
    fun adminKeyForUid(uid: String) = "is_admin_$uid"
  }
}
