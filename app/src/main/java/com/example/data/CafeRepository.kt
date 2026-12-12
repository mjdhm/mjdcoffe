package com.example.data

import android.content.Context
import com.example.R
import com.example.ui.theme.isValidHexColor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class SpinCooldownActiveException(
  val lastSpinAt: com.google.firebase.Timestamp?,
  message: String,
) : IllegalStateException(message)

data class ReferralRedeemOutcome(
  val message: String,
  val normalizedCode: String,
  val referrerUserId: String,
  val grantedDiscountPercent: Long,
)

class CafeRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  fun currentAuthenticatedUid(): String? = auth.currentUser?.uid

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("يرجى التحقق من الحساب قبل الوصول إلى البيانات.")

  private suspend fun getServerFirst(docRef: DocumentReference): DocumentSnapshot =
    try {
      docRef.get(Source.SERVER).await()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      docRef.get().await()
    }

  suspend fun isUserDocumentPresentOnServer(userId: String): Boolean? {
    if (userId.isBlank()) return null
    return try {
      db.collection("Users").document(userId).get(Source.SERVER).await().exists()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  private fun <T> Flow<T>.handleSnapshotErrors(uid: String, operation: OperationType, path: String): Flow<T> =
    catch { error ->
      val firestoreError = error.unwrapFirestoreException()
      if (firestoreError == null && error is CancellationException) throw error
      val exceptionToLog = firestoreError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, operation, path)
      }
      throw error
    }

  // --- REAL-TIME STREAMS ---

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user observation." }
    val path = "Users/$userId"
    emitAll(
      db.collection("Users").document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.GET, path)
    )
  }

  fun observeAllCustomers(): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    val path = "Users"
    emitAll(
      db.collection("Users")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(500)
        .snapshots()
        .map { snap ->
          snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.outstandingDues }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeCustomerOrders(userId: String): Flow<List<CafeOrder>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user orders query." }
    val path = "Orders"
    emitAll(
      db.collection("Orders")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeActiveOrder(userId: String): Flow<CafeOrder?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user active order observation." }
    val path = "Orders"
    emitAll(
      db.collection("Orders")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          val orders =
            snap.toObjects(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ActiveOrderSelector.selectMostRecentActive(orders)
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeOrderById(orderId: String): Flow<CafeOrder?> = flow {
    val uid = requireUserId()
    require(orderId.isNotBlank()) { "Order ID must not be blank." }
    val path = "Orders/$orderId"
    emitAll(
      db.collection("Orders").document(orderId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.GET, path)
    )
  }

  fun observeAllOrders(): Flow<List<CafeOrder>> = flow {
    val uid = requireUserId()
    val path = "Orders"
    emitAll(
      db.collection("Orders")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(500)
        .snapshots()
        .map { snap ->
          snap.toObjects(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeMenuItems(): Flow<List<MenuItem>> = flow {
    val uid = requireUserId()
    val path = "MenuItems"
    emitAll(
      db.collection("MenuItems")
        .snapshots()
        .map { snap ->
          snap.toObjects(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.sortOrder }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeLoyaltyCoupon(userId: String): Flow<LoyaltyCoupon?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user coupon observation." }
    val path = "LoyaltyCoupons/$userId"
    emitAll(
      db.collection("LoyaltyCoupons").document(userId)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(LoyaltyCoupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.GET, path)
    )
  }

  fun observeAllLoyaltyCoupons(): Flow<List<LoyaltyCoupon>> = flow {
    val uid = requireUserId()
    val path = "LoyaltyCoupons"
    emitAll(
      db.collection("LoyaltyCoupons")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(500)
        .snapshots()
        .map { snap ->
          snap.toObjects(LoyaltyCoupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observePublicCafeConfig(): Flow<CafeConfig> =
    db.collection("CafeConfig").document("main")
      .snapshots()
      .map { snap ->
        val raw =
          if (snap.exists()) {
            snap.toObject(CafeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: CafeConfig()
          } else {
            CafeConfig()
          }
        raw.copy(currencyLabel = CafeFormatters.resolveCurrencyLabel(raw.currencyLabel))
      }
      .flowOn(Dispatchers.Default)
      .distinctUntilChanged()
      .catch { error ->
        if (error is CancellationException) throw error
      }

  fun observeCafeConfig(): Flow<CafeConfig> = flow {
    val uid = requireUserId()
    val path = "CafeConfig/main"
    emitAll(
      db.collection("CafeConfig").document("main")
        .snapshots()
        .map { snap ->
          val raw =
            if (snap.exists()) {
              snap.toObject(CafeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: CafeConfig()
            } else {
              CafeConfig()
            }
          raw.copy(currencyLabel = CafeFormatters.resolveCurrencyLabel(raw.currencyLabel))
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.GET, path)
    )
  }

  fun observeCustomerNotifications(userId: String): Flow<List<CafeNotification>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user notifications query." }
    val personalFlow =
      db.collection("Notifications")
        .whereEqualTo("recipientId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .flowOn(Dispatchers.Default)
    val broadcastFlow =
      db.collection("Notifications")
        .whereEqualTo("recipientId", "ALL")
        .snapshots()
        .map { snap ->
          snap.toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .flowOn(Dispatchers.Default)
    emitAll(
      combine(personalFlow, broadcastFlow) { personal, broadcast ->
        (personal + broadcast)
          .distinctBy { it.id }
          .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
      }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, "Notifications")
    )
  }

  fun observeAdminNotifications(): Flow<List<CafeNotification>> = flow {
    val uid = requireUserId()
    val path = "Notifications"
    emitAll(
      db.collection("Notifications")
        .whereEqualTo("recipientId", "ADMIN")
        .snapshots()
        .map { snap ->
          snap.toObjects(CafeNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeCustomerMessages(userId: String): Flow<List<CustomerMessage>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user messages query." }
    val path = "CustomerMessages"
    emitAll(
      db.collection("CustomerMessages")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(CustomerMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeAllCustomerMessages(): Flow<List<CustomerMessage>> = flow {
    val uid = requireUserId()
    val path = "CustomerMessages"
    emitAll(
      db.collection("CustomerMessages")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(300)
        .snapshots()
        .map { snap ->
          snap.toObjects(CustomerMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeIsEmailAdmin(rawEmail: String): Flow<Boolean> {
    val cleanEmail = AdminEmailLogic.normalizeEmail(rawEmail)
    if (!AdminEmailLogic.isValidEmail(cleanEmail)) {
      return kotlinx.coroutines.flow.flowOf(false)
    }
    if (AdminEmailLogic.isProtectedPrimary(cleanEmail)) {
      return kotlinx.coroutines.flow.flowOf(true)
    }
    return db.collection("AdminEmails")
      .document(cleanEmail)
      .snapshots()
      .map { snap -> snap.exists() }
      .flowOn(Dispatchers.Default)
      .distinctUntilChanged()
      .catch { error ->
        if (error is CancellationException) throw error
        emit(false)
      }
  }

  fun observeAdminEmails(): Flow<List<AdminEmail>> = flow {
    val uid = requireUserId()
    val path = "AdminEmails"
    emitAll(
      db.collection("AdminEmails")
        .snapshots()
        .map { snap ->
          snap.toObjects(AdminEmail::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.email }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .handleSnapshotErrors(uid, OperationType.LIST, path)
    )
  }

  // --- CUSTOMER MUTATIONS ---

  suspend fun ensureUserAndCouponInitialized(
    fullName: String,
    phone: String,
    email: String,
    shopName: String = "",
    floor: String = "",
    customFieldValues: Map<String, String> = emptyMap(),
    avatarImageUrl: String = "",
  ): Result<Unit> {
    var path = "Users"
    return try {
      val uid = requireUserId()
      val cleanName = fullName.trim().take(80).ifBlank { "زبون المقهى" }
      val cleanPhone = phone.trim().take(24)
      val cleanShopName = shopName.trim().take(80)
      val cleanFloor = floor.trim().take(40)
      val cleanEmail = email.trim().take(120)
      val cleanAvatar = avatarImageUrl.trim().take(350_000)
      val cleanCustom =
        customFieldValues.entries.take(20).associate { (k, v) -> k.take(60) to v.trim().take(200) }

      val generatedReferralCode = ReferralLogic.generateCodeForUid(uid)
      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val userSnap = getServerFirst(userRef)
      var resolvedReferralCode = generatedReferralCode
      if (!userSnap.exists()) {
        val userPayload =
          mutableMapOf<String, Any>(
            "userId" to uid,
            "fullName" to cleanName,
            "phone" to cleanPhone,
            "shopName" to cleanShopName,
            "floor" to cleanFloor,
            "email" to cleanEmail,
            "balance" to 0.0,
            "outstandingDues" to 0.0,
            "accountStatus" to AccountStatus.CLEAR.name,
            "totalOrders" to 0L,
            "completedOrders" to 0L,
            "recentOrderIds" to emptyList<String>(),
            "activeDiscountPercent" to 0L,
            "referralDiscountPercent" to 0L,
            "freeDrinkCredits" to 0L,
            "spinCount" to 0L,
            "lastFreeDrinkSpinCount" to 0L,
            "referralCode" to generatedReferralCode,
            "referredByCode" to "",
            "referredByUserId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanAvatar.isNotBlank()) {
          userPayload["avatarImageUrl"] = cleanAvatar
        }
        if (cleanCustom.isNotEmpty()) {
          userPayload["customFieldValues"] = cleanCustom
        }
        userRef.set(userPayload).await()
      } else {
        val existingCode = userSnap.getString("referralCode").orEmpty().trim()
        if (existingCode.isBlank() && generatedReferralCode.isNotBlank()) {
          val repairUpdates =
            mutableMapOf<String, Any>(
              "referralCode" to generatedReferralCode,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          if (userSnap.getString("fullName").isNullOrBlank()) {
            repairUpdates["fullName"] = cleanName
          }
          userRef.update(repairUpdates).await()
        } else if (existingCode.isNotBlank()) {
          resolvedReferralCode = existingCode
        }
      }

      if (resolvedReferralCode.isNotBlank()) {
        val codeRef = db.collection("ReferralCodes").document(resolvedReferralCode)
        path = codeRef.path
        val codeSnap = runCatching { getServerFirst(codeRef) }.getOrNull()
        if (codeSnap == null || !codeSnap.exists()) {
          runCatching {
            codeRef.set(
              mapOf(
                "code" to resolvedReferralCode,
                "ownerUserId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
      }

      val couponRef = db.collection("LoyaltyCoupons").document(uid)
      path = couponRef.path
      val couponSnap = getServerFirst(couponRef)
      if (!couponSnap.exists()) {
        val couponPayload =
          mapOf(
            "userId" to uid,
            "stampsCount" to 0L,
            "targetStamps" to 10L,
            "freeDrinksAvailable" to 0L,
            "totalRedeemed" to 0L,
            "couponVisible" to true,
            "lastStampedOrderId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        couponRef.set(couponPayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateCustomerProfile(
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    email: String = "",
    customFieldValues: Map<String, String> = emptyMap(),
  ): Result<Unit> {
    var path = "Users"
    return try {
      val uid = requireUserId()
      val cleanName = fullName.trim()
      val cleanPhone = phone.trim()
      val cleanShopName = shopName.trim()
      val cleanFloor = floor.trim()
      val cleanCustom =
        customFieldValues.entries.take(20).associate { (k, v) -> k.take(60) to v.trim().take(200) }
      require(cleanName.length in 1..80) { "اسم الشخص مطلوب (من 1 إلى 80 حرفاً)." }
      require(cleanPhone.length in 1..24) { "رقم الهاتف مطلوب (بحد أقصى 24 حرفاً)." }
      require(cleanShopName.length in 1..80) { "اسم المحل إجباري (من 1 إلى 80 حرفاً)." }
      require(cleanFloor.length in 1..40) { "الطابق إجباري (من 1 إلى 40 حرفاً)." }

      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val existingSnap = getServerFirst(userRef)
      if (!existingSnap.exists()) {
        return ensureUserAndCouponInitialized(
          fullName = cleanName,
          phone = cleanPhone,
          email = email.ifBlank { auth.currentUser?.email.orEmpty() },
          shopName = cleanShopName,
          floor = cleanFloor,
          customFieldValues = cleanCustom,
        )
      }
      val updates =
        mutableMapOf<String, Any>(
          "fullName" to cleanName,
          "phone" to cleanPhone,
          "shopName" to cleanShopName,
          "floor" to cleanFloor,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      val cleanEmail = email.trim().take(120)
      if (cleanEmail.isNotBlank() && existingSnap.getString("email").isNullOrBlank()) {
        updates["email"] = cleanEmail
      }
      if (cleanCustom.isNotEmpty() || existingSnap.contains("customFieldValues")) {
        updates["customFieldValues"] = cleanCustom
      }
      userRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateFcmToken(token: String): Result<Unit> {
    var path = "Users"
    return try {
      val uid = requireUserId()
      val cleanToken = token.trim()
      if (cleanToken.isBlank()) return Result.success(Unit)
      require(cleanToken.length <= 512) { "FCM token exceeds max length." }

      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val userSnap = runCatching { getServerFirst(userRef) }.getOrNull()
      if (userSnap != null && !userSnap.exists()) {
        return Result.success(Unit)
      }
      userRef.update(
        mapOf(
          "fcmToken" to cleanToken,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateCustomerAvatar(avatarImageUrl: String): Result<Unit> {
    var path = "Users"
    return try {
      val uid = requireUserId()
      val cleanAvatar = avatarImageUrl.trim().take(350_000)
      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val userSnap = getServerFirst(userRef)
      if (!userSnap.exists()) {
        return Result.failure(IllegalStateException("يرجى إكمال بيانات التسجيل أولاً."))
      }
      userRef.update(
        mapOf(
          "avatarImageUrl" to cleanAvatar,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun redeemReferralCode(rawCode: String): Result<ReferralRedeemOutcome> {
    var path = "ReferralCodes"
    return try {
      val uid = requireUserId()
      val code = ReferralLogic.normalizeCode(rawCode)
      if (!ReferralLogic.isValidCodeFormat(code)) {
        return Result.failure(IllegalArgumentException("صيغة كود الدعوة غير صحيحة."))
      }

      val configRef = db.collection("CafeConfig").document("main")
      path = configRef.path
      val configSnap = getServerFirst(configRef)
      val configObj =
        if (configSnap.exists()) {
          configSnap.toObject(CafeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: CafeConfig()
        } else {
          CafeConfig()
        }
      if (!configObj.referralEnabled) {
        return Result.failure(IllegalStateException("برنامج كود الدعوة متوقف حالياً من قِبل الإدارة."))
      }

      val claimRef = db.collection("ReferralClaims").document(uid)
      path = claimRef.path
      val claimSnap = getServerFirst(claimRef)
      if (claimSnap.exists()) {
        return Result.failure(IllegalStateException("تم تفعيل كود دعوة مسبقاً لهذا الحساب."))
      }

      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val userSnap = getServerFirst(userRef)
      if (!userSnap.exists()) {
        return Result.failure(IllegalStateException("يرجى إكمال ملفك الشخصي أولاً."))
      }
      if (!userSnap.getString("referredByUserId").isNullOrBlank()) {
        return Result.failure(IllegalStateException("تم ربط كود دعوة بهذا الحساب مسبقاً."))
      }

      val codeRef = db.collection("ReferralCodes").document(code)
      path = codeRef.path
      val codeSnap = getServerFirst(codeRef)
      if (!codeSnap.exists()) {
        return Result.failure(IllegalArgumentException("كود الدعوة غير موجود، تأكد من كتابته بشكل صحيح."))
      }
      val referrerUid = codeSnap.getString("ownerUserId").orEmpty().trim()
      if (referrerUid.isBlank()) {
        return Result.failure(IllegalStateException("بيانات كود الدعوة غير مكتملة."))
      }
      if (referrerUid == uid) {
        return Result.failure(IllegalArgumentException("لا يمكنك استخدام كود الدعوة الخاص بك."))
      }

      val inviteeDiscountPct = configObj.referralDiscountPercent.coerceIn(1L, 50L)
      val existingInviteeReferralPct = (userSnap.getLong("referralDiscountPercent") ?: 0L).coerceIn(0L, 100L)
      val finalInviteeReferralPct = maxOf(existingInviteeReferralPct, inviteeDiscountPct)

      // Link referral code & grant invitee welcome referral discount immediately.
      // Referrer's reward activates atomically when the invitee places their first order.
      path = userRef.path
      userRef.update(
        mapOf(
          "referredByCode" to code,
          "referredByUserId" to referrerUid,
          "referralDiscountPercent" to finalInviteeReferralPct,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()

      Result.success(
        ReferralRedeemOutcome(
          message = "تم تفعيل كود الدعوة! حصلت على حسم $inviteeDiscountPct% في السلة، وسيتفعّل رصيد مكافأة صديقك عند طلبك الأول.",
          normalizedCode = code,
          referrerUserId = referrerUid,
          grantedDiscountPercent = finalInviteeReferralPct,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun placeOrder(
    userProfile: UserProfile?,
    loyaltyCoupon: LoyaltyCoupon?,
    cartEntries: List<CartEntry>,
    customerName: String,
    customerPhone: String,
    shopName: String,
    floor: String,
    note: String,
    payOnTab: Boolean,
    redeemLoyaltyDrink: Boolean,
    redeemWheelFreeDrink: Boolean,
    applyWheelDiscount: Boolean,
    popularItemIds: Set<String> = emptySet(),
    applyReferralDiscount: Boolean = true,
  ): Result<String> {
    var path = "Orders"
    return try {
      val uid = requireUserId()
      require(cartEntries.isNotEmpty() && cartEntries.size <= 30) { "يجب أن تحتوي السلة على صنف واحد على الأقل." }
      val cleanName = customerName.trim()
      val cleanPhone = customerPhone.trim()
      val cleanShopName = shopName.trim()
      val cleanFloor = floor.trim()
      val cleanNote = note.trim().take(300)
      require(cleanName.length in 1..80) { "يرجى إدخال اسم الشخص." }
      require(cleanPhone.length in 1..24) { "يرجى إدخال رقم الهاتف." }
      require(cleanShopName.length in 1..80) { "يرجى إدخال اسم المحل." }
      require(cleanFloor.length in 1..40) { "يرجى إدخال الطابق." }

      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      var freshUserSnap = getServerFirst(userRef)
      val resolvedEmail =
        userProfile?.email?.trim().orEmpty().ifBlank { auth.currentUser?.email.orEmpty() }
      if (!freshUserSnap.exists()) {
        val initRes =
          ensureUserAndCouponInitialized(
            fullName = cleanName,
            phone = cleanPhone,
            email = resolvedEmail,
            shopName = cleanShopName,
            floor = cleanFloor,
            customFieldValues = userProfile?.customFieldValues ?: emptyMap(),
            avatarImageUrl = userProfile?.avatarImageUrl.orEmpty(),
          )
        if (initRes.isFailure) {
          return Result.failure(
            initRes.exceptionOrNull()
              ?: IllegalStateException("تعذر تسجيل بيانات الزبون قبل إرسال الطلب.")
          )
        }
        freshUserSnap = getServerFirst(userRef)
        if (!freshUserSnap.exists()) {
          return Result.failure(IllegalStateException("تعذر إنشاء ملف الزبون على الخادم، يرجى المحاولة مجدداً."))
        }
      }

      var effectiveUser =
        freshUserSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: (userProfile ?: UserProfile(userId = uid))

      if (!effectiveUser.isRegistrationComplete()) {
        updateCustomerProfile(
          fullName = cleanName,
          phone = cleanPhone,
          shopName = cleanShopName,
          floor = cleanFloor,
          email = resolvedEmail,
          customFieldValues = effectiveUser.customFieldValues.ifEmpty { userProfile?.customFieldValues ?: emptyMap() },
        )
        effectiveUser =
          effectiveUser.copy(
            fullName = cleanName,
            phone = cleanPhone,
            shopName = cleanShopName,
            floor = cleanFloor,
          )
      }

      val couponRef = db.collection("LoyaltyCoupons").document(uid)
      path = couponRef.path
      val freshCouponSnap = getServerFirst(couponRef)
      val effectiveCoupon =
        if (freshCouponSnap.exists()) {
          freshCouponSnap.toObject(LoyaltyCoupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          ensureUserAndCouponInitialized(
            fullName = cleanName,
            phone = cleanPhone,
            email = resolvedEmail,
            shopName = cleanShopName,
            floor = cleanFloor,
            customFieldValues = effectiveUser.customFieldValues,
            avatarImageUrl = effectiveUser.avatarImageUrl,
          )
          null
        }

      val orderItems =
        cartEntries.map { entry ->
          OrderItem(
            menuItemId = entry.menuItem.id,
            name = entry.displayName().take(80),
            unitPrice = entry.unitPrice(),
            quantity = entry.quantity.toLong(),
          )
        }
      val summary = orderItems.joinToString("، ") { "${it.quantity}× ${it.name}" }.take(300)
      val resolvedWheelGrantedAt =
        if (CafeFormatters.effectiveDiscountPercent(effectiveUser) > 0L) {
          freshUserSnap.getTimestamp("discountGrantedAt")
            ?: freshUserSnap.getTimestamp("lastSpinAt")
            ?: effectiveUser.discountGrantedAt
            ?: effectiveUser.lastSpinAt
        } else {
          null
        }
      val pricing =
        OrderPricingCalculator.calculate(
          entries = cartEntries,
          userProfile = effectiveUser,
          loyaltyCoupon = effectiveCoupon,
          redeemLoyaltyDrink = redeemLoyaltyDrink,
          redeemWheelFreeDrink = redeemWheelFreeDrink,
          applyWheelDiscount = applyWheelDiscount,
          popularItemIds = popularItemIds,
          applyReferralDiscount = applyReferralDiscount,
        )
      val subtotal = pricing.subtotal
      val appliedWheelPercent = pricing.appliedWheelDiscountPercent
      val appliedReferralPercent = pricing.appliedReferralDiscountPercent
      val totalDiscount = pricing.discountAmount
      val totalAmount = pricing.totalAmount
      // Pay later / On Tab is the built-in default for all customer orders
      val paymentStatus = PaymentStatus.ON_TAB.name

      val orderRef = db.collection("Orders").document()
      val orderId = orderRef.id
      path = orderRef.path
      val usedWheelFreeApplied = pricing.usedWheelFreeDrink
      val usedLoyaltyFreeApplied = pricing.usedLoyaltyFreeDrink

      val orderPayload =
        mutableMapOf<String, Any>(
          "userId" to uid,
          "customerName" to cleanName,
          "customerPhone" to cleanPhone,
          "shopName" to cleanShopName,
          "floor" to cleanFloor,
          "items" to orderItems.map { it.toMap() },
          "itemsSummary" to summary,
          "subtotal" to subtotal,
          "discountAmount" to totalDiscount,
          "totalAmount" to totalAmount,
          "note" to cleanNote,
          "status" to OrderStatus.PENDING.name,
          "paymentStatus" to paymentStatus,
          "usedFreeDrink" to (usedWheelFreeApplied || usedLoyaltyFreeApplied),
          "statusNote" to "",
          "appliedWheelDiscountPercent" to appliedWheelPercent,
          "appliedReferralDiscountPercent" to appliedReferralPercent,
          "usedWheelFreeDrink" to usedWheelFreeApplied,
          "usedLoyaltyFreeDrink" to usedLoyaltyFreeApplied,
          "rewardsRestoredOnCancel" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (appliedWheelPercent > 0L && resolvedWheelGrantedAt != null) {
        orderPayload["appliedWheelDiscountGrantedAt"] = resolvedWheelGrantedAt
      }
      orderRef.set(orderPayload).await()

      path = userRef.path
      val updatedRecent = (listOf(orderId) + effectiveUser.recentOrderIds).distinct().take(20)
      val updatedWheelFree =
        if (usedWheelFreeApplied) {
          (effectiveUser.freeDrinkCredits - 1L).coerceAtLeast(0L)
        } else {
          effectiveUser.freeDrinkCredits
        }
      // Active spin discount is consumed only if applied to a remaining payable balance (or cleared once expired after 24h);
      // referral discount is tracked independently and cleared only when applied.
      val updatedWheelDiscount =
        when {
          appliedWheelPercent > 0L -> 0L
          CafeFormatters.isDiscountExpired(effectiveUser) -> 0L
          else -> effectiveUser.activeDiscountPercent
        }
      val updatedReferralDiscount =
        if (appliedReferralPercent > 0L) 0L else effectiveUser.referralDiscountPercent

      userRef.update(
        mapOf(
          "recentOrderIds" to updatedRecent,
          "lastOrderId" to orderId,
          "lastOrderStatus" to OrderStatus.PENDING.name,
          "activeDiscountPercent" to updatedWheelDiscount,
          "referralDiscountPercent" to updatedReferralDiscount,
          "freeDrinkCredits" to updatedWheelFree,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      if (usedLoyaltyFreeApplied && effectiveCoupon != null) {
        path = couponRef.path
        couponRef.update(
          mapOf(
            "freeDrinksAvailable" to FieldValue.increment(-1L),
            "totalRedeemed" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      // Check if this invitee has a linked referral code that hasn't been claimed yet.
      val resolvedReferrerUid =
        effectiveUser.referredByUserId.trim().ifBlank {
          freshUserSnap.getString("referredByUserId").orEmpty().trim()
        }
      val resolvedReferredByCode =
        ReferralLogic.normalizeCode(
          effectiveUser.referredByCode.ifBlank { freshUserSnap.getString("referredByCode").orEmpty() }
        )

      if (resolvedReferrerUid.isNotBlank() &&
        resolvedReferrerUid != uid &&
        ReferralLogic.isValidCodeFormat(resolvedReferredByCode)
      ) {
        try {
          val claimRef = db.collection("ReferralClaims").document(uid)
          path = claimRef.path
          val claimSnap = getServerFirst(claimRef)
          if (!claimSnap.exists()) {
            val configRef = db.collection("CafeConfig").document("main")
            val configSnap = getServerFirst(configRef)
            val configObj =
              if (configSnap.exists()) {
                configSnap.toObject(CafeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?: CafeConfig()
              } else {
                CafeConfig()
              }

            if (configObj.referralEnabled) {
              val rewardType = ReferralRewardType.fromRaw(configObj.referralRewardType)
              val discountPct =
                if (rewardType == ReferralRewardType.DISCOUNT) {
                  configObj.referralDiscountPercent.coerceIn(1L, 50L)
                } else {
                  0L
                }

              val refBatch = db.batch()
              refBatch.set(
                claimRef,
                mapOf(
                  "claimerUserId" to uid,
                  "referrerUserId" to resolvedReferrerUid,
                  "code" to resolvedReferredByCode,
                  "rewardType" to rewardType.name,
                  "discountPercent" to discountPct,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )

              val referrerRef = db.collection("Users").document(resolvedReferrerUid)
              if (rewardType == ReferralRewardType.FREE_DRINK) {
                refBatch.update(
                  referrerRef,
                  mapOf(
                    "freeDrinkCredits" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                  ),
                )
              } else {
                refBatch.update(
                  referrerRef,
                  mapOf(
                    "referralDiscountPercent" to discountPct,
                    "updatedAt" to FieldValue.serverTimestamp(),
                  ),
                )
              }

              val rewardDesc =
                if (rewardType == ReferralRewardType.FREE_DRINK) "مشروب مجاني"
                else "حسم $discountPct% من الدعوة"
              val notifRef = db.collection("Notifications").document()
              refBatch.set(
                notifRef,
                mapOf(
                  "recipientId" to resolvedReferrerUid,
                  "title" to "تفعيل مكافأة كود الدعوة 🎉",
                  "body" to "قام صديقك المدعو بعملية طلبه الأول من المقهى ($cleanShopName)! تم تفعيل مكافأتك بنجاح ($rewardDesc).",
                  "type" to NotificationType.LOYALTY_REWARD.name,
                  "orderId" to orderId,
                  "read" to false,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
              refBatch.commit().await()
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Failure to claim referral reward should not break the order placement itself
          android.util.Log.w("CafeRepository", "Referral claim activation failed for uid=$uid", e)
        }
      }

      // Emit instant smart notification for the cafe owner (ADMIN) — non-fatal post-commit
      try {
        val notifRef = db.collection("Notifications").document()
        path = notifRef.path
        val locationTag = "$cleanShopName • طابق $cleanFloor"
        val noteSuffix = if (cleanNote.isNotBlank()) " — ملاحظة: $cleanNote" else ""
        notifRef.set(
          mapOf(
            "recipientId" to "ADMIN",
            "title" to "طلب جديد من $cleanName ($cleanShopName)".take(100),
            "body" to "$summary — $locationTag$noteSuffix".take(400),
            "type" to NotificationType.NEW_ORDER.name,
            "orderId" to orderId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        android.util.Log.w("CafeRepository", "Admin new order notification failed for orderId=$orderId", e)
      }

      Result.success(orderId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun cancelPendingOrder(orderId: String): Result<OrderRewardRestoreUpdate?> {
    var path = "Orders/$orderId"
    return try {
      val uid = requireUserId()
      require(orderId.isNotBlank()) { "Order ID required" }
      val ref = db.collection("Orders").document(orderId)
      path = ref.path
      val snap = getServerFirst(ref)
      val existingOrder =
        if (snap.exists()) {
          snap.toObject(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        } ?: return Result.failure(IllegalStateException("لم يتم العثور على الطلب."))

      if (existingOrder.userId != uid) {
        return Result.failure(IllegalStateException("لا يمكنك إلغاء طلب مستخدم آخر."))
      }
      val previousStatus = OrderStatus.fromRaw(existingOrder.status)
      if (previousStatus == OrderStatus.CANCELLED) {
        return Result.success(null)
      }
      if (previousStatus != OrderStatus.PENDING) {
        return Result.failure(IllegalStateException("لا يمكن إلغاء الطلب بعد بدء تحضيره."))
      }

      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      val userSnap = getServerFirst(userRef)
      val currentUser =
        if (userSnap.exists()) {
          userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      val rewardRestore =
        if (currentUser != null) {
          OrderDiscountRestorePolicy.evaluateOnCancel(
            currentUser = currentUser,
            order = existingOrder,
            previousStatus = previousStatus,
            newStatus = OrderStatus.CANCELLED,
          )
        } else {
          null
        }

      val couponRef = db.collection("LoyaltyCoupons").document(uid)
      val existingCoupon =
        if (rewardRestore?.restoreLoyaltyFreeDrink == true) {
          path = couponRef.path
          val couponSnap = getServerFirst(couponRef)
          if (couponSnap.exists()) {
            couponSnap.toObject(LoyaltyCoupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        } else {
          null
        }

      val batch = db.batch()
      val orderUpdates =
        mutableMapOf<String, Any>(
          "status" to OrderStatus.CANCELLED.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (rewardRestore?.didRestoreAny == true) {
        orderUpdates["rewardsRestoredOnCancel"] = true
      }
      batch.update(ref, orderUpdates)

      if (currentUser != null && rewardRestore != null && rewardRestore.didRestoreAny) {
        val userUpdates =
          mutableMapOf<String, Any>(
            "lastOrderId" to orderId,
            "lastOrderStatus" to OrderStatus.CANCELLED.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (rewardRestore.restoredWheelDiscountPercent > 0L) {
          userUpdates["activeDiscountPercent"] = rewardRestore.activeDiscountPercent
          rewardRestore.discountGrantedAt?.let { userUpdates["discountGrantedAt"] = it }
        }
        if (rewardRestore.restoredReferralDiscountPercent > 0L) {
          userUpdates["referralDiscountPercent"] = rewardRestore.referralDiscountPercent
        }
        if (rewardRestore.restoredWheelFreeDrink) {
          userUpdates["freeDrinkCredits"] = rewardRestore.freeDrinkCredits
        }
        batch.update(userRef, userUpdates)
      }

      if (rewardRestore?.restoreLoyaltyFreeDrink == true && existingCoupon != null) {
        batch.update(
          couponRef,
          mapOf(
            "freeDrinksAvailable" to (existingCoupon.freeDrinksAvailable + 1L).coerceAtMost(100L),
            "totalRedeemed" to (existingCoupon.totalRedeemed - 1L).coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      path = ref.path
      batch.commit().await()

      // Secondary notifications after cancel commit must never mask a successful order cancellation.
      try {
        val notifRef = db.collection("Notifications").document()
        val customerName = existingOrder.customerName.trim().ifBlank { "أحد الزبائن" }
        val locationTag =
          listOfNotNull(
            existingOrder.shopName.trim().takeIf { it.isNotBlank() },
            existingOrder.floor.trim().takeIf { it.isNotBlank() }?.let { "طابق $it" },
          ).joinToString(" • ")
        val summary = existingOrder.itemsSummary.trim().ifBlank { "طلب معلق" }
        val body =
          if (locationTag.isNotBlank()) "تم إلغاء الطلب ($summary) — $locationTag"
          else "تم إلغاء الطلب ($summary) من قِبل الزبون."
        notifRef.set(
          mapOf(
            "recipientId" to "ADMIN",
            "title" to "ألغى $customerName طلبه".take(100),
            "body" to body.take(400),
            "type" to NotificationType.ORDER_STATUS.name,
            "orderId" to orderId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        android.util.Log.w("CafeRepository", "Admin cancel notification failed for orderId=$orderId", e)
      }

      if (rewardRestore?.didRestoreAny == true) {
        val restoredParts = buildList {
          if (rewardRestore.restoredWheelDiscountPercent > 0L) {
            add("حسم ${rewardRestore.restoredWheelDiscountPercent}% ضمن مدة صلاحيته")
          }
          if (rewardRestore.restoredReferralDiscountPercent > 0L) {
            add("حسم الدعوة ${rewardRestore.restoredReferralDiscountPercent}%")
          }
          if (rewardRestore.restoredWheelFreeDrink || rewardRestore.restoreLoyaltyFreeDrink) {
            add("رصيد المشروب المجاني")
          }
        }
        if (restoredParts.isNotEmpty()) {
          try {
            val restoreNotifRef = db.collection("Notifications").document()
            restoreNotifRef.set(
              mapOf(
                "recipientId" to uid,
                "title" to "تمت إعادة مكافأتك بعد إلغاء الطلب".take(100),
                "body" to "تم إلغاء طلبك وإعادة ${restoredParts.joinToString(" و ")} إلى حسابك للاستخدام مرة أخرى.".take(400),
                "type" to NotificationType.LOYALTY_REWARD.name,
                "orderId" to orderId,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            android.util.Log.w("CafeRepository", "Customer reward restore notification failed for orderId=$orderId", e)
          }
        }
      }

      Result.success(rewardRestore)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun claimWheelReward(userProfile: UserProfile, prize: WheelPrize): Result<UserProfile> {
    var path = "Users/${userProfile.userId}"
    return try {
      val uid = requireUserId()
      check(uid == userProfile.userId)
      val userRef = db.collection("Users").document(uid)
      path = userRef.path
      var snap = getServerFirst(userRef)
      if (!snap.exists()) {
        val initRes =
          ensureUserAndCouponInitialized(
            fullName = userProfile.fullName,
            phone = userProfile.phone,
            email = userProfile.email.ifBlank { auth.currentUser?.email.orEmpty() },
            shopName = userProfile.shopName,
            floor = userProfile.floor,
            customFieldValues = userProfile.customFieldValues,
            avatarImageUrl = userProfile.avatarImageUrl,
          )
        if (initRes.isFailure) {
          return Result.failure(initRes.exceptionOrNull() ?: IllegalStateException("تعذر تهيئة حساب الزبون."))
        }
        snap = getServerFirst(userRef)
      }
      val serverProfile =
        if (snap.exists()) {
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: userProfile
        } else {
          userProfile
        }

      if (!CafeFormatters.isSpinAvailable(serverProfile.lastSpinAt)) {
        val remaining =
          CafeFormatters.formatRemainingDurationAr(
            CafeFormatters.remainingSpinCooldownMs(serverProfile.lastSpinAt)
          )
        return Result.failure(
          SpinCooldownActiveException(
            lastSpinAt = serverProfile.lastSpinAt,
            message = "يحق لك لف الدولاب مرة واحدة كل 24 ساعة. متبقي: $remaining",
          )
        )
      }

      val nextSpinCount = serverProfile.spinCount.coerceAtLeast(0L) + 1L
      val updates = mutableMapOf<String, Any>(
        "lastSpinAt" to FieldValue.serverTimestamp(),
        "spinCount" to nextSpinCount,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      var updatedDiscount = serverProfile.activeDiscountPercent
      var updatedGrantedAt = serverProfile.discountGrantedAt
      var updatedCredits = serverProfile.freeDrinkCredits
      var updatedLastFreeSpin = serverProfile.lastFreeDrinkSpinCount

      if (prize.type == "DISCOUNT") {
        updatedDiscount = prize.value.coerceIn(1L, 50L)
        updates["activeDiscountPercent"] = updatedDiscount
        updates["discountGrantedAt"] = FieldValue.serverTimestamp()
      } else {
        if (CafeFormatters.isDiscountExpired(serverProfile)) {
          updatedDiscount = 0L
          updates["activeDiscountPercent"] = 0L
        }
        if (prize.type == "FREE_DRINK") {
          updatedCredits = serverProfile.freeDrinkCredits + 1L
          updatedLastFreeSpin = nextSpinCount
          updates["freeDrinkCredits"] = updatedCredits
          updates["lastFreeDrinkSpinCount"] = nextSpinCount
        }
      }

      userRef.update(updates).await()
      val committedSnap = runCatching { getServerFirst(userRef) }.getOrNull()
      val committedSpinAt =
        committedSnap?.getTimestamp("lastSpinAt") ?: com.google.firebase.Timestamp.now()
      val committedGrantedAt =
        if (prize.type == "DISCOUNT") {
          committedSnap?.getTimestamp("discountGrantedAt") ?: committedSpinAt
        } else {
          committedSnap?.getTimestamp("discountGrantedAt") ?: updatedGrantedAt
        }
      Result.success(
        serverProfile.copy(
          lastSpinAt = committedSpinAt,
          spinCount = nextSpinCount,
          lastFreeDrinkSpinCount = updatedLastFreeSpin,
          freeDrinkCredits = updatedCredits,
          activeDiscountPercent = updatedDiscount,
          discountGrantedAt = committedGrantedAt,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markNotificationRead(notificationId: String): Result<Unit> {
    val path = "Notifications/$notificationId"
    return try {
      requireUserId()
      if (notificationId.isBlank()) return Result.success(Unit)
      db.collection("Notifications").document(notificationId)
        .update(mapOf("read" to true))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markAllAdminNotificationsRead(notifications: List<CafeNotification>): Result<Unit> {
    val path = "Notifications"
    return try {
      requireUserId()
      val unreadIds = notifications.filter { !it.read && it.id.isNotBlank() }.map { it.id }
      if (unreadIds.isEmpty()) return Result.success(Unit)
      for (chunk in unreadIds.chunked(400)) {
        val batch = db.batch()
        for (id in chunk) {
          batch.update(db.collection("Notifications").document(id), mapOf("read" to true))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteNotification(notificationId: String): Result<Unit> {
    val path = "Notifications/$notificationId"
    return try {
      requireUserId()
      if (notificationId.isBlank()) return Result.success(Unit)
      db.collection("Notifications").document(notificationId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteNotifications(notificationIds: List<String>): Result<Unit> {
    val path = "Notifications"
    return try {
      requireUserId()
      val ids = notificationIds.filter { it.isNotBlank() }.distinct()
      if (ids.isEmpty()) return Result.success(Unit)
      for (chunk in ids.chunked(400)) {
        val batch = db.batch()
        for (id in chunk) {
          batch.delete(db.collection("Notifications").document(id))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- ADMIN OPERATIONS ---

  suspend fun seedDefaultCafeDataIfEmpty(): Result<Unit> {
    var path = "CafeConfig/main"
    return try {
      requireUserId()
      val configRef = db.collection("CafeConfig").document("main")
      val configSnap = configRef.get().await()
      if (!configSnap.exists()) {
        val defaultConfig = CafeConfig()
        configRef.set(
          mapOf(
            "cafeName" to defaultConfig.cafeName,
            "open" to defaultConfig.open,
            "couponFeatureEnabled" to defaultConfig.couponFeatureEnabled,
            "wheelFeatureEnabled" to defaultConfig.wheelFeatureEnabled,
            "primaryColorHex" to defaultConfig.primaryColorHex,
            "accentColorHex" to defaultConfig.accentColorHex,
            "backgroundColorHex" to defaultConfig.backgroundColorHex,
            "fontStyle" to defaultConfig.fontStyle,
            "bannerImageKey" to defaultConfig.bannerImageKey,
            "startHeroImageKey" to defaultConfig.startHeroImageKey,
            "signatureImageKey" to defaultConfig.signatureImageKey,
            "promoAds" to defaultConfig.promoAds.map { it.toMap() },
            "menuCategories" to defaultConfig.menuCategories.map { it.toMap() },
            "startBadgeText" to defaultConfig.startBadgeText,
            "startTitle" to defaultConfig.startTitle,
            "startSubtitle" to defaultConfig.startSubtitle,
            "startCardTitle" to defaultConfig.startCardTitle,
            "startCardSubtitle" to defaultConfig.startCardSubtitle,
            "startHighlights" to defaultConfig.startHighlights,
            "startCustomFields" to defaultConfig.startCustomFields.map { it.toMap() },
            "aboutTitle" to defaultConfig.aboutTitle,
            "aboutBody" to defaultConfig.aboutBody,
            "copyrightText" to defaultConfig.copyrightText,
            "referralEnabled" to defaultConfig.referralEnabled,
            "referralRewardType" to defaultConfig.referralRewardType,
            "referralDiscountPercent" to defaultConfig.referralDiscountPercent,
            "currencyLabel" to defaultConfig.currencyLabel,
            "statusNoticeVisible" to defaultConfig.statusNoticeVisible,
            "workingHoursVisible" to defaultConfig.workingHoursVisible,
            "workingHoursText" to defaultConfig.workingHoursText,
            "closedStatusMessage" to defaultConfig.closedStatusMessage,
            "wheelPrizes" to defaultConfig.wheelPrizes.map { it.toMap() },
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      path = "MenuItems"
      val menuSnap = db.collection("MenuItems").limit(1).get().await()
      if (menuSnap.isEmpty) {
        val starterItems =
          listOf(
            MenuItem(
              name = "سبانيش لاتيه بالكراميل",
              description = "إسبريسو مزدوج مع الحليب المبخر وكريمة الكراميل الغنية.",
              category = "إسبريسو",
              price = 150.0,
              imageUrl = "preset:signature",
              available = true,
              featured = true,
              sortOrder = 1L,
            ),
            MenuItem(
              name = "فلات وايت",
              description = "جرعة ريستريتو متوازنة مع رغوة حليب ناعمة.",
              category = "إسبريسو",
              price = 120.0,
              imageUrl = "preset:hero",
              available = true,
              featured = true,
              sortOrder = 2L,
            ),
            MenuItem(
              name = "كولد برو فانيلا مثلج",
              description = "قهوة مقطرة على البارد لمدة 18 ساعة مع نكهة الفانيلا.",
              category = "مشروبات باردة",
              price = 140.0,
              imageUrl = "preset:signature",
              available = true,
              featured = false,
              sortOrder = 3L,
            ),
            MenuItem(
              name = "ماتشا لاتيه",
              description = "ماتشا يابانية مطحونة بالحجر مع حليب الشوفان البارد.",
              category = "شاي وماتشا",
              price = 160.0,
              imageUrl = "preset:hero",
              available = true,
              featured = false,
              sortOrder = 4L,
            ),
            MenuItem(
              name = "قهوة عربية بالهيل",
              description = "قهوة عربية محمصة مع الهيل الأخضر الطازج.",
              category = "مشروبات خاصة",
              price = 100.0,
              imageUrl = "preset:hero",
              available = true,
              featured = true,
              sortOrder = 5L,
            ),
            MenuItem(
              name = "كرواسون باللوز والزبدة",
              description = "كرواسون مقرمش محشو بكريمة اللوز المحمص.",
              category = "معجنات",
              price = 110.0,
              imageUrl = "preset:signature",
              available = true,
              featured = false,
              sortOrder = 6L,
            ),
          )
        for (item in starterItems) {
          val ref = db.collection("MenuItems").document()
          ref.set(
            mapOf(
              "name" to item.name,
              "description" to item.description,
              "category" to item.category,
              "price" to item.price,
              "imageUrl" to item.imageUrl,
              "available" to item.available,
              "featured" to item.featured,
              "sortOrder" to item.sortOrder,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateOrderStatus(
    order: CafeOrder,
    newStatus: OrderStatus,
    statusNote: String,
    paymentStatus: PaymentStatus? = null,
  ): Result<Unit> {
    var path = "Orders/${order.id}"
    return try {
      requireUserId()
      val cleanStatusNote = statusNote.trim().take(200)
      val orderRef = db.collection("Orders").document(order.id)
      val freshOrderSnap = runCatching { getServerFirst(orderRef) }.getOrNull()
      val latestOrder =
        (if (freshOrderSnap != null && freshOrderSnap.exists()) {
          freshOrderSnap.toObject(CafeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }) ?: order
      val previousStatus = OrderStatus.fromRaw(latestOrder.status)
      val wasCompleted = previousStatus == OrderStatus.COMPLETED
      val nowCompleted = newStatus == OrderStatus.COMPLETED
      val finalPaymentStatus = paymentStatus?.name ?: latestOrder.paymentStatus
      val resolvedPaymentStatus = PaymentStatus.fromRaw(finalPaymentStatus)

      val userRef = db.collection("Users").document(latestOrder.userId)
      path = userRef.path
      val userSnap = getServerFirst(userRef)
      val currentUser =
        if (userSnap.exists()) {
          userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      val rewardRestore =
        if (currentUser != null) {
          OrderDiscountRestorePolicy.evaluateOnAdminCancel(
            currentUser = currentUser,
            order = latestOrder,
            previousStatus = previousStatus,
            newStatus = newStatus,
          )
        } else {
          null
        }

      val couponRef = db.collection("LoyaltyCoupons").document(latestOrder.userId)
      val needsCouponRead =
        (rewardRestore?.restoreLoyaltyFreeDrink == true) || (!wasCompleted && nowCompleted)
      val existingCoupon =
        if (needsCouponRead) {
          path = couponRef.path
          val couponSnap = getServerFirst(couponRef)
          if (couponSnap.exists()) {
            couponSnap.toObject(LoyaltyCoupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        } else {
          null
        }

      val batch = db.batch()
      val orderUpdates =
        mutableMapOf<String, Any>(
          "status" to newStatus.name,
          "statusNote" to cleanStatusNote,
          "paymentStatus" to finalPaymentStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (rewardRestore?.didRestoreAny == true) {
        orderUpdates["rewardsRestoredOnCancel"] = true
      }
      batch.update(orderRef, orderUpdates)

      if (currentUser != null) {
        val billing =
          OrderBillingPolicy.applyOrderStatusTransition(
            currentUser = currentUser,
            order = latestOrder,
            previousStatus = previousStatus,
            newStatus = newStatus,
            finalPaymentStatus = resolvedPaymentStatus,
          )
        val userUpdates =
          mutableMapOf<String, Any>(
            "lastOrderStatus" to newStatus.name,
            "totalOrders" to billing.totalOrders,
            "completedOrders" to billing.completedOrders,
            "outstandingDues" to billing.outstandingDues,
            "accountStatus" to billing.accountStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (rewardRestore != null && rewardRestore.didRestoreAny) {
          if (rewardRestore.restoredWheelDiscountPercent > 0L) {
            userUpdates["activeDiscountPercent"] = rewardRestore.activeDiscountPercent
            rewardRestore.discountGrantedAt?.let { userUpdates["discountGrantedAt"] = it }
          }
          if (rewardRestore.restoredReferralDiscountPercent > 0L) {
            userUpdates["referralDiscountPercent"] = rewardRestore.referralDiscountPercent
          }
          if (rewardRestore.restoredWheelFreeDrink) {
            userUpdates["freeDrinkCredits"] = rewardRestore.freeDrinkCredits
          }
        }
        batch.update(userRef, userUpdates)
      }

      var unlockedFreeDrinkTarget: Long? = null
      if (existingCoupon != null) {
        var nextFree = existingCoupon.freeDrinksAvailable
        var nextRedeemed = existingCoupon.totalRedeemed
        var nextStamps = existingCoupon.stampsCount
        var nextLastStampedOrderId = existingCoupon.lastStampedOrderId
        var couponChanged = false

        if (rewardRestore?.restoreLoyaltyFreeDrink == true) {
          nextFree = (nextFree + 1L).coerceAtMost(100L)
          nextRedeemed = (nextRedeemed - 1L).coerceAtLeast(0L)
          couponChanged = true
        }
        if (!wasCompleted && nowCompleted && existingCoupon.lastStampedOrderId != latestOrder.id) {
          val target = existingCoupon.targetStamps.coerceIn(1L, 20L)
          val stamped =
            LoyaltyStampPolicy.applyCompletedOrderStamp(
              currentStampsCount = nextStamps,
              targetStamps = target,
              currentFreeDrinksAvailable = nextFree,
            )
          nextStamps = stamped.stampsCount
          nextFree = stamped.freeDrinksAvailable
          if (stamped.earnedFreeDrinks > 0L) {
            unlockedFreeDrinkTarget = target
          }
          nextLastStampedOrderId = latestOrder.id
          couponChanged = true
        }
        if (couponChanged) {
          batch.update(
            couponRef,
            mapOf(
              "stampsCount" to nextStamps,
              "freeDrinksAvailable" to nextFree,
              "totalRedeemed" to nextRedeemed,
              "lastStampedOrderId" to nextLastStampedOrderId,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      } else if (!wasCompleted && nowCompleted && latestOrder.userId.isNotBlank()) {
        val defaultTarget = 10L
        val stamped =
          LoyaltyStampPolicy.applyCompletedOrderStamp(
            currentStampsCount = 0L,
            targetStamps = defaultTarget,
            currentFreeDrinksAvailable = 0L,
          )
        batch.set(
          couponRef,
          mapOf(
            "userId" to latestOrder.userId,
            "stampsCount" to stamped.stampsCount,
            "targetStamps" to defaultTarget,
            "freeDrinksAvailable" to stamped.freeDrinksAvailable,
            "totalRedeemed" to 0L,
            "couponVisible" to true,
            "lastStampedOrderId" to latestOrder.id,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      path = orderRef.path
      batch.commit().await()

      if (rewardRestore?.didRestoreAny == true) {
        val restoredParts = buildList {
          if (rewardRestore.restoredWheelDiscountPercent > 0L) {
            add("حسم ${rewardRestore.restoredWheelDiscountPercent}% ضمن مدة صلاحيته")
          }
          if (rewardRestore.restoredReferralDiscountPercent > 0L) {
            add("حسم الدعوة ${rewardRestore.restoredReferralDiscountPercent}%")
          }
          if (rewardRestore.restoredWheelFreeDrink || rewardRestore.restoreLoyaltyFreeDrink) {
            add("رصيد المشروب المجاني")
          }
        }
        if (restoredParts.isNotEmpty()) {
          try {
            db.collection("Notifications").document().set(
              mapOf(
                "recipientId" to latestOrder.userId,
                "title" to "تمت إعادة مكافأتك بعد إلغاء الطلب".take(100),
                "body" to "تم إلغاء الطلب من قِبل الإدارة وتمت إعادة ${restoredParts.joinToString(" و ")} إلى حسابك للاستخدام مرة أخرى.".take(400),
                "type" to NotificationType.LOYALTY_REWARD.name,
                "orderId" to latestOrder.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            android.util.Log.w("CafeRepository", "Admin cancel reward restore notification failed for orderId=${latestOrder.id}", e)
          }
        }
      }

      val targetReached = unlockedFreeDrinkTarget
      if (targetReached != null) {
        try {
          db.collection("Notifications").document().set(
            mapOf(
              "recipientId" to latestOrder.userId,
              "title" to "ربحت مشروباً مجانياً!",
              "body" to "أتممت $targetReached طلبات! كوبون المشروب المجاني جاهز للاستخدام.",
              "type" to NotificationType.LOYALTY_REWARD.name,
              "orderId" to latestOrder.id,
              "read" to false,
              "createdAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          android.util.Log.w("CafeRepository", "Loyalty unlock notification failed for orderId=${latestOrder.id}", e)
        }
      }

      // Customer receives an order status notification ONLY when the order is delivered (COMPLETED)
      if (OrderNotificationPolicy.shouldNotifyCustomerOnStatusChange(previousStatus, newStatus)) {
        try {
          val deliveredMsg = "تم تسليم طلبك (${order.itemsSummary}). صحة وعافية!"
          val fullBody =
            if (cleanStatusNote.isNotBlank()) "$deliveredMsg — $cleanStatusNote" else deliveredMsg

          db.collection("Notifications").document().set(
            mapOf(
              "recipientId" to order.userId,
              "title" to "تم تسليم طلبك".take(100),
              "body" to fullBody.take(400),
              "type" to NotificationType.ORDER_STATUS.name,
              "orderId" to order.id,
              "read" to false,
              "createdAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          android.util.Log.w("CafeRepository", "Delivered notification failed for orderId=${order.id}", e)
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun settleCustomerBalance(
    customer: UserProfile,
    amountPaid: Double,
    currencyLabel: String,
  ): Result<Unit> {
    var path = "Users/${customer.userId}"
    return try {
      requireUserId()
      require(amountPaid >= 0.0) { "Amount paid must be non-negative." }
      val remainingDues = max(0.0, customer.outstandingDues - amountPaid)
      val newStatus =
        if (remainingDues <= 0.001) AccountStatus.SETTLED.name else AccountStatus.HAS_DUES.name

      db.collection("Users").document(customer.userId).update(
        mapOf(
          "outstandingDues" to if (remainingDues <= 0.001) 0.0 else remainingDues,
          "accountStatus" to newStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      if (remainingDues <= 0.001) {
        val unpaidOrders =
          db.collection("Orders")
            .whereEqualTo("userId", customer.userId)
            .get()
            .await()
        val docsToMarkPaid =
          unpaidOrders.documents.filter { doc ->
            val payStatus = doc.getString("paymentStatus")
            payStatus == PaymentStatus.ON_TAB.name || payStatus == PaymentStatus.UNPAID.name
          }
        for (chunk in docsToMarkPaid.chunked(400)) {
          val batch = db.batch()
          for (doc in chunk) {
            batch.update(
              doc.reference,
              mapOf(
                "paymentStatus" to PaymentStatus.PAID.name,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
          }
          batch.commit().await()
        }
      }

      val notifRef = db.collection("Notifications").document()
      path = notifRef.path
      val body =
        if (remainingDues <= 0.001) {
          "تمت تسوية رصيدك بمبلغ ${CafeFormatters.formatPrice(amountPaid, currencyLabel)} بالكامل. شكراً لك!"
        } else {
          "تم تسجيل دفعة بمبلغ ${CafeFormatters.formatPrice(amountPaid, currencyLabel)}. المتبقي: ${CafeFormatters.formatPrice(remainingDues, currencyLabel)}."
        }
      notifRef.set(
        mapOf(
          "recipientId" to customer.userId,
          "title" to "تحديث الرصيد",
          "body" to body.take(400),
          "type" to NotificationType.BALANCE_SETTLED.name,
          "orderId" to "",
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun addCustomerDues(customer: UserProfile, additionalDues: Double): Result<Unit> {
    val path = "Users/${customer.userId}"
    return try {
      requireUserId()
      require(additionalDues > 0.0) { "Amount must be greater than 0." }
      val newDues = customer.outstandingDues + additionalDues
      db.collection("Users").document(customer.userId).update(
        mapOf(
          "outstandingDues" to newDues,
          "accountStatus" to AccountStatus.HAS_DUES.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveCustomerByAdmin(
    existingUserId: String?,
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    email: String,
    avatarImageUrl: String,
    outstandingDues: Double,
    balance: Double,
    accountStatus: AccountStatus,
    activeDiscountPercent: Long,
    freeDrinkCredits: Long,
    totalOrders: Long? = null,
    completedOrders: Long? = null,
  ): Result<Unit> {
    var path = "Users"
    return try {
      requireUserId()
      val cleanName = fullName.trim()
      val cleanPhone = phone.trim().take(24)
      val cleanShopName = shopName.trim().take(80)
      val cleanFloor = floor.trim().take(40)
      val cleanEmail = email.trim().take(120)
      val cleanAvatar = avatarImageUrl.trim().take(350_000)
      val cleanDues = outstandingDues.coerceIn(0.0, 1_000_000.0)
      val cleanBalance = balance.coerceIn(-1_000_000.0, 1_000_000.0)
      val cleanDiscount = activeDiscountPercent.coerceIn(0L, 100L)
      val cleanCredits = freeDrinkCredits.coerceIn(0L, 100L)
      val cleanTotalOrders = AdminCustomerResetLogic.sanitizeOrderCount(totalOrders)
      val cleanCompletedOrders = AdminCustomerResetLogic.sanitizeOrderCount(completedOrders)
      require(cleanName.length in 1..80) { "اسم الزبون مطلوب (من 1 إلى 80 حرفاً)." }
      require(cleanPhone.length in 1..24) { "رقم الهاتف مطلوب (بحد أقصى 24 حرفاً)." }

      val resolvedAccountStatus =
        if (cleanDues > 0.001 && accountStatus == AccountStatus.CLEAR) {
          AccountStatus.HAS_DUES
        } else {
          accountStatus
        }

      if (existingUserId.isNullOrBlank()) {
        val userRef = db.collection("Users").document()
        val newUid = userRef.id
        val generatedCode = ReferralLogic.generateCodeForUid(newUid)
        path = userRef.path
        val payload =
          mutableMapOf<String, Any>(
            "userId" to newUid,
            "fullName" to cleanName,
            "phone" to cleanPhone,
            "shopName" to cleanShopName,
            "floor" to cleanFloor,
            "email" to cleanEmail,
            "avatarImageUrl" to cleanAvatar,
            "balance" to cleanBalance,
            "outstandingDues" to cleanDues,
            "accountStatus" to resolvedAccountStatus.name,
            "totalOrders" to (cleanTotalOrders ?: 0L),
            "completedOrders" to (cleanCompletedOrders ?: 0L),
            "recentOrderIds" to emptyList<String>(),
            "activeDiscountPercent" to cleanDiscount,
            "referralDiscountPercent" to 0L,
            "freeDrinkCredits" to cleanCredits,
            "spinCount" to 0L,
            "lastFreeDrinkSpinCount" to 0L,
            "referralCode" to generatedCode,
            "referredByCode" to "",
            "referredByUserId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanDiscount > 0L) {
          payload["discountGrantedAt"] = FieldValue.serverTimestamp()
        }
        userRef.set(payload).await()

        if (generatedCode.isNotBlank()) {
          val codeRef = db.collection("ReferralCodes").document(generatedCode)
          path = codeRef.path
          runCatching {
            codeRef.set(
              mapOf(
                "code" to generatedCode,
                "ownerUserId" to newUid,
                "createdAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }

        val couponRef = db.collection("LoyaltyCoupons").document(newUid)
        path = couponRef.path
        couponRef.set(
          mapOf(
            "userId" to newUid,
            "stampsCount" to 0L,
            "targetStamps" to 10L,
            "freeDrinksAvailable" to 0L,
            "totalRedeemed" to 0L,
            "couponVisible" to true,
            "lastStampedOrderId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val userRef = db.collection("Users").document(existingUserId)
        path = userRef.path
        val existingSnap = runCatching { getServerFirst(userRef) }.getOrNull()
        val existingCode = existingSnap?.getString("referralCode").orEmpty().trim()
        val resolvedCode = existingCode.ifBlank { ReferralLogic.generateCodeForUid(existingUserId) }
        val updates =
          mutableMapOf<String, Any>(
            "fullName" to cleanName,
            "phone" to cleanPhone,
            "shopName" to cleanShopName,
            "floor" to cleanFloor,
            "email" to cleanEmail,
            "avatarImageUrl" to cleanAvatar,
            "balance" to cleanBalance,
            "outstandingDues" to cleanDues,
            "accountStatus" to resolvedAccountStatus.name,
            "activeDiscountPercent" to cleanDiscount,
            "freeDrinkCredits" to cleanCredits,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanDiscount > 0L) {
          updates["discountGrantedAt"] = FieldValue.serverTimestamp()
        }
        if (existingCode.isBlank() && resolvedCode.isNotBlank()) {
          updates["referralCode"] = resolvedCode
        }
        if (cleanTotalOrders != null) {
          updates["totalOrders"] = cleanTotalOrders
          if (cleanTotalOrders == 0L) {
            updates["recentOrderIds"] = emptyList<String>()
          }
        }
        if (cleanCompletedOrders != null) {
          updates["completedOrders"] = cleanCompletedOrders
        }
        userRef.update(updates).await()

        if (resolvedCode.isNotBlank()) {
          val codeRef = db.collection("ReferralCodes").document(resolvedCode)
          val codeSnap = runCatching { getServerFirst(codeRef) }.getOrNull()
          if (codeSnap == null || !codeSnap.exists()) {
            runCatching {
              codeRef.set(
                mapOf(
                  "code" to resolvedCode,
                  "ownerUserId" to existingUserId,
                  "createdAt" to FieldValue.serverTimestamp(),
                )
              ).await()
            }
          }
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun resetCustomersBulk(options: CustomerResetOptions): Result<CustomerResetSummary> {
    var path = "Users"
    return try {
      requireUserId()
      if (!options.hasAnySelection()) {
        return Result.success(CustomerResetSummary())
      }

      var updatedCustomers = 0
      var updatedOrders = 0
      var deletedOrders = 0
      var updatedCoupons = 0

      val userFieldUpdates =
        AdminCustomerResetLogic.buildUserResetScalarFields(
          resetDues = options.resetDues,
          resetStatsAndBalances = options.resetStatsAndBalances,
        )
      if (userFieldUpdates.isNotEmpty()) {
        path = "Users"
        val usersSnap = db.collection("Users").get().await()
        val payload = userFieldUpdates.toMutableMap().apply {
          this["updatedAt"] = FieldValue.serverTimestamp()
        }
        for (chunk in usersSnap.documents.chunked(400)) {
          val batch = db.batch()
          chunk.forEach { doc ->
            batch.update(doc.reference, payload)
          }
          batch.commit().await()
          updatedCustomers += chunk.size
        }
      }

      if (options.resetLoyaltyCoupons) {
        path = "LoyaltyCoupons"
        val couponsSnap = db.collection("LoyaltyCoupons").get().await()
        val couponPayload =
          AdminCustomerResetLogic.buildLoyaltyCouponResetScalarFields().toMutableMap().apply {
            this["updatedAt"] = FieldValue.serverTimestamp()
          }
        for (chunk in couponsSnap.documents.chunked(400)) {
          val batch = db.batch()
          chunk.forEach { doc ->
            batch.update(doc.reference, couponPayload)
          }
          batch.commit().await()
          updatedCoupons += chunk.size
        }
      }

      if (options.clearOrdersHistory) {
        path = "Orders"
        val ordersSnap = db.collection("Orders").get().await()
        for (chunk in ordersSnap.documents.chunked(400)) {
          val batch = db.batch()
          chunk.forEach { doc ->
            batch.delete(doc.reference)
          }
          batch.commit().await()
          deletedOrders += chunk.size
        }
      } else if (
        AdminCustomerResetLogic.shouldUpdateOrdersToPaid(
          resetDues = options.resetDues,
          clearOrdersHistory = options.clearOrdersHistory,
        )
      ) {
        path = "Orders"
        val pendingTabSnap =
          db.collection("Orders")
            .whereIn("paymentStatus", listOf(PaymentStatus.ON_TAB.name, PaymentStatus.UNPAID.name))
            .get()
            .await()
        for (chunk in pendingTabSnap.documents.chunked(400)) {
          val batch = db.batch()
          chunk.forEach { doc ->
            batch.update(
              doc.reference,
              mapOf(
                "paymentStatus" to PaymentStatus.PAID.name,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          batch.commit().await()
          updatedOrders += chunk.size
        }
      }

      Result.success(
        CustomerResetSummary(
          updatedCustomersCount = updatedCustomers,
          updatedOrdersCount = updatedOrders,
          deletedOrdersCount = deletedOrders,
          updatedCouponsCount = updatedCoupons,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCustomerByAdmin(userId: String): Result<Unit> {
    var path = "Users/$userId"
    return try {
      requireUserId()
      require(userId.isNotBlank()) { "معرف الزبون غير صالح." }
      db.collection("Users").document(userId).delete().await()
      val couponRef = db.collection("LoyaltyCoupons").document(userId)
      path = couponRef.path
      runCatching { couponRef.delete().await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveMenuItem(
    existingId: String?,
    name: String,
    description: String,
    category: String,
    price: Double,
    imageUrl: String,
    available: Boolean,
    featured: Boolean,
    sortOrder: Long,
  ): Result<Unit> {
    var path = "MenuItems"
    return try {
      requireUserId()
      val cleanName = name.trim()
      val cleanDesc = description.trim().take(300)
      val cleanCat = category.trim().ifBlank { "إسبريسو" }.take(40)
      val cleanImg = imageUrl.trim().ifBlank { "preset:signature" }.take(350_000)
      require(cleanName.length in 1..80) { "Name must be 1 to 80 characters." }
      require(price >= 0.0) { "Price must be 0 or higher." }

      if (existingId.isNullOrBlank()) {
        val ref = db.collection("MenuItems").document()
        path = ref.path
        ref.set(
          mapOf(
            "name" to cleanName,
            "description" to cleanDesc,
            "category" to cleanCat,
            "price" to price,
            "imageUrl" to cleanImg,
            "available" to available,
            "featured" to featured,
            "sortOrder" to sortOrder.coerceIn(0L, 10000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val ref = db.collection("MenuItems").document(existingId)
        path = ref.path
        ref.update(
          mapOf(
            "name" to cleanName,
            "description" to cleanDesc,
            "category" to cleanCat,
            "price" to price,
            "imageUrl" to cleanImg,
            "available" to available,
            "featured" to featured,
            "sortOrder" to sortOrder.coerceIn(0L, 10000L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteMenuItem(itemId: String): Result<Unit> {
    val path = "MenuItems/$itemId"
    return try {
      requireUserId()
      db.collection("MenuItems").document(itemId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun renameCategoryAcrossMenuItems(
    oldName: String,
    newName: String,
  ): Result<Int> {
    val path = "MenuItems"
    return try {
      requireUserId()
      val cleanOld = oldName.trim()
      val cleanNew = newName.trim().take(40)
      if (cleanOld.isEmpty() || cleanNew.isEmpty() || cleanOld == cleanNew) {
        return Result.success(0)
      }
      val matching = db.collection("MenuItems").whereEqualTo("category", cleanOld).get().await()
      if (matching.isEmpty) return Result.success(0)
      for (chunk in matching.documents.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { doc ->
          batch.update(
            doc.reference,
            mapOf(
              "category" to cleanNew,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }
      Result.success(matching.size())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateCafeConfig(config: CafeConfig): Result<Unit> {
    val path = "CafeConfig/main"
    return try {
      requireUserId()
      val cleanName = config.cafeName.trim().ifBlank { "majd caffe" }.take(60)
      val cleanHighlights =
        config.startHighlights.map { it.trim().take(200) }.filter { it.isNotBlank() }.take(10)
      val cleanFields =
        config.startCustomFields
          .filter { it.label.isNotBlank() }
          .take(12)
          .mapIndexed { idx, field ->
            field.copy(
              id = field.id.trim().ifBlank { "custom_$idx" }.take(40),
              label = field.label.trim().take(60),
              value = field.value.trim().take(200),
            )
          }
      val cleanPromoAds =
        config.promoAds
          .filter {
            it.title.isNotBlank() ||
              it.discountBadge.isNotBlank() ||
              it.subtitle.isNotBlank() ||
              (it.imageUrl.isNotBlank() && it.imageUrl != "preset:signature")
          }
          .take(10)
          .mapIndexed { idx, ad ->
            val resolvedType = PromoLinkType.fromRaw(ad.linkType).name
            val rawTarget = ad.linkTarget.trim().take(300)
            val sanitizedTarget =
              if (resolvedType == PromoLinkType.EXTERNAL_URL.name &&
                rawTarget.isNotBlank() &&
                !rawTarget.startsWith("http://", ignoreCase = true) &&
                !rawTarget.startsWith("https://", ignoreCase = true)
              ) {
                "https://$rawTarget".take(300)
              } else {
                rawTarget
              }
            ad.copy(
              id = ad.id.trim().ifBlank { "promo_$idx" }.take(60),
              title = ad.title.trim().take(80),
              subtitle = ad.subtitle.trim().take(160),
              discountBadge = ad.discountBadge.trim().take(30),
              imageUrl = ad.imageUrl.trim().ifBlank { "preset:signature" }.take(350_000),
              linkType = resolvedType,
              linkTarget = if (resolvedType == PromoLinkType.NONE.name) "" else sanitizedTarget,
            )
          }
      val cleanMenuCategories =
        config.menuCategories
          .filter { it.name.isNotBlank() }
          .distinctBy { it.name.trim().lowercase() }
          .take(25)
          .mapIndexed { idx, cat ->
            val mode =
              if (cat.customizationMode == CustomizationMode.PASTRY.name) {
                CustomizationMode.PASTRY.name
              } else {
                CustomizationMode.DRINK.name
              }
            cat.copy(
              id = cat.id.trim().ifBlank { "cat_${idx + 1}" }.take(60),
              name = cat.name.trim().take(40),
              customizationMode = mode,
              sortOrder = (idx + 1L),
            )
          }
      val cleanPrimaryHex =
        if (isValidHexColor(config.primaryColorHex)) config.primaryColorHex.trim()
        else "#291C0E"
      val cleanAccentHex =
        if (isValidHexColor(config.accentColorHex)) config.accentColorHex.trim()
        else "#6E473B"
      val cleanBgHex =
        if (isValidHexColor(config.backgroundColorHex)) config.backgroundColorHex.trim()
        else "#E1D4C2"
      val cleanReferralType = ReferralRewardType.fromRaw(config.referralRewardType).name
      val cleanReferralPct = config.referralDiscountPercent.coerceIn(1L, 50L)
      val payload =
        mapOf(
          "cafeName" to cleanName,
          "open" to config.open,
          "couponFeatureEnabled" to config.couponFeatureEnabled,
          "wheelFeatureEnabled" to config.wheelFeatureEnabled,
          "primaryColorHex" to cleanPrimaryHex,
          "accentColorHex" to cleanAccentHex,
          "backgroundColorHex" to cleanBgHex,
          "fontStyle" to config.fontStyle,
          "bannerImageKey" to config.bannerImageKey.take(350_000),
          "startHeroImageKey" to config.startHeroImageKey.take(350_000),
          "signatureImageKey" to config.signatureImageKey.take(350_000),
          "promoAds" to cleanPromoAds.map { it.toMap() },
          "menuCategories" to cleanMenuCategories.map { it.toMap() },
          "startBadgeText" to config.startBadgeText.trim().take(80),
          "startTitle" to config.startTitle.trim().take(80),
          "startSubtitle" to config.startSubtitle.trim().take(300),
          "startCardTitle" to config.startCardTitle.trim().take(100),
          "startCardSubtitle" to config.startCardSubtitle.trim().take(300),
          "startHighlights" to cleanHighlights,
          "startCustomFields" to cleanFields.map { it.toMap() },
          "aboutTitle" to config.aboutTitle.trim().take(100),
          "aboutBody" to config.aboutBody.trim().take(1500),
          "copyrightText" to config.copyrightText.trim().take(200),
          "referralEnabled" to config.referralEnabled,
          "referralRewardType" to cleanReferralType,
          "referralDiscountPercent" to cleanReferralPct,
          "currencyLabel" to config.currencyLabel.trim().ifBlank { "ل.س" }.take(12),
          "statusNoticeVisible" to config.statusNoticeVisible,
          "workingHoursVisible" to config.workingHoursVisible,
          "workingHoursText" to config.workingHoursText.trim().take(120),
          "closedStatusMessage" to config.closedStatusMessage.trim().take(160),
          "wheelPrizes" to config.wheelPrizes.ifEmpty { CafeConfig.defaultWheelPrizes() }.take(12).map { it.toMap() },
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("CafeConfig").document("main").set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleCustomerCouponVisibility(userId: String, visible: Boolean): Result<Unit> {
    val path = "LoyaltyCoupons/$userId"
    return try {
      requireUserId()
      val couponRef = db.collection("LoyaltyCoupons").document(userId)
      val snap = runCatching { getServerFirst(couponRef) }.getOrNull()
      if (snap != null && snap.exists()) {
        couponRef.update(
          mapOf(
            "couponVisible" to visible,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        couponRef.set(
          mapOf(
            "userId" to userId,
            "stampsCount" to 0L,
            "targetStamps" to 10L,
            "freeDrinksAvailable" to 0L,
            "totalRedeemed" to 0L,
            "couponVisible" to visible,
            "lastStampedOrderId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun sendCustomerMessage(
    profile: UserProfile?,
    fallbackName: String,
    text: String,
  ): Result<Unit> {
    var path = "CustomerMessages"
    return try {
      val uid = requireUserId()
      val cleanText = text.trim().take(600)
      require(cleanText.isNotBlank()) { "يرجى كتابة نص الرسالة قبل الإرسال." }
      val senderName = profile?.fullName?.ifBlank { fallbackName } ?: fallbackName.ifBlank { "زبون المقهى" }
      val cleanName = senderName.trim().take(80)
      val cleanPhone = profile?.phone?.trim().orEmpty().take(24)
      val cleanShop = profile?.shopName?.trim().orEmpty().take(80)
      val cleanFloor = profile?.floor?.trim().orEmpty().take(40)

      val msgRef = db.collection("CustomerMessages").document()
      path = msgRef.path
      msgRef.set(
        mapOf(
          "userId" to uid,
          "customerName" to cleanName,
          "customerPhone" to cleanPhone,
          "shopName" to cleanShop,
          "floor" to cleanFloor,
          "text" to cleanText,
          "adminReply" to "",
          "readByAdmin" to false,
          "readByCustomer" to true,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val notifRef = db.collection("Notifications").document()
      path = notifRef.path
      val senderMeta =
        listOfNotNull(
          cleanShop.takeIf { it.isNotBlank() },
          cleanFloor.takeIf { it.isNotBlank() }?.let { "طابق $it" },
        ).joinToString(" • ")
      notifRef.set(
        mapOf(
          "recipientId" to "ADMIN",
          "title" to "رسالة جديدة من $cleanName".take(100),
          "body" to
            (if (senderMeta.isNotBlank()) "[$senderMeta] $cleanText" else cleanText).take(400),
          "type" to NotificationType.CUSTOMER_MESSAGE.name,
          "orderId" to "",
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun replyToCustomerMessage(
    message: CustomerMessage,
    replyText: String,
  ): Result<Unit> {
    var path = "CustomerMessages/${message.id}"
    return try {
      requireUserId()
      val cleanReply = replyText.trim().take(600)
      require(cleanReply.isNotBlank()) { "يرجى كتابة الرد أولاً." }
      db.collection("CustomerMessages").document(message.id).update(
        mapOf(
          "adminReply" to cleanReply,
          "readByAdmin" to true,
          "readByCustomer" to false,
          "repliedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val notifRef = db.collection("Notifications").document()
      path = notifRef.path
      notifRef.set(
        mapOf(
          "recipientId" to message.userId,
          "title" to "رد من إدارة المقهى".take(100),
          "body" to cleanReply.take(400),
          "type" to NotificationType.CUSTOMER_MESSAGE.name,
          "orderId" to "",
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markCustomerMessageRead(messageId: String): Result<Unit> {
    val path = "CustomerMessages/$messageId"
    return try {
      requireUserId()
      if (messageId.isBlank()) return Result.success(Unit)
      db.collection("CustomerMessages").document(messageId)
        .update(mapOf("readByAdmin" to true))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markCustomerRepliesRead(messages: List<CustomerMessage>): Result<Unit> {
    val path = "CustomerMessages"
    return try {
      requireUserId()
      val unreadIds =
        messages
          .filter { it.id.isNotBlank() && it.adminReply.isNotBlank() && !it.readByCustomer }
          .map { it.id }
      if (unreadIds.isEmpty()) return Result.success(Unit)
      for (chunk in unreadIds.chunked(400)) {
        val batch = db.batch()
        for (id in chunk) {
          batch.update(db.collection("CustomerMessages").document(id), mapOf("readByCustomer" to true))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun addAdminEmail(rawEmail: String): Result<Unit> {
    var path = "AdminEmails"
    return try {
      val uid = requireUserId()
      val normalized = AdminEmailLogic.normalizeEmail(rawEmail)
      if (!AdminEmailLogic.isValidEmail(normalized)) {
        return Result.failure(IllegalArgumentException("يرجى إدخال بريد إلكتروني صحيح."))
      }
      if (AdminEmailLogic.isProtectedPrimary(normalized)) {
        return Result.failure(IllegalArgumentException("هذا البريد هو المشرف الأساسي ومفعّل مسبقاً."))
      }
      val docRef = db.collection("AdminEmails").document(normalized)
      path = docRef.path
      docRef.set(
        mapOf(
          "email" to normalized,
          "addedByUid" to uid,
          "addedByEmail" to (auth.currentUser?.email.orEmpty().take(120)),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun removeAdminEmail(rawEmail: String): Result<Unit> {
    val normalized = AdminEmailLogic.normalizeEmail(rawEmail)
    val path = "AdminEmails/$normalized"
    return try {
      requireUserId()
      if (!AdminEmailLogic.isValidEmail(normalized)) {
        return Result.failure(IllegalArgumentException("صيغة البريد غير صالحة."))
      }
      if (AdminEmailLogic.isProtectedPrimary(normalized)) {
        return Result.failure(IllegalStateException("لا يمكن إزالة بريد المشرف الأساسي."))
      }
      db.collection("AdminEmails").document(normalized).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun recordSpinReadyNotification(userId: String): Result<Unit> {
    val path = "Notifications"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.collection("Notifications").document().set(
        mapOf(
          "recipientId" to uid,
          "title" to "تجدّد وقت لفة دولاب الحظ!",
          "body" to "مرّت 24 ساعة ويمكنك الآن لف الدولاب من قسم المكافآت.",
          "type" to NotificationType.SPIN_READY.name,
          "orderId" to "",
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun sendCustomNotification(
    recipientId: String,
    title: String,
    body: String,
  ): Result<Unit> {
    val path = "Notifications"
    return try {
      requireUserId()
      val cleanTitle = title.trim()
      val cleanBody = body.trim()
      require(cleanTitle.length in 1..100) { "Title must be 1 to 100 characters." }
      require(cleanBody.length in 1..400) { "Message must be 1 to 400 characters." }
      db.collection("Notifications").document().set(
        mapOf(
          "recipientId" to recipientId,
          "title" to cleanTitle,
          "body" to cleanBody,
          "type" to NotificationType.ADMIN_BROADCAST.name,
          "orderId" to "",
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }
}
