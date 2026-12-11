package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.ActiveOrderSelector
import com.example.data.AdminEmail
import com.example.data.CachedCustomerRegistration
import com.example.data.CafeConfig
import com.example.data.CafeConfigCache
import com.example.data.CafeFormatters
import com.example.data.CafeNotification
import com.example.data.CafeOrder
import com.example.data.CafeRepository
import com.example.data.CustomerMessage
import com.example.data.CustomerProfileCache
import com.example.data.CustomerProfileResolver
import com.example.data.CustomerResetOptions
import com.example.data.DismissedNotificationsCache
import com.example.data.DrinkCustomizationLogic
import com.example.data.FavoriteDrinksCache
import com.example.data.FavoriteDrinksStore
import com.example.data.LoyaltyCoupon
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.MenuItemsCache
import com.example.data.MenuLayoutMode
import com.example.data.NotificationRetentionFilter
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.PopularDrinkLogic
import com.example.data.SpinCooldownActiveException
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WheelPrize
import com.example.data.unwrapFirestoreException
import com.example.notifications.CafeFcmManager
import com.example.notifications.CafeNotificationHelper
import com.example.notifications.SpinWheelNotificationScheduler
import com.google.firebase.Timestamp
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CafeViewModel(
  private val repository: CafeRepository,
  val currentUserId: String,
  val userEmail: String,
  val defaultDisplayName: String,
  val defaultPhone: String = "",
  val isAdminUser: Boolean,
  private val appContext: Context,
  initialCafeConfig: CafeConfig = CafeConfig(),
  initialMenuItems: List<MenuItem> = emptyList(),
  initialCachedRegistration: CachedCustomerRegistration? = null,
  initialLastSavedRegistration: CachedCustomerRegistration? = null,
  initialFavorites: Set<String> = emptySet(),
  initialMenuLayoutMode: MenuLayoutMode = MenuLayoutMode.GRID,
) : ViewModel() {

  private fun <T> Flow<T>.toUiStateFlow(
    initial: UiState<T> = UiState.Loading,
    errorFallback: String,
  ): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        if (repository.currentAuthenticatedUid() != currentUserId) return@catch
        val rootError = firestoreError ?: error
        Log.w("CafeViewModel", errorFallback, rootError)
        emit(UiState.Error(rootError.message ?: errorFallback))
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = initial,
      )

  val cafeConfig: StateFlow<CafeConfig> =
    repository.observeCafeConfig()
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        if (repository.currentAuthenticatedUid() != currentUserId) return@catch
        Log.w("CafeViewModel", "Error observing cafe config", error)
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = initialCafeConfig,
      )

  private val configCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { CafeConfigCache(appContext) }
  private val menuCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { MenuItemsCache(appContext) }
  private val profileCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { CustomerProfileCache(appContext) }
  private val favoritesCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FavoriteDrinksCache(appContext) }
  private val notificationsCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { DismissedNotificationsCache(appContext) }
  private val _favoriteItemIds = MutableStateFlow(initialFavorites)
  val favoriteItemIds: StateFlow<Set<String>> = _favoriteItemIds.asStateFlow()
  private val _menuLayoutMode = MutableStateFlow(initialMenuLayoutMode)
  val menuLayoutMode: StateFlow<MenuLayoutMode> = _menuLayoutMode.asStateFlow()
  private val _cachedRegistration = MutableStateFlow(initialCachedRegistration)
  private val _lastSavedRegistration = MutableStateFlow(initialLastSavedRegistration)
  val lastSavedRegistration: StateFlow<CachedCustomerRegistration?> =
    _lastSavedRegistration.asStateFlow()
  private val _optimisticSpinAtMs = MutableStateFlow(0L)
  private var isRecreatingMissingRemoteProfile = false

  private val remoteUserProfileState: StateFlow<UiState<UserProfile?>> =
    repository.observeUserProfile(currentUserId)
      .toUiStateFlow(errorFallback = "تعذر تحميل الملف الشخصي")

  private val initialResolvedProfileState: UiState<UserProfile?> =
    if (initialCachedRegistration != null && initialCachedRegistration.isComplete()) {
      UiState.Success(initialCachedRegistration.toUserProfile())
    } else {
      UiState.Loading
    }

  val userProfileState: StateFlow<UiState<UserProfile?>> =
    combine(remoteUserProfileState, _cachedRegistration, _optimisticSpinAtMs) { remoteState, cached, optimisticMs ->
      val resolved = CustomerProfileResolver.resolve(remoteState, cached)
      if (resolved is UiState.Success && resolved.data != null && optimisticMs > 0L) {
        val currentRemoteMs = resolved.data.lastSpinAt?.toDate()?.time ?: 0L
        if (currentRemoteMs == 0L || optimisticMs > currentRemoteMs) {
          UiState.Success(resolved.data.copy(lastSpinAt = Timestamp(Date(optimisticMs))))
        } else {
          resolved
        }
      } else {
        resolved
      }
    }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = initialResolvedProfileState,
      )

  val menuItemsState: StateFlow<UiState<List<MenuItem>>> =
    repository.observeMenuItems()
      .toUiStateFlow(
        initial = if (initialMenuItems.isNotEmpty()) UiState.Success(initialMenuItems) else UiState.Loading,
        errorFallback = "تعذر تحميل قائمة المشروبات",
      )

  val customerOrdersState: StateFlow<UiState<List<CafeOrder>>> =
    repository.observeCustomerOrders(currentUserId)
      .toUiStateFlow(errorFallback = "تعذر تحميل طلباتك")

  val popularItemIds: StateFlow<Set<String>> =
    combine(menuItemsState, customerOrdersState) { menuState, ordersState ->
      val menuItems = (menuState as? UiState.Success)?.data ?: emptyList()
      val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
      PopularDrinkLogic.resolvePopularItemIds(menuItems, orders)
    }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = emptySet(),
      )

  val activeOrderState: StateFlow<UiState<CafeOrder?>> =
    if (!isAdminUser) {
      customerOrdersState
        .map { state ->
          when (state) {
            is UiState.Success -> UiState.Success(ActiveOrderSelector.selectMostRecentActive(state.data))
            is UiState.Error -> UiState.Error(state.message)
            is UiState.Loading -> UiState.Loading
          }
        }
        .distinctUntilChanged()
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
          initialValue = UiState.Success(null),
        )
    } else {
      MutableStateFlow(UiState.Success(null))
    }

  private val _trackedOrderId = MutableStateFlow<String?>(null)
  val trackedOrderId: StateFlow<String?> = _trackedOrderId.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val trackedOrderState: StateFlow<UiState<CafeOrder?>> =
    _trackedOrderId
      .flatMapLatest { orderId ->
        if (orderId.isNullOrBlank()) {
          flowOf(UiState.Success(null))
        } else {
          repository.observeOrderById(orderId)
            .map<CafeOrder?, UiState<CafeOrder?>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError = error.unwrapFirestoreException()
              if (firestoreError == null && error is CancellationException) throw error
              if (repository.currentAuthenticatedUid() != currentUserId) return@catch
              val rootError = firestoreError ?: error
              emit(UiState.Error(rootError.message ?: "تعذر تتبع حالة الطلب"))
            }
        }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
        initialValue = UiState.Loading,
      )

  val loyaltyCouponState: StateFlow<UiState<LoyaltyCoupon?>> =
    repository.observeLoyaltyCoupon(currentUserId)
      .toUiStateFlow(errorFallback = "تعذر تحميل كوبون الولاء")

  private val notificationClockTicker: Flow<Long> =
    flow {
      while (true) {
        emit(System.currentTimeMillis())
        delay(60_000L)
      }
    }

  val customerNotificationsState: StateFlow<UiState<List<CafeNotification>>> =
    combine(
      repository.observeCustomerNotifications(currentUserId),
      notificationClockTicker,
    ) { notifications, nowMs ->
      NotificationRetentionFilter.filterActiveCustomerNotifications(notifications, nowMs)
    }
      .distinctUntilChanged()
      .toUiStateFlow(errorFallback = "تعذر تحميل التنبيهات")

  // Admin-scoped flows (only instantiated when verified admin)
  val allOrdersState: StateFlow<UiState<List<CafeOrder>>> =
    if (isAdminUser) {
      repository.observeAllOrders().toUiStateFlow(errorFallback = "تعذر تحميل الطلبات")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val allCustomersState: StateFlow<UiState<List<UserProfile>>> =
    if (isAdminUser) {
      repository.observeAllCustomers().toUiStateFlow(errorFallback = "تعذر تحميل قائمة الزبائن")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val allLoyaltyCouponsState: StateFlow<UiState<List<LoyaltyCoupon>>> =
    if (isAdminUser) {
      repository.observeAllLoyaltyCoupons().toUiStateFlow(errorFallback = "تعذر تحميل الكوبونات")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val adminNotificationsState: StateFlow<UiState<List<CafeNotification>>> =
    if (isAdminUser) {
      repository.observeAdminNotifications().toUiStateFlow(errorFallback = "تعذر تحميل تنبيهات الإدارة")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val customerMessagesState: StateFlow<UiState<List<CustomerMessage>>> =
    if (!isAdminUser) {
      repository.observeCustomerMessages(currentUserId).toUiStateFlow(errorFallback = "تعذر تحميل الرسائل")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val allCustomerMessagesState: StateFlow<UiState<List<CustomerMessage>>> =
    if (isAdminUser) {
      repository.observeAllCustomerMessages().toUiStateFlow(errorFallback = "تعذر تحميل رسائل الزبائن")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  val adminEmailsState: StateFlow<UiState<List<AdminEmail>>> =
    if (isAdminUser) {
      repository.observeAdminEmails().toUiStateFlow(errorFallback = "تعذر تحميل قائمة المشرفين")
    } else {
      MutableStateFlow(UiState.Success(emptyList()))
    }

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarEvents = _snackbarEvents.asSharedFlow()

  private val alertedNotificationIds = mutableSetOf<String>()
  private var initialNotificationsLoaded = false

  init {
    viewModelScope.launch(Dispatchers.IO) {
      profileCache.setCachedAdmin(currentUserId, isAdminUser)
      val cachedForUid = initialCachedRegistration ?: profileCache.getForUid(currentUserId)
      val lastSaved = initialLastSavedRegistration ?: profileCache.getLastSaved()
      _cachedRegistration.value = cachedForUid
      _lastSavedRegistration.value = lastSaved
      val savedSpinMs = profileCache.getSpinTimestamp(currentUserId)
      if (savedSpinMs > 0L && _optimisticSpinAtMs.value < savedSpinMs) {
        _optimisticSpinAtMs.value = savedSpinMs
      }
      if (initialFavorites.isEmpty()) {
        val loadedFavs = favoritesCache.load(currentUserId)
        if (loadedFavs.isNotEmpty()) _favoriteItemIds.value = loadedFavs
      }
      _menuLayoutMode.value = favoritesCache.loadMenuLayoutMode(currentUserId)

      var effectiveCached = cachedForUid
      if (!isAdminUser) {
        val serverExists = repository.isUserDocumentPresentOnServer(currentUserId)
        if (serverExists == false) {
          _optimisticSpinAtMs.value = 0L
          effectiveCached = profileCache.resetRemoteAccountState(currentUserId)
          _cachedRegistration.value = effectiveCached
          _lastSavedRegistration.value = effectiveCached ?: lastSaved
        }
      }

      repository.ensureUserAndCouponInitialized(
        fullName = effectiveCached?.fullName ?: defaultDisplayName,
        phone = effectiveCached?.phone ?: defaultPhone,
        email = userEmail,
        shopName = effectiveCached?.shopName.orEmpty(),
        floor = effectiveCached?.floor.orEmpty(),
        customFieldValues = effectiveCached?.customFieldValues ?: emptyMap(),
        avatarImageUrl = effectiveCached?.avatarImageUrl.orEmpty(),
      )
      delay(2500L)
      CafeNotificationHelper.scheduleBackgroundSync(appContext)
      if (isAdminUser) {
        repository.seedDefaultCafeDataIfEmpty()
      }
    }
    viewModelScope.launch(Dispatchers.Default) {
      delay(2500L)
      val initialKeys =
        buildList {
          add(initialCafeConfig.bannerImageKey)
          add(initialCafeConfig.signatureImageKey)
          add(initialCafeConfig.startHeroImageKey)
          initialCafeConfig.promoAds.forEach { if (it.active) add(it.imageUrl) }
          initialCafeConfig.menuCategories.forEach { if (it.active) add(it.imageUrl) }
          initialMenuItems.take(10).forEach { add(it.imageUrl) }
        }
      if (initialKeys.isNotEmpty()) {
        com.example.ui.components.DataUriByteCache.prewarmDataUris(initialKeys)
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      var lastSavedConfig = initialCafeConfig
      cafeConfig.collect { cfg ->
        if (cfg != lastSavedConfig) {
          lastSavedConfig = cfg
          configCache.save(cfg)
          launch(Dispatchers.Default) {
            val cfgKeys =
              buildList {
                add(cfg.bannerImageKey)
                add(cfg.signatureImageKey)
                add(cfg.startHeroImageKey)
                cfg.promoAds.forEach { add(it.imageUrl) }
                cfg.menuCategories.forEach { add(it.imageUrl) }
              }
            com.example.ui.components.DataUriByteCache.prewarmDataUris(cfgKeys)
          }
        }
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      var lastSavedMenu = initialMenuItems
      menuItemsState.collect { state ->
        if (state is UiState.Success && state.data != lastSavedMenu) {
          lastSavedMenu = state.data
          menuCache.save(state.data)
          launch(Dispatchers.Default) {
            com.example.ui.components.DataUriByteCache.prewarmDataUris(
              state.data.map { it.imageUrl }
            )
          }
        }
      }
    }
    if (!isAdminUser) {
      viewModelScope.launch {
        remoteUserProfileState.collect { state ->
          if (state is UiState.Success) {
            val remote = state.data
            if (remote?.lastSpinAt != null) {
              val spinRenewedJustNow =
                withContext(Dispatchers.IO) {
                  SpinWheelNotificationScheduler.syncSchedule(
                    context = appContext,
                    userId = currentUserId,
                    lastSpinAt = remote.lastSpinAt,
                  )
                }
              if (spinRenewedJustNow) {
                repository.recordSpinReadyNotification(currentUserId)
              }
            }
            if (remote != null && remote.isRegistrationComplete()) {
              if (!_isClaimingWheel.value &&
                remote.lastSpinAt == null &&
                remote.spinCount == 0L &&
                _optimisticSpinAtMs.value > 0L
              ) {
                _optimisticSpinAtMs.value = 0L
                withContext(Dispatchers.IO) {
                  profileCache.saveSpinTimestamp(currentUserId, 0L)
                }
              }
              val saved = withContext(Dispatchers.IO) { profileCache.save(remote) }
              if (saved != null) {
                _cachedRegistration.value = saved
                _lastSavedRegistration.value = saved
              }
            } else if (remote == null) {
              val serverExists =
                withContext(Dispatchers.IO) {
                  repository.isUserDocumentPresentOnServer(currentUserId)
                }
              if (serverExists == false) {
                _optimisticSpinAtMs.value = 0L
                val resetCached =
                  withContext(Dispatchers.IO) {
                    profileCache.resetRemoteAccountState(currentUserId)
                  }
                _cachedRegistration.value = resetCached
                if (resetCached != null) {
                  _lastSavedRegistration.value = resetCached
                }
                if (resetCached != null &&
                  resetCached.isComplete() &&
                  !isRecreatingMissingRemoteProfile
                ) {
                  isRecreatingMissingRemoteProfile = true
                  try {
                    repository.ensureUserAndCouponInitialized(
                      fullName = resetCached.fullName,
                      phone = resetCached.phone,
                      email = userEmail,
                      shopName = resetCached.shopName,
                      floor = resetCached.floor,
                      customFieldValues = resetCached.customFieldValues,
                      avatarImageUrl = resetCached.avatarImageUrl,
                    )
                  } finally {
                    isRecreatingMissingRemoteProfile = false
                  }
                }
              }
            } else {
              val cached = _cachedRegistration.value
              if (!isRecreatingMissingRemoteProfile &&
                cached != null &&
                CustomerProfileResolver.needsRemoteSync(remote, cached)
              ) {
                isRecreatingMissingRemoteProfile = true
                try {
                  repository.updateCustomerProfile(
                    fullName = cached.fullName,
                    phone = cached.phone,
                    shopName = cached.shopName,
                    floor = cached.floor,
                    email = userEmail,
                    customFieldValues = cached.customFieldValues,
                  )
                } finally {
                  isRecreatingMissingRemoteProfile = false
                }
              }
            }
          }
        }
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      delay(2800L)
      CafeFcmManager.syncFcmRegistration(
        repository = repository,
        isAdminUser = isAdminUser,
      )
    }

    // Watch incoming unread notifications to trigger real local Android system alerts
    viewModelScope.launch {
      customerNotificationsState.collect { state ->
        if (state is UiState.Success) {
          if (!initialNotificationsLoaded) {
            val initIds = state.data.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }
            alertedNotificationIds.addAll(initIds)
            if (initIds.isNotEmpty()) {
              withContext(Dispatchers.IO) {
                CafeNotificationHelper.markNotifsAlerted(appContext, currentUserId, initIds)
              }
            }
            initialNotificationsLoaded = true
          } else {
            val freshAlerts =
              state.data.filter {
                !it.read &&
                  it.id.isNotBlank() &&
                  it.id !in alertedNotificationIds
              }
            if (freshAlerts.isNotEmpty()) {
              val toNotify =
                withContext(Dispatchers.IO) {
                  val unalerted =
                    freshAlerts.filter {
                      !CafeNotificationHelper.wasNotifAlerted(appContext, currentUserId, it.id)
                    }
                  val ids = freshAlerts.map { it.id }
                  CafeNotificationHelper.markNotifsAlerted(appContext, currentUserId, ids)
                  unalerted
                }
              freshAlerts.forEach { alertedNotificationIds.add(it.id) }
              toNotify.forEach { notif ->
                CafeNotificationHelper.postLocalAlert(
                  context = appContext,
                  notificationId = notif.id.hashCode(),
                  title = notif.title,
                  body = notif.body,
                  isAdminAlert = false,
                  orderId = notif.orderId,
                )
              }
            }
          }
        }
      }
    }

    if (isAdminUser) {
      viewModelScope.launch {
        var adminInitDone = false
        adminNotificationsState.collect { state ->
          if (state is UiState.Success) {
            if (!adminInitDone) {
              val initIds =
                state.data
                  .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                  .mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }
              alertedNotificationIds.addAll(initIds)
              if (initIds.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                  CafeNotificationHelper.markNotifsAlerted(appContext, currentUserId, initIds)
                }
              }
              adminInitDone = true
            } else {
              val freshAlerts =
                state.data.filter {
                  !it.read &&
                    it.id.isNotBlank() &&
                    it.id !in alertedNotificationIds
                }
              if (freshAlerts.isNotEmpty()) {
                val toNotify =
                  withContext(Dispatchers.IO) {
                    val unalerted =
                      freshAlerts.filter {
                        !CafeNotificationHelper.wasNotifAlerted(appContext, currentUserId, it.id)
                      }
                    val ids = freshAlerts.map { it.id }
                    CafeNotificationHelper.markNotifsAlerted(appContext, currentUserId, ids)
                    unalerted
                  }
                freshAlerts.forEach { alertedNotificationIds.add(it.id) }
                toNotify.forEach { notif ->
                  CafeNotificationHelper.postLocalAlert(
                    context = appContext,
                    notificationId = notif.id.hashCode(),
                    title = notif.title,
                    body = notif.body,
                    isAdminAlert = true,
                    orderId = notif.orderId,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  private val _isSavingProfile = MutableStateFlow(false)
  val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

  fun updateProfile(
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    onDone: () -> Unit = {},
  ) {
    updateProfileWithFields(
      fullName = fullName,
      phone = phone,
      shopName = shopName,
      floor = floor,
      customFieldValues = null,
      onDone = onDone,
    )
  }

  fun updateProfileWithFields(
    fullName: String,
    phone: String,
    shopName: String,
    floor: String,
    customFieldValues: Map<String, String>?,
    onDone: () -> Unit = {},
  ) {
    if (_isSavingProfile.value) return
    val existingFields =
      (userProfileState.value as? UiState.Success)?.data?.customFieldValues ?: emptyMap()
    val mergedFields = customFieldValues ?: existingFields
    viewModelScope.launch {
      _isSavingProfile.value = true
      try {
        val savedLocal =
          withContext(Dispatchers.IO) {
            profileCache.save(currentUserId, fullName, phone, shopName, floor, mergedFields)
          }
        if (savedLocal != null) {
          _cachedRegistration.value = savedLocal
          _lastSavedRegistration.value = savedLocal
        }
        val res =
          repository.updateCustomerProfile(
            fullName = fullName,
            phone = phone,
            shopName = shopName,
            floor = floor,
            email = userEmail,
            customFieldValues = mergedFields,
          )
        if (res.isSuccess) {
          _snackbarEvents.tryEmit("تم حفظ البيانات بنجاح")
          onDone()
        } else {
          _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حفظ البيانات")
        }
      } finally {
        _isSavingProfile.value = false
      }
    }
  }

  fun selectTrackedOrder(orderId: String?) {
    _trackedOrderId.value = orderId
  }

  fun toggleFavorite(menuItemId: String) {
    val updated = FavoriteDrinksStore.toggle(_favoriteItemIds.value, menuItemId)
    _favoriteItemIds.value = updated
    viewModelScope.launch(Dispatchers.IO) {
      favoritesCache.save(currentUserId, updated)
    }
  }

  fun setMenuLayoutMode(mode: MenuLayoutMode) {
    if (_menuLayoutMode.value == mode) return
    _menuLayoutMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
      favoritesCache.saveMenuLayoutMode(currentUserId, mode)
    }
  }

  private val _cancellingOrderIds = MutableStateFlow<Set<String>>(emptySet())
  val cancellingOrderIds: StateFlow<Set<String>> = _cancellingOrderIds.asStateFlow()

  fun cancelOrder(orderId: String) {
    if (orderId.isBlank() || orderId in _cancellingOrderIds.value) return
    viewModelScope.launch {
      _cancellingOrderIds.value = _cancellingOrderIds.value + orderId
      try {
        val res = repository.cancelPendingOrder(orderId)
        res.fold(
          onSuccess = { restore ->
            val msg =
              when {
                restore?.didRestoreAny == true -> {
                  val parts = buildList {
                    if (restore.restoredWheelDiscountPercent > 0L) {
                      add("حسم ${restore.restoredWheelDiscountPercent}%")
                    }
                    if (restore.restoredReferralDiscountPercent > 0L) {
                      add("حسم الدعوة ${restore.restoredReferralDiscountPercent}%")
                    }
                    if (restore.restoredWheelFreeDrink || restore.restoreLoyaltyFreeDrink) {
                      add("المشروب المجاني")
                    }
                  }
                  "تم إلغاء الطلب وإعادة ${parts.joinToString(" و ")} إلى حسابك للاستخدام ضمن مدة صلاحيته"
                }
                (restore?.expiredWheelDiscountPercent ?: 0L) > 0L ->
                  "تم إلغاء الطلب (انتهت مدة صلاحية الحسم السابق)"
                else -> "تم إلغاء الطلب"
              }
            _snackbarEvents.tryEmit(msg)
          },
          onFailure = { error ->
            _snackbarEvents.tryEmit(error.message ?: "تعذر إلغاء الطلب")
          },
        )
      } finally {
        _cancellingOrderIds.value = _cancellingOrderIds.value - orderId
      }
    }
  }

  private val _isClaimingWheel = MutableStateFlow(false)
  val isClaimingWheel: StateFlow<Boolean> = _isClaimingWheel.asStateFlow()

  fun claimWheelPrize(prize: WheelPrize) {
    if (_isClaimingWheel.value) return
    val profile = (userProfileState.value as? UiState.Success)?.data ?: return
    if (!CafeFormatters.isSpinAvailable(profile.lastSpinAt)) {
      val remaining =
        CafeFormatters.formatRemainingDurationAr(
          CafeFormatters.remainingSpinCooldownMs(profile.lastSpinAt)
        )
      _snackbarEvents.tryEmit("يحق لك لف الدولاب مرة واحدة كل 24 ساعة. متبقي: $remaining")
      return
    }
    viewModelScope.launch {
      _isClaimingWheel.value = true
      val previousSpinMs = profile.lastSpinAt?.toDate()?.time ?: 0L
      val attemptSpinMs = System.currentTimeMillis()
      _optimisticSpinAtMs.value = attemptSpinMs
      withContext(Dispatchers.IO) {
        profileCache.saveSpinTimestamp(currentUserId, attemptSpinMs)
      }
      try {
        val res = repository.claimWheelReward(profile, prize)
        res.fold(
          onSuccess = { updatedProfile ->
            val savedSpinAt = updatedProfile.lastSpinAt ?: Timestamp(Date(attemptSpinMs))
            _optimisticSpinAtMs.value = savedSpinAt.toDate().time
            withContext(Dispatchers.IO) {
              profileCache.saveSpinTimestamp(currentUserId, savedSpinAt.toDate().time)
              profileCache.save(updatedProfile)?.let { savedReg ->
                _cachedRegistration.value = savedReg
                _lastSavedRegistration.value = savedReg
              }
              SpinWheelNotificationScheduler.syncSchedule(
                context = appContext,
                userId = currentUserId,
                lastSpinAt = savedSpinAt,
              )
            }
            val msg =
              when (prize.type) {
                "FREE_DRINK" -> "ربحت مشروباً مجانياً!"
                "DISCOUNT" -> "ربحت حسم ${prize.value}% على طلبك التالي (صالح لمدة 24 ساعة)!"
                else -> "حظاً أوفر في المرة القادمة!"
              }
            _snackbarEvents.tryEmit(msg)
          },
          onFailure = { error ->
            if (error is SpinCooldownActiveException) {
              val serverSpinMs = error.lastSpinAt?.toDate()?.time ?: attemptSpinMs
              _optimisticSpinAtMs.value = serverSpinMs
              withContext(Dispatchers.IO) {
                profileCache.saveSpinTimestamp(currentUserId, serverSpinMs)
              }
            } else {
              _optimisticSpinAtMs.value = previousSpinMs
              withContext(Dispatchers.IO) {
                profileCache.saveSpinTimestamp(currentUserId, previousSpinMs)
              }
            }
            _snackbarEvents.tryEmit(error.message ?: "تعذر لف الدولاب")
          },
        )
      } finally {
        _isClaimingWheel.value = false
      }
    }
  }

  fun sendCustomerMessage(text: String, onDone: () -> Unit = {}) {
    val profile = (userProfileState.value as? UiState.Success)?.data
    viewModelScope.launch {
      val res = repository.sendCustomerMessage(profile, defaultDisplayName, text)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم إرسال رسالتك للإدارة")
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر إرسال الرسالة")
      }
    }
  }

  fun replyToCustomerMessage(message: CustomerMessage, replyText: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      val res = repository.replyToCustomerMessage(message, replyText)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم إرسال الرد للزبون")
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر إرسال الرد")
      }
    }
  }

  fun markCustomerMessageRead(messageId: String) {
    viewModelScope.launch { repository.markCustomerMessageRead(messageId) }
  }

  fun markCustomerRepliesRead() {
    val messages = (customerMessagesState.value as? UiState.Success)?.data ?: return
    if (messages.none { it.adminReply.isNotBlank() && !it.readByCustomer }) return
    viewModelScope.launch { repository.markCustomerRepliesRead(messages) }
  }

  private val _isRedeemingReferral = MutableStateFlow(false)
  val isRedeemingReferral: StateFlow<Boolean> = _isRedeemingReferral.asStateFlow()

  fun redeemReferralCode(rawCode: String, onSuccess: () -> Unit = {}) {
    if (_isRedeemingReferral.value) return
    viewModelScope.launch {
      _isRedeemingReferral.value = true
      try {
        val res = repository.redeemReferralCode(rawCode)
        res.fold(
          onSuccess = { outcome ->
            val updatedCache =
              withContext(Dispatchers.IO) {
                profileCache.markReferredBy(
                  userId = currentUserId,
                  referralCodeUsed = outcome.normalizedCode,
                  referrerUserId = outcome.referrerUserId,
                  grantedReferralDiscountPercent = outcome.grantedDiscountPercent,
                )
              }
            if (updatedCache != null) {
              _cachedRegistration.value = updatedCache
              _lastSavedRegistration.value = updatedCache
            }
            _snackbarEvents.tryEmit(outcome.message)
            onSuccess()
          },
          onFailure = { error ->
            _snackbarEvents.tryEmit(error.message ?: "تعذر تفعيل كود الدعوة")
          },
        )
      } finally {
        _isRedeemingReferral.value = false
      }
    }
  }

  fun markNotificationRead(id: String) {
    viewModelScope.launch { repository.markNotificationRead(id) }
  }

  fun markAllAdminNotificationsRead(notifications: List<CafeNotification>) {
    viewModelScope.launch {
      val res = repository.markAllAdminNotificationsRead(notifications)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم تحديد جميع الإشعارات كمقروءة")
      }
    }
  }

  fun deleteAdminNotification(notificationId: String) {
    if (notificationId.isBlank()) return
    viewModelScope.launch {
      val res = repository.deleteNotification(notificationId)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم مسح الإشعار")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر مسح الإشعار")
      }
    }
  }

  fun clearAllAdminNotifications(notifications: List<CafeNotification>) {
    val ids = notifications.map { it.id }.filter { it.isNotBlank() }
    if (ids.isEmpty()) return
    viewModelScope.launch {
      val res = repository.deleteNotifications(ids)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم مسح جميع الإشعارات")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر مسح الإشعارات")
      }
    }
  }

  fun updateCustomerAvatar(avatarImageUrl: String) {
    viewModelScope.launch {
      val updatedLocal =
        withContext(Dispatchers.IO) {
          profileCache.updateAvatar(currentUserId, avatarImageUrl)
        }
      if (updatedLocal != null) {
        _cachedRegistration.value = updatedLocal
        _lastSavedRegistration.value = updatedLocal
      }
      val res = repository.updateCustomerAvatar(avatarImageUrl)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit(
          if (avatarImageUrl.isBlank()) "تمت إزالة الصورة الشخصية"
          else "تم تحديث الصورة الشخصية بنجاح"
        )
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حفظ الصورة الشخصية")
      }
    }
  }

  suspend fun shouldAutoPromptNotificationsOnLogin(): Boolean =
    withContext(Dispatchers.IO) {
      val alreadyPrompted = notificationsCache.hasPromptedNotificationsOnLogin(currentUserId)
      if (!alreadyPrompted) {
        notificationsCache.markPromptedNotificationsOnLogin(currentUserId)
      }
      !alreadyPrompted
    }

  fun resyncFcmRegistration() {
    viewModelScope.launch(Dispatchers.IO) {
      CafeNotificationHelper.ensureChannels(appContext)
      CafeNotificationHelper.scheduleBackgroundSync(appContext)
      CafeNotificationHelper.startAdminListenerServiceIfEligible(appContext, isAdminUser)
      CafeFcmManager.syncFcmRegistration(
        repository = repository,
        isAdminUser = isAdminUser,
      )
    }
  }

  // --- ADMIN ACTIONS ---

  fun updateOrderStatus(
    order: CafeOrder,
    newStatus: OrderStatus,
    statusNote: String = "",
    paymentStatus: PaymentStatus? = null,
  ) {
    viewModelScope.launch {
      val res = repository.updateOrderStatus(order, newStatus, statusNote, paymentStatus)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم تحديث حالة الطلب إلى: ${newStatus.label}")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تحديث حالة الطلب")
      }
    }
  }

  fun settleBalance(customer: UserProfile, amountPaid: Double) {
    viewModelScope.launch {
      val res = repository.settleCustomerBalance(customer, amountPaid, cafeConfig.value.currencyLabel)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم تحديث رصيد ${customer.fullName}")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تسوية الحساب")
      }
    }
  }

  fun addCustomerDues(customer: UserProfile, amount: Double) {
    viewModelScope.launch {
      val res = repository.addCustomerDues(customer, amount)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم تسجيل المستحقات على ${customer.fullName}")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تسجيل المستحقات")
      }
    }
  }

  private val _isResettingCustomers = MutableStateFlow(false)
  val isResettingCustomers: StateFlow<Boolean> = _isResettingCustomers.asStateFlow()

  fun saveCustomerByAdmin(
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
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      val res =
        repository.saveCustomerByAdmin(
          existingUserId = existingUserId,
          fullName = fullName,
          phone = phone,
          shopName = shopName,
          floor = floor,
          email = email,
          avatarImageUrl = avatarImageUrl,
          outstandingDues = outstandingDues,
          balance = balance,
          accountStatus = accountStatus,
          activeDiscountPercent = activeDiscountPercent,
          freeDrinkCredits = freeDrinkCredits,
          totalOrders = totalOrders,
          completedOrders = completedOrders,
        )
      if (res.isSuccess) {
        _snackbarEvents.tryEmit(
          if (existingUserId.isNullOrBlank()) "تمت إضافة الزبون بنجاح"
          else "تم تحديث بيانات الزبون بنجاح"
        )
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حفظ بيانات الزبون")
      }
    }
  }

  fun resetCustomersBulk(
    options: CustomerResetOptions,
    onDone: () -> Unit = {},
  ) {
    if (_isResettingCustomers.value || !options.hasAnySelection()) return
    viewModelScope.launch {
      _isResettingCustomers.value = true
      try {
        val res = repository.resetCustomersBulk(options)
        if (res.isSuccess) {
          val summary = res.getOrNull()
          _snackbarEvents.tryEmit(summary?.toArabicSummary() ?: "تم التصفير بنجاح")
          onDone()
        } else {
          _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تصفير البيانات")
        }
      } finally {
        _isResettingCustomers.value = false
      }
    }
  }

  fun deleteCustomerByAdmin(customer: UserProfile) {
    viewModelScope.launch {
      val res = repository.deleteCustomerByAdmin(customer.userId)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم حذف الزبون ${customer.fullName}")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حذف الزبون")
      }
    }
  }

  fun saveMenuItem(
    existingId: String?,
    name: String,
    description: String,
    category: String,
    price: Double,
    imageUrl: String,
    available: Boolean,
    featured: Boolean,
    sortOrder: Long,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      val res =
        repository.saveMenuItem(
          existingId = existingId,
          name = name,
          description = description,
          category = category,
          price = price,
          imageUrl = imageUrl,
          available = available,
          featured = featured,
          sortOrder = sortOrder,
        )
      if (res.isSuccess) {
        val cleanCat = category.trim()
        val currentConfig = cafeConfig.value
        val existingCats =
          currentConfig.menuCategories.ifEmpty { CafeConfig.defaultMenuCategories() }
        if (
          cleanCat.isNotEmpty() &&
            existingCats.size < 25 &&
            existingCats.none { it.name.trim().equals(cleanCat, ignoreCase = true) }
        ) {
          val nextOrder = (existingCats.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
          val newCat =
            MenuCategory(
              id = "cat_${System.currentTimeMillis()}",
              name = cleanCat.take(40),
              active = true,
              customizationMode = DrinkCustomizationLogic.modeForCategory(cleanCat).name,
              sortOrder = nextOrder,
            )
          repository.updateCafeConfig(
            currentConfig.copy(menuCategories = existingCats + newCat)
          )
        }
        _snackbarEvents.tryEmit("تم حفظ الصنف")
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حفظ الصنف")
      }
    }
  }

  fun deleteMenuItem(itemId: String) {
    viewModelScope.launch {
      val res = repository.deleteMenuItem(itemId)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم حذف الصنف")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر حذف الصنف")
      }
    }
  }

  fun saveMenuCategories(
    updatedCategories: List<MenuCategory>,
    renamedFrom: String? = null,
    renamedTo: String? = null,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      val updatedConfig = cafeConfig.value.copy(menuCategories = updatedCategories)
      val configRes = repository.updateCafeConfig(updatedConfig)
      if (configRes.isFailure) {
        _snackbarEvents.tryEmit(configRes.exceptionOrNull()?.message ?: "تعذر حفظ التصنيفات")
        return@launch
      }
      if (
        !renamedFrom.isNullOrBlank() &&
          !renamedTo.isNullOrBlank() &&
          renamedFrom.trim() != renamedTo.trim()
      ) {
        val renameRes = repository.renameCategoryAcrossMenuItems(renamedFrom, renamedTo)
        val count = renameRes.getOrNull() ?: 0
        if (count > 0) {
          _snackbarEvents.tryEmit("تم تحديث التصنيف ونقل $count صنف بنجاح")
        } else {
          _snackbarEvents.tryEmit("تم تحديث تصنيفات القائمة بنجاح")
        }
      } else {
        _snackbarEvents.tryEmit("تم تحديث تصنيفات القائمة بنجاح")
      }
      onDone()
    }
  }

  fun updateCafeConfig(updated: CafeConfig) {
    viewModelScope.launch {
      val res = repository.updateCafeConfig(updated)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم تحديث إعدادات المقهى مباشرة!")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تحديث الإعدادات")
      }
    }
  }

  fun toggleCustomerCouponVisibility(userId: String, visible: Boolean) {
    viewModelScope.launch {
      val res = repository.toggleCustomerCouponVisibility(userId, visible)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit(if (visible) "تم إظهار الكوبون للزبون" else "تم إخفاء الكوبون عن الزبون")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر تعديل حالة الكوبون")
      }
    }
  }

  fun sendCustomNotification(recipientId: String, title: String, body: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      val res = repository.sendCustomNotification(recipientId, title, body)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تم إرسال الإشعار!")
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر إرسال الإشعار")
      }
    }
  }

  fun addAdminEmail(rawEmail: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      val res = repository.addAdminEmail(rawEmail)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تمت إضافة المشرف بنجاح")
        onDone()
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر إضافة البريد")
      }
    }
  }

  fun removeAdminEmail(email: String) {
    viewModelScope.launch {
      val res = repository.removeAdminEmail(email)
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("تمت إزالة المشرف $email")
      } else {
        _snackbarEvents.tryEmit(res.exceptionOrNull()?.message ?: "تعذر إزالة المشرف")
      }
    }
  }
}
