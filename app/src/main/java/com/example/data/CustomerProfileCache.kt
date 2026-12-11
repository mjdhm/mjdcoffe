package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.Timestamp
import java.util.Date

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
  val lastSpinAtMs: Long = 0L,
  val spinCount: Long = 0L,
  val lastFreeDrinkSpinCount: Long = 0L,
  val freeDrinkCredits: Long = 0L,
  val activeDiscountPercent: Long = 0L,
  val discountGrantedAtMs: Long = 0L,
  val referralDiscountPercent: Long = 0L,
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
      lastSpinAt = lastSpinAtMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
      spinCount = spinCount,
      lastFreeDrinkSpinCount = lastFreeDrinkSpinCount,
      discountGrantedAt = discountGrantedAtMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
      activeDiscountPercent = activeDiscountPercent,
      referralDiscountPercent = referralDiscountPercent,
      freeDrinkCredits = freeDrinkCredits,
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
      lastSpinAt = remote.lastSpinAt ?: lastSpinAtMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
      spinCount = maxOf(remote.spinCount, spinCount),
      lastFreeDrinkSpinCount = maxOf(remote.lastFreeDrinkSpinCount, lastFreeDrinkSpinCount),
      discountGrantedAt =
        remote.discountGrantedAt ?: discountGrantedAtMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
      activeDiscountPercent =
        if (remote.activeDiscountPercent > 0L) remote.activeDiscountPercent else activeDiscountPercent,
      referralDiscountPercent =
        if (remote.referralDiscountPercent > 0L) remote.referralDiscountPercent else referralDiscountPercent,
      freeDrinkCredits = maxOf(remote.freeDrinkCredits, freeDrinkCredits),
      referralCode = remote.referralCode.ifBlank { referralCode },
      referredByCode = remote.referredByCode.ifBlank { referredByCode },
      referredByUserId = remote.referredByUserId.ifBlank { referredByUserId },
      customFieldValues = if (remote.customFieldValues.isEmpty()) customFieldValues else remote.customFieldValues,
    ) ?: toUserProfile()

  fun withoutRemoteAccountState(): CachedCustomerRegistration =
    copy(
      referralCode = "",
      referredByCode = "",
      referredByUserId = "",
      lastSpinAtMs = 0L,
      spinCount = 0L,
      lastFreeDrinkSpinCount = 0L,
      freeDrinkCredits = 0L,
      activeDiscountPercent = 0L,
      discountGrantedAtMs = 0L,
      referralDiscountPercent = 0L,
    )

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
        "lastSpinAtMs" to lastSpinAtMs,
        "spinCount" to spinCount,
        "lastFreeDrinkSpinCount" to lastFreeDrinkSpinCount,
        "freeDrinkCredits" to freeDrinkCredits,
        "activeDiscountPercent" to activeDiscountPercent,
        "discountGrantedAtMs" to discountGrantedAtMs,
        "referralDiscountPercent" to referralDiscountPercent,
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
          lastSpinAtMs = (json["lastSpinAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          spinCount = (json["spinCount"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          lastFreeDrinkSpinCount =
            (json["lastFreeDrinkSpinCount"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          freeDrinkCredits = (json["freeDrinkCredits"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          activeDiscountPercent =
            (json["activeDiscountPercent"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          discountGrantedAtMs =
            (json["discountGrantedAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
          referralDiscountPercent =
            (json["referralDiscountPercent"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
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
          remote != null && remote.isRegistrationComplete() -> {
            if (remote.lastSpinAt == null && cachedForUid != null && cachedForUid.lastSpinAtMs > 0L) {
              UiState.Success(
                remote.copy(
                  lastSpinAt = Timestamp(Date(cachedForUid.lastSpinAtMs)),
                  spinCount = maxOf(remote.spinCount, cachedForUid.spinCount),
                  lastFreeDrinkSpinCount =
                    maxOf(remote.lastFreeDrinkSpinCount, cachedForUid.lastFreeDrinkSpinCount),
                )
              )
            } else {
              remoteState
            }
          }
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
        lastSpinAtMs = existing?.lastSpinAtMs ?: getSpinTimestamp(cleanUid),
        spinCount = existing?.spinCount ?: 0L,
        lastFreeDrinkSpinCount = existing?.lastFreeDrinkSpinCount ?: 0L,
        freeDrinkCredits = existing?.freeDrinkCredits ?: 0L,
        activeDiscountPercent = existing?.activeDiscountPercent ?: 0L,
        discountGrantedAtMs = existing?.discountGrantedAtMs ?: 0L,
        referralDiscountPercent = existing?.referralDiscountPercent ?: 0L,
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
    val remoteSpinMs = profile.lastSpinAt?.toDate()?.time ?: 0L
    if (remoteSpinMs > 0L) {
      saveSpinTimestamp(cleanUid, remoteSpinMs)
    } else if (profile.spinCount == 0L) {
      saveSpinTimestamp(cleanUid, 0L)
    }
    val resolvedSpinMs =
      when {
        remoteSpinMs > 0L -> remoteSpinMs
        profile.spinCount == 0L -> 0L
        else -> existing?.lastSpinAtMs ?: 0L
      }
    val resolvedDiscountGrantedMs =
      when {
        profile.discountGrantedAt != null -> profile.discountGrantedAt.toDate().time
        profile.activeDiscountPercent == 0L -> 0L
        else -> existing?.discountGrantedAtMs ?: 0L
      }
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
        lastSpinAtMs = resolvedSpinMs,
        spinCount = profile.spinCount,
        lastFreeDrinkSpinCount = profile.lastFreeDrinkSpinCount,
        freeDrinkCredits = profile.freeDrinkCredits,
        activeDiscountPercent = profile.activeDiscountPercent,
        discountGrantedAtMs = resolvedDiscountGrantedMs,
        referralDiscountPercent = profile.referralDiscountPercent,
      )
    if (!entry.isComplete() || entry.userId.isBlank()) return null
    val json = entry.toJsonString()
    prefs.edit()
      .putString(keyForUid(entry.userId), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return entry
  }

  fun saveSpinTimestamp(userId: String, spinAtMs: Long) {
    val cleanUid = userId.trim()
    if (cleanUid.isBlank()) return
    val edit = prefs.edit()
    if (spinAtMs > 0L) {
      edit.putLong(spinKeyForUid(cleanUid), spinAtMs)
    } else {
      edit.remove(spinKeyForUid(cleanUid))
    }
    val existing = getForUid(cleanUid)
    if (existing != null) {
      val updated = existing.copy(lastSpinAtMs = spinAtMs.coerceAtLeast(0L))
      val json = updated.toJsonString()
      edit.putString(keyForUid(cleanUid), json)
      edit.putString(KEY_LAST_SAVED, json)
    }
    edit.apply()
  }

  fun getSpinTimestamp(userId: String): Long {
    val cleanUid = userId.trim()
    if (cleanUid.isBlank()) return 0L
    val dedicated = prefs.getLong(spinKeyForUid(cleanUid), 0L)
    if (dedicated > 0L) return dedicated
    return getForUid(cleanUid)?.lastSpinAtMs ?: 0L
  }

  fun markReferredBy(
    userId: String,
    referralCodeUsed: String,
    referrerUserId: String,
    grantedReferralDiscountPercent: Long = 0L,
  ): CachedCustomerRegistration? {
    val existing = getForUid(userId.trim()) ?: return null
    val updated =
      existing.copy(
        referredByCode = referralCodeUsed.trim(),
        referredByUserId = referrerUserId.trim(),
        referralDiscountPercent =
          maxOf(existing.referralDiscountPercent, grantedReferralDiscountPercent.coerceIn(0L, 100L)),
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

  fun resetRemoteAccountState(userId: String): CachedCustomerRegistration? {
    val cleanUid = userId.trim()
    if (cleanUid.isBlank()) return null
    val existing = getForUid(cleanUid)
    val edit = prefs.edit().remove(spinKeyForUid(cleanUid))
    if (existing == null) {
      edit.apply()
      return null
    }
    val reset = existing.withoutRemoteAccountState()
    val json = reset.toJsonString()
    edit
      .putString(keyForUid(cleanUid), json)
      .putString(KEY_LAST_SAVED, json)
      .apply()
    return reset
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
    fun spinKeyForUid(uid: String) = "last_spin_ms_$uid"
  }
}
