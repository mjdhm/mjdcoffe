package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.AdminEmailLogic
import com.example.data.AdminNavState
import com.example.data.CachedCustomerRegistration
import com.example.data.CafeConfig
import com.example.data.CafeRepository
import com.example.data.CustomerMessagesLogic
import com.example.data.CustomerNavState
import com.example.data.CustomerProfileCache
import com.example.data.CustomerTab
import com.example.data.FavoriteDrinksCache
import com.example.data.MenuItem
import com.example.data.MenuLayoutMode
import com.example.data.NavHistoryStack
import com.example.data.NotificationType
import com.example.data.PromoAppPage
import com.example.data.PromoBannerAd
import com.example.data.PromoLinkType
import com.example.data.UiState
import com.example.notifications.CafeNotificationHelper
import com.example.notifications.NotificationHealthStatus
import com.example.ui.CafeViewModel
import com.example.ui.CartViewModel
import com.example.ui.screens.AboutAppDialog
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminNotificationsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartOrderContent
import com.example.ui.screens.CustomerFloatingMessageFab
import com.example.ui.screens.CustomerMenuScreen
import com.example.ui.screens.CustomerMessagesSheet
import com.example.ui.screens.CustomerOrdersScreen
import com.example.ui.screens.CustomerRegistrationScreen
import com.example.ui.screens.LoyaltyAndWheelScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrderStatusTrackerScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.findActivity
import com.example.ui.screens.openAppNotificationSettings
import com.example.ui.theme.CreamSand
import com.example.ui.theme.RoastAndOrderTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
  private var pendingOrderIdDeepLink by mutableStateOf<String?>(null)
  private var pendingAdminAlertDeepLink by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    consumeNotificationIntent(intent)
    lifecycleScope.launch(Dispatchers.Default) {
      CafeNotificationHelper.ensureChannels(this@MainActivity)
    }
    setContent {
      AppNavigation(
        pendingOrderId = pendingOrderIdDeepLink,
        pendingAdminAlert = pendingAdminAlertDeepLink,
        onDeepLinkHandled = {
          pendingOrderIdDeepLink = null
          pendingAdminAlertDeepLink = false
        },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeNotificationIntent(intent)
  }

  private fun consumeNotificationIntent(intent: Intent?) {
    val orderId = intent?.getStringExtra(CafeNotificationHelper.EXTRA_ORDER_ID)
    val isAdminAlert = intent?.getBooleanExtra(CafeNotificationHelper.EXTRA_IS_ADMIN_ALERT, false) == true
    if (!orderId.isNullOrBlank() || isAdminAlert) {
      pendingOrderIdDeepLink = orderId
      pendingAdminAlertDeepLink = isAdminAlert
    }
  }
}

private data class ResolvedUserSessionCache(
  val cachedReg: CachedCustomerRegistration?,
  val lastSaved: CachedCustomerRegistration?,
  val isCachedAdmin: Boolean,
  val favorites: Set<String>,
  val layoutMode: MenuLayoutMode,
)

@Composable
fun AppNavigation(
  auth: FirebaseAuth? = null,
  pendingOrderId: String? = null,
  pendingAdminAlert: Boolean = false,
  onDeepLinkHandled: () -> Unit = {},
) {
  val context = LocalContext.current
  val startup by
    produceState<PrewarmedStartup?>(initialValue = null, key1 = auth) {
      value = RoastAndOrderApp.awaitStartup(context, auth)
    }

  val snapshot = startup
  if (snapshot == null) {
    Box(modifier = Modifier.fillMaxSize().background(CreamSand))
    return
  }

  val activeAuth = snapshot.auth
  val activeDb = snapshot.db
  val appNavScope = rememberCoroutineScope()
  val currentUser by
    activeAuth.authStateFlow().collectAsStateWithLifecycle(initialValue = snapshot.initialUser)
  val user = currentUser
  var isSigningOut by remember { mutableStateOf(false) }
  var authSessionNonce by remember { mutableIntStateOf(0) }

  LaunchedEffect(user?.uid) {
    if (user == null) {
      isSigningOut = false
    }
  }

  val initiateSignOut: () -> Unit = remember(context, appNavScope) {
    {
      if (!isSigningOut) {
        isSigningOut = true
        CafeNotificationHelper.stopAdminListenerService(context)
        appNavScope.launch {
          delay(90L)
          authSessionNonce += 1
          signOutUser(context, appNavScope) {
            isSigningOut = false
          }
        }
      }
    }
  }

  if (user == null) {
    LaunchedEffect(Unit) {
      CafeNotificationHelper.stopAdminListenerService(context)
    }
    val publicRepo = remember(activeDb, activeAuth) { CafeRepository(db = activeDb, auth = activeAuth) }
    val livePublicConfig by
      publicRepo.observePublicCafeConfig().collectAsStateWithLifecycle(initialValue = snapshot.cachedConfig)
    LaunchedEffect(livePublicConfig) {
      if (livePublicConfig != snapshot.cachedConfig) {
        withContext(Dispatchers.IO) { snapshot.configCache.save(livePublicConfig) }
      }
    }
    RoastAndOrderTheme(cafeConfig = livePublicConfig) {
      AuthScreen(
        cafeConfig = livePublicConfig,
        onAuthSuccess = {},
      )
    }
  } else if (isSigningOut) {
    RoastAndOrderTheme(cafeConfig = snapshot.cachedConfig) {
      Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
    }
  } else {
    val isColdStartSameUser = authSessionNonce == 0 && user.uid == snapshot.initialUser?.uid
    val resolvedSession by
      produceState<ResolvedUserSessionCache?>(
        initialValue =
          if (isColdStartSameUser) {
            ResolvedUserSessionCache(
              cachedReg = snapshot.cachedForUid?.takeIf { it.userId == user.uid },
              lastSaved = snapshot.lastSavedRegistration,
              isCachedAdmin = snapshot.initialCachedAdmin,
              favorites = snapshot.initialFavorites,
              layoutMode = snapshot.initialMenuLayoutMode,
            )
          } else {
            null
          },
        key1 = user.uid,
        key2 = authSessionNonce,
      ) {
        if (!isColdStartSameUser) {
          value =
            withContext(Dispatchers.IO) {
              val profCache = CustomerProfileCache(context)
              val favCache = FavoriteDrinksCache(context)
              ResolvedUserSessionCache(
                cachedReg = profCache.getForUid(user.uid),
                lastSaved = profCache.getLastSaved(),
                isCachedAdmin = profCache.isCachedAdmin(user.uid),
                favorites = favCache.load(user.uid),
                layoutMode = favCache.loadMenuLayoutMode(user.uid),
              )
            }
        }
      }

    val loadedSession = resolvedSession
    if (loadedSession == null) {
      RoastAndOrderTheme(cafeConfig = snapshot.cachedConfig) {
        Box(
          modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      }
    } else {
      key(user.uid, authSessionNonce) {
        AuthenticatedCafeApp(
          user = user,
          sessionNonce = authSessionNonce,
          firestore = activeDb,
          firebaseAuth = activeAuth,
          initialCafeConfig = snapshot.cachedConfig,
          initialMenuItems = snapshot.cachedMenuItems,
          initialCachedRegistration = loadedSession.cachedReg,
          initialLastSavedRegistration = loadedSession.lastSaved,
          initialCachedAdmin = loadedSession.isCachedAdmin,
          initialFavorites = loadedSession.favorites,
          initialMenuLayoutMode = loadedSession.layoutMode,
          pendingOrderId = pendingOrderId,
          pendingAdminAlert = pendingAdminAlert,
          onDeepLinkHandled = onDeepLinkHandled,
          onSignOut = initiateSignOut,
        )
      }
    }
  }
}

@Composable
private fun AuthenticatedCafeApp(
  user: FirebaseUser,
  sessionNonce: Int,
  firestore: FirebaseFirestore,
  firebaseAuth: FirebaseAuth,
  initialCafeConfig: CafeConfig,
  initialMenuItems: List<MenuItem>,
  initialCachedRegistration: CachedCustomerRegistration?,
  initialLastSavedRegistration: CachedCustomerRegistration?,
  initialCachedAdmin: Boolean,
  initialFavorites: Set<String>,
  initialMenuLayoutMode: MenuLayoutMode,
  pendingOrderId: String?,
  pendingAdminAlert: Boolean,
  onDeepLinkHandled: () -> Unit,
  onSignOut: () -> Unit,
) {
  val sharedRepository = remember(user.uid, sessionNonce, firestore, firebaseAuth) {
    CafeRepository(db = firestore, auth = firebaseAuth)
  }
  val isPrimaryAdmin =
    user.isEmailVerified && AdminEmailLogic.isProtectedPrimary(user.email.orEmpty())
  val isListedAdmin by
    remember(user.uid, sessionNonce, user.email, user.isEmailVerified, isPrimaryAdmin) {
      if (user.isEmailVerified && !isPrimaryAdmin && !user.email.isNullOrBlank()) {
        sharedRepository.observeIsEmailAdmin(user.email.orEmpty())
      } else {
        flowOf(isPrimaryAdmin)
      }
    }.collectAsStateWithLifecycle(initialValue = isPrimaryAdmin || initialCachedAdmin)

  val isAdmin = user.isEmailVerified && (isPrimaryAdmin || isListedAdmin)

  key(user.uid, sessionNonce, isAdmin) {
    AuthenticatedCafeShell(
      user = user,
      sessionNonce = sessionNonce,
      sharedRepository = sharedRepository,
      isAdmin = isAdmin,
      initialCafeConfig = initialCafeConfig,
      initialMenuItems = initialMenuItems,
      initialCachedRegistration = initialCachedRegistration,
      initialLastSavedRegistration = initialLastSavedRegistration,
      initialFavorites = initialFavorites,
      initialMenuLayoutMode = initialMenuLayoutMode,
      pendingOrderId = pendingOrderId,
      pendingAdminAlert = pendingAdminAlert,
      onDeepLinkHandled = onDeepLinkHandled,
      onSignOut = onSignOut,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedCafeShell(
  user: FirebaseUser,
  sessionNonce: Int,
  sharedRepository: CafeRepository,
  isAdmin: Boolean,
  initialCafeConfig: CafeConfig,
  initialMenuItems: List<MenuItem>,
  initialCachedRegistration: CachedCustomerRegistration?,
  initialLastSavedRegistration: CachedCustomerRegistration?,
  initialFavorites: Set<String>,
  initialMenuLayoutMode: MenuLayoutMode,
  pendingOrderId: String?,
  pendingAdminAlert: Boolean,
  onDeepLinkHandled: () -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()

  val viewModel: CafeViewModel =
    viewModel(
      key = "${user.uid}_${isAdmin}_$sessionNonce",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            CafeViewModel(
              repository = sharedRepository,
              currentUserId = user.uid,
              userEmail = user.email.orEmpty(),
              defaultDisplayName = user.displayName.orEmpty().ifBlank { "زبون المقهى" },
              defaultPhone = user.phoneNumber.orEmpty(),
              isAdminUser = isAdmin,
              appContext = app,
              initialCafeConfig = initialCafeConfig,
              initialMenuItems = initialMenuItems,
              initialCachedRegistration = initialCachedRegistration,
              initialLastSavedRegistration = initialLastSavedRegistration,
              initialFavorites = initialFavorites,
              initialMenuLayoutMode = initialMenuLayoutMode,
            )
          }
        },
    )

  val cartViewModel: CartViewModel =
    viewModel(
      key = "cart_${user.uid}_$sessionNonce",
      factory =
        viewModelFactory {
          initializer {
            CartViewModel(repository = sharedRepository)
          }
        },
    )

  val cafeConfig by viewModel.cafeConfig.collectAsStateWithLifecycle()
  val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
  val menuItemsState by viewModel.menuItemsState.collectAsStateWithLifecycle()
  val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
  val activeOrderState by viewModel.activeOrderState.collectAsStateWithLifecycle()
  val trackedOrderId by viewModel.trackedOrderId.collectAsStateWithLifecycle()
  val trackedOrderState by viewModel.trackedOrderState.collectAsStateWithLifecycle()
  val loyaltyCouponState by viewModel.loyaltyCouponState.collectAsStateWithLifecycle()
  val customerNotifsState by viewModel.customerNotificationsState.collectAsStateWithLifecycle()
  val allOrdersState by viewModel.allOrdersState.collectAsStateWithLifecycle()
  val allCustomersState by viewModel.allCustomersState.collectAsStateWithLifecycle()
  val allCouponsState by viewModel.allLoyaltyCouponsState.collectAsStateWithLifecycle()
  val adminNotifsState by viewModel.adminNotificationsState.collectAsStateWithLifecycle()
  val customerMessagesState by viewModel.customerMessagesState.collectAsStateWithLifecycle()
  val allMessagesState by viewModel.allCustomerMessagesState.collectAsStateWithLifecycle()
  val adminEmailsState by viewModel.adminEmailsState.collectAsStateWithLifecycle()
  val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
  val isRedeemingReferral by viewModel.isRedeemingReferral.collectAsStateWithLifecycle()
  val isClaimingWheel by viewModel.isClaimingWheel.collectAsStateWithLifecycle()
  val lastSavedRegistration by viewModel.lastSavedRegistration.collectAsStateWithLifecycle()
  val favoriteItemIds by viewModel.favoriteItemIds.collectAsStateWithLifecycle()
  val menuLayoutMode by viewModel.menuLayoutMode.collectAsStateWithLifecycle()
  val popularItemIds by viewModel.popularItemIds.collectAsStateWithLifecycle()
  val isResettingCustomers by viewModel.isResettingCustomers.collectAsStateWithLifecycle()
  val cancellingOrderIds by viewModel.cancellingOrderIds.collectAsStateWithLifecycle()

  val cartItems by cartViewModel.selectedItems.collectAsStateWithLifecycle()
  val cartItemCount by cartViewModel.totalItemCount.collectAsStateWithLifecycle()
  val cartSubtotal by cartViewModel.subtotal.collectAsStateWithLifecycle()
  val specialInstructions by cartViewModel.specialInstructions.collectAsStateWithLifecycle()
  val isConfirmingOrder by cartViewModel.isConfirming.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(viewModel) {
    viewModel.snackbarEvents.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }
  LaunchedEffect(cartViewModel) {
    cartViewModel.orderFeedback.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }

  val userProfile = (userProfileState as? UiState.Success)?.data
  val loyaltyCoupon = (loyaltyCouponState as? UiState.Success)?.data
  val unreadCustomerNotifs =
    remember(customerNotifsState) {
      ((customerNotifsState as? UiState.Success)?.data ?: emptyList()).count { !it.read }
    }
  val unreadAdminNotifs =
    remember(adminNotifsState) {
      ((adminNotifsState as? UiState.Success)?.data ?: emptyList()).count { !it.read }
    }
  val customerMessages = (customerMessagesState as? UiState.Success)?.data ?: emptyList()
  val unreadAdminReplies =
    remember(customerMessages) {
      CustomerMessagesLogic.countUnreadAdminReplies(customerMessages)
    }

  val customerNavStack = remember(user.uid) { NavHistoryStack(CustomerNavState()) }
  var customerNavState by remember(user.uid) { mutableStateOf(customerNavStack.current) }
  val pushCustomerNav: ((CustomerNavState) -> CustomerNavState) -> Unit =
    remember(customerNavStack) {
      { transform -> customerNavState = customerNavStack.push(transform(customerNavState)) }
    }
  val popCustomerNav: () -> Unit =
    remember(customerNavStack) {
      { customerNavStack.pop()?.let { customerNavState = it } }
    }

  val adminNavStack = remember(user.uid) { NavHistoryStack(AdminNavState()) }
  var adminNavState by remember(user.uid) { mutableStateOf(adminNavStack.current) }
  val pushAdminNav: ((AdminNavState) -> AdminNavState) -> Unit =
    remember(adminNavStack) {
      { transform -> adminNavState = adminNavStack.push(transform(adminNavState)) }
    }
  val popAdminNav: () -> Unit =
    remember(adminNavStack) {
      { adminNavStack.pop()?.let { adminNavState = it } }
    }

  var adminFocusedOrderQuery by remember { mutableStateOf("") }
  var adminRequestedNotifPermission by remember { mutableStateOf(false) }

  LaunchedEffect(customerNavState.trackedOrderId) {
    viewModel.selectTrackedOrder(customerNavState.trackedOrderId)
  }

  LaunchedEffect(customerNavState.showMessagesSheet, customerMessages) {
    if (customerNavState.showMessagesSheet && unreadAdminReplies > 0) {
      viewModel.markCustomerRepliesRead()
    }
  }

  var notifStatus by remember(isAdmin) {
    mutableStateOf(
      NotificationHealthStatus(
        hasRuntimePermission = true,
        systemNotificationsEnabled = true,
        channelEnabled = true,
      )
    )
  }

  LaunchedEffect(isAdmin, context) {
    delay(450L)
    notifStatus =
      withContext(Dispatchers.IO) {
        CafeNotificationHelper.getNotificationStatus(context, isAdminUser = isAdmin)
      }
  }

  DisposableEffect(lifecycleOwner, context, isAdmin) {
    var skippedInitialResume = false
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        if (!skippedInitialResume) {
          skippedInitialResume = true
          return@LifecycleEventObserver
        }
        scope.launch(Dispatchers.IO) {
          val updated = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = isAdmin)
          withContext(Dispatchers.Main.immediate) {
            notifStatus = updated
          }
          if (updated.isFullyEnabled) {
            CafeNotificationHelper.scheduleBackgroundSync(context)
            CafeNotificationHelper.startAdminListenerServiceIfEligible(context, isAdminUser = isAdmin)
            viewModel.resyncFcmRegistration()
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      scope.launch(Dispatchers.IO) {
        val updated = CafeNotificationHelper.getNotificationStatus(context, isAdminUser = isAdmin)
        withContext(Dispatchers.Main.immediate) {
          notifStatus = updated
        }
        if (granted) {
          CafeNotificationHelper.scheduleBackgroundSync(context)
          CafeNotificationHelper.startAdminListenerServiceIfEligible(context, isAdminUser = isAdmin)
          viewModel.resyncFcmRegistration()
        }
      }
      if (!granted && adminRequestedNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val activity = context.findActivity()
        val canAskAgain =
          activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
              activity,
              Manifest.permission.POST_NOTIFICATIONS,
            )
        if (!canAskAgain) {
          openAppNotificationSettings(context)
        }
      }
      adminRequestedNotifPermission = false
    }

  LaunchedEffect(user.uid, isAdmin) {
    // Allow MainActivity's initial window sync transaction to settle before launching dialogs or services.
    withFrameNanos { }
    delay(1300L)
    val needsRuntimePrompt =
      withContext(Dispatchers.IO) {
        if (!isAdmin) {
          CafeNotificationHelper.stopAdminListenerService(context)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          !CafeNotificationHelper.hasRuntimeNotificationPermission(context)
      }
    if (needsRuntimePrompt) {
      if (viewModel.shouldAutoPromptNotificationsOnLogin()) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      withContext(Dispatchers.IO) {
        CafeNotificationHelper.startAdminListenerServiceIfEligible(context, isAdminUser = isAdmin)
      }
      delay(900L)
      withContext(Dispatchers.IO) {
        CafeNotificationHelper.scheduleBackgroundSync(context)
      }
      viewModel.resyncFcmRegistration()
    }
  }

  LaunchedEffect(pendingOrderId, pendingAdminAlert, isAdmin) {
    if (isAdmin) {
      if (!pendingOrderId.isNullOrBlank()) {
        adminFocusedOrderQuery = pendingOrderId
        pushAdminNav { AdminNavState(selectedTab = 0, showNotificationsSheet = true) }
        onDeepLinkHandled()
      } else if (pendingAdminAlert) {
        pushAdminNav { it.copy(showNotificationsSheet = true) }
        onDeepLinkHandled()
      }
    } else if (!pendingOrderId.isNullOrBlank()) {
      pushCustomerNav {
        CustomerNavState(
          selectedTab = CustomerTab.ORDERS,
          trackedOrderId = pendingOrderId,
        )
      }
      onDeepLinkHandled()
    }
  }

  fun handlePromoAdClick(ad: PromoBannerAd) {
    when (PromoLinkType.fromRaw(ad.linkType)) {
      PromoLinkType.NONE -> Unit
      PromoLinkType.MENU_ITEM -> {
        if (ad.linkTarget.isNotBlank()) {
          val targetItem =
            (menuItemsState as? UiState.Success)?.data?.firstOrNull { it.id == ad.linkTarget }
          if (targetItem != null && targetItem.available && cafeConfig.open) {
            cartViewModel.addItem(targetItem, 1, "")
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.CART) }
          } else {
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.MENU) }
          }
        }
      }
      PromoLinkType.APP_PAGE -> {
        when (PromoAppPage.fromRaw(ad.linkTarget)) {
          PromoAppPage.MENU ->
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.MENU) }
          PromoAppPage.CART ->
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.CART) }
          PromoAppPage.ORDERS ->
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.ORDERS) }
          PromoAppPage.REWARDS ->
            pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.REWARDS) }
          PromoAppPage.PROFILE ->
            pushCustomerNav {
              it.copy(
                showProfileScreen = true,
                showNotificationsScreen = false,
                showMessagesSheet = false,
                showAboutDialog = false,
              )
            }
          PromoAppPage.MESSAGES ->
            pushCustomerNav {
              it.copy(
                showMessagesSheet = true,
                showProfileScreen = false,
                showNotificationsScreen = false,
                showAboutDialog = false,
              )
            }
        }
      }
      PromoLinkType.EXTERNAL_URL -> {
        val rawUrl = ad.linkTarget.trim()
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (uri != null && (scheme == "https" || scheme == "http")) {
          val opened =
            runCatching {
              context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }.isSuccess
          if (!opened) {
            scope.launch { snackbarHostState.showSnackbar("تعذر فتح الرابط الخارجي") }
          }
        } else {
          scope.launch { snackbarHostState.showSnackbar("رابط العرض غير صالح") }
        }
      }
    }
  }

  RoastAndOrderTheme(cafeConfig = cafeConfig) {
    if (isAdmin) {
      BackHandler(enabled = adminNavStack.canGoBack) { popAdminNav() }

      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
          TopAppBar(
            title = {
              Text(
                text = "${cafeConfig.cafeName} — لوحة التحكم",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
              ),
            actions = {
              IconButton(
                onClick = {
                  pushAdminNav { it.copy(showNotificationsSheet = true) }
                },
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_notifications_button"),
              ) {
                BadgedBox(
                  badge = {
                    if (unreadAdminNotifs > 0) {
                      Badge { Text("$unreadAdminNotifs") }
                    }
                  },
                ) {
                  Icon(
                    imageVector =
                      if (unreadAdminNotifs > 0 || !notifStatus.isFullyEnabled) {
                        Icons.Filled.NotificationsActive
                      } else {
                        Icons.Filled.Notifications
                      },
                    contentDescription = "إشعارات الإدارة",
                    tint =
                      if (unreadAdminNotifs > 0) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onBackground,
                  )
                }
              }
            },
          )
        },
      ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("admin_only_shell")) {
          AdminDashboardScreen(
            cafeConfig = cafeConfig,
            allOrdersState = allOrdersState,
            allCustomersState = allCustomersState,
            allCouponsState = allCouponsState,
            menuItemsState = menuItemsState,
            adminNotificationsState = adminNotifsState,
            allMessagesState = allMessagesState,
            adminEmailsState = adminEmailsState,
            selectedTab = adminNavState.selectedTab,
            onSelectTab = { newTab ->
              pushAdminNav { AdminNavState(selectedTab = newTab, showNotificationsSheet = false) }
            },
            focusedOrderQuery = adminFocusedOrderQuery,
            onClearFocusedOrderQuery = { adminFocusedOrderQuery = "" },
            onUpdateOrderStatus = viewModel::updateOrderStatus,
            onSettleBalance = viewModel::settleBalance,
            onAddCustomerDues = viewModel::addCustomerDues,
            onSaveCustomer = viewModel::saveCustomerByAdmin,
            onDeleteCustomer = viewModel::deleteCustomerByAdmin,
            isResettingCustomers = isResettingCustomers,
            onResetCustomersBulk = viewModel::resetCustomersBulk,
            onToggleCustomerCoupon = viewModel::toggleCustomerCouponVisibility,
            onSaveMenuItem = viewModel::saveMenuItem,
            onDeleteMenuItem = viewModel::deleteMenuItem,
            onSaveCategories = viewModel::saveMenuCategories,
            onUpdateCafeConfig = viewModel::updateCafeConfig,
            onSendNotification = viewModel::sendCustomNotification,
            onMarkNotificationRead = viewModel::markNotificationRead,
            onReplyToMessage = viewModel::replyToCustomerMessage,
            onMarkMessageRead = viewModel::markCustomerMessageRead,
            onAddAdminEmail = viewModel::addAdminEmail,
            onRemoveAdminEmail = viewModel::removeAdminEmail,
            onOpenNotifications = { pushAdminNav { it.copy(showNotificationsSheet = true) } },
          )
        }
      }
      if (adminNavState.showNotificationsSheet) {
        AdminNotificationsSheet(
          adminNotificationsState = adminNotifsState,
          notificationStatus = notifStatus,
          onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              adminRequestedNotifPermission = true
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          onMarkNotificationRead = viewModel::markNotificationRead,
          onNotificationClick = { notif ->
            when (NotificationType.fromRaw(notif.type)) {
              NotificationType.CUSTOMER_MESSAGE -> {
                pushAdminNav { AdminNavState(selectedTab = 3, showNotificationsSheet = false) }
                true
              }
              NotificationType.NEW_ORDER,
              NotificationType.ORDER_STATUS -> {
                if (notif.orderId.isNotBlank()) {
                  adminFocusedOrderQuery = notif.orderId
                }
                pushAdminNav { AdminNavState(selectedTab = 0, showNotificationsSheet = false) }
                true
              }
              else -> {
                if (notif.orderId.isNotBlank()) {
                  adminFocusedOrderQuery = notif.orderId
                  pushAdminNav { AdminNavState(selectedTab = 0, showNotificationsSheet = false) }
                  true
                } else {
                  false
                }
              }
            }
          },
          onMarkAllRead = viewModel::markAllAdminNotificationsRead,
          onDeleteNotification = viewModel::deleteAdminNotification,
          onClearAllNotifications = viewModel::clearAllAdminNotifications,
          onSendBroadcast = { title, body, onDone ->
            viewModel.sendCustomNotification("ALL", title, body, onDone)
          },
          onDismiss = { popAdminNav() },
        )
      }
      return@RoastAndOrderTheme
    }

    if (userProfileState is UiState.Loading) {
      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      }
      return@RoastAndOrderTheme
    }

    if (userProfileState is UiState.Error && userProfile == null) {
      val errMsg = (userProfileState as UiState.Error).message
      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = errMsg.ifBlank { "تعذر تحميل بيانات الحساب" },
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.error,
            )
            Button(
              onClick = onSignOut,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("error_recovery_sign_out_button"),
            ) {
              Text("العودة لتسجيل الدخول")
            }
          }
        }
      }
      return@RoastAndOrderTheme
    }

    if (!isAdmin &&
      userProfileState is UiState.Success &&
      (userProfile == null || !userProfile.isRegistrationComplete())
    ) {
      CustomerRegistrationScreen(
        cafeConfig = cafeConfig,
        userProfile = userProfile ?: com.example.data.UserProfile(userId = user.uid, email = user.email.orEmpty()),
        savedFallback = lastSavedRegistration,
        isSaving = isSavingProfile,
        onCompleteRegistration = { name, phone, shop, floor, customFields, referralCode ->
          viewModel.updateProfileWithFields(name, phone, shop, floor, customFields) {
            if (referralCode.isNotBlank()) {
              viewModel.redeemReferralCode(referralCode)
            }
          }
        },
      )
      return@RoastAndOrderTheme
    }

    BackHandler(enabled = customerNavStack.canGoBack) { popCustomerNav() }

    val navItemColors =
      NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )

    val activeTab = customerNavState.selectedTab
    val inMainTabs =
      !customerNavState.showProfileScreen && !customerNavState.showNotificationsScreen

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = cafeConfig.cafeName,
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
              actionIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
          actions = {
            IconButton(
              onClick = {
                if (customerNavState.showNotificationsScreen) {
                  popCustomerNav()
                } else {
                  pushCustomerNav {
                    it.copy(
                      showProfileScreen = false,
                      showNotificationsScreen = true,
                      showMessagesSheet = false,
                      showAboutDialog = false,
                    )
                  }
                }
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("top_bar_notifications_button"),
            ) {
              BadgedBox(
                badge = {
                  if (unreadCustomerNotifs > 0) Badge { Text("$unreadCustomerNotifs") }
                }
              ) {
                Icon(
                  imageVector =
                    if (customerNavState.showNotificationsScreen || unreadCustomerNotifs > 0) {
                      Icons.Filled.Notifications
                    } else {
                      Icons.Outlined.Notifications
                    },
                  contentDescription = "التنبيهات",
                  tint =
                    if (customerNavState.showNotificationsScreen || unreadCustomerNotifs > 0) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onBackground
                    },
                )
              }
            }
            IconButton(
              onClick = {
                if (customerNavState.showProfileScreen) {
                  popCustomerNav()
                } else {
                  pushCustomerNav {
                    it.copy(
                      showNotificationsScreen = false,
                      showProfileScreen = true,
                      showMessagesSheet = false,
                      showAboutDialog = false,
                    )
                  }
                }
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("top_bar_profile_button"),
            ) {
              Icon(
                imageVector =
                  if (customerNavState.showProfileScreen) Icons.Filled.AccountCircle
                  else Icons.Outlined.AccountCircle,
                contentDescription = "ملفي الشخصي",
                tint =
                  if (customerNavState.showProfileScreen) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onBackground,
              )
            }
          },
        )
      },
      bottomBar = {
        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
          // 0: القائمة
          NavigationBarItem(
            selected = inMainTabs && activeTab == CustomerTab.MENU,
            onClick = {
              pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.MENU) }
            },
            colors = navItemColors,
            icon = {
              Icon(
                if (inMainTabs && activeTab == CustomerTab.MENU) Icons.Filled.LocalCafe
                else Icons.Outlined.LocalCafe,
                contentDescription = "القائمة",
              )
            },
            label = { Text("القائمة", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_menu"),
          )
          // 1: السلة (مباشرة بعد القائمة)
          NavigationBarItem(
            selected = inMainTabs && activeTab == CustomerTab.CART,
            onClick = {
              pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.CART) }
            },
            colors = navItemColors,
            icon = {
              BadgedBox(
                badge = {
                  if (cartItemCount > 0) Badge { Text("$cartItemCount") }
                }
              ) {
                Icon(
                  if (inMainTabs && activeTab == CustomerTab.CART) Icons.Filled.ShoppingBag
                  else Icons.Outlined.ShoppingBag,
                  contentDescription = "السلة",
                )
              }
            },
            label = { Text("السلة", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_cart"),
          )
          // 2: الطلبات
          NavigationBarItem(
            selected = inMainTabs && activeTab == CustomerTab.ORDERS,
            onClick = {
              pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.ORDERS) }
            },
            colors = navItemColors,
            icon = {
              Icon(
                if (inMainTabs && activeTab == CustomerTab.ORDERS) Icons.AutoMirrored.Filled.ReceiptLong
                else Icons.AutoMirrored.Outlined.ReceiptLong,
                contentDescription = "الطلبات",
              )
            },
            label = { Text("الطلبات", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_orders"),
          )
          // 3: المكافآت
          NavigationBarItem(
            selected = inMainTabs && activeTab == CustomerTab.REWARDS,
            onClick = {
              pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.REWARDS) }
            },
            colors = navItemColors,
            icon = {
              Icon(
                if (inMainTabs && activeTab == CustomerTab.REWARDS) Icons.Filled.CardGiftcard
                else Icons.Outlined.CardGiftcard,
                contentDescription = "المكافآت",
              )
            },
            label = { Text("المكافآت", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_rewards"),
          )
        }
      },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        val customerOrders = (customerOrdersState as? UiState.Success)?.data ?: emptyList()
        val menuItems = (menuItemsState as? UiState.Success)?.data ?: emptyList()
        val handleReorder: (com.example.data.CafeOrder) -> Unit =
          remember(cartViewModel, menuItems, cafeConfig.open) {
            { order ->
              if (cartViewModel.reorderFromOrder(order, menuItems, cafeConfig.open)) {
                pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.CART) }
              }
            }
          }

        val transitionKey =
          Triple(
            customerNavState.showProfileScreen,
            customerNavState.showNotificationsScreen,
            customerNavState.selectedTab to !trackedOrderId.isNullOrBlank(),
          )
        val screenStateHolder = rememberSaveableStateHolder()

        Box(modifier = Modifier.fillMaxSize()) {
          screenStateHolder.SaveableStateProvider(key = transitionKey) {
            val (isProfile, isNotifs, tabPair) = transitionKey
            val (tabIndex, hasTrackedOrder) = tabPair
            when {
              isProfile ->
                UserProfileScreen(
                  cafeConfig = cafeConfig,
                  userProfileState = userProfileState,
                  isSaving = isSavingProfile,
                  isRedeemingReferral = isRedeemingReferral,
                  onSaveProfile = viewModel::updateProfile,
                  onUpdateAvatar = viewModel::updateCustomerAvatar,
                  onRedeemReferralCode = viewModel::redeemReferralCode,
                  onOpenAbout = {
                    pushCustomerNav { it.copy(showAboutDialog = true) }
                  },
                  onSignOut = onSignOut,
                  onBack = { popCustomerNav() },
                )

            isNotifs ->
              NotificationsScreen(
                notificationsState = customerNotifsState,
                onMarkRead = viewModel::markNotificationRead,
                onNotificationClick = { notif ->
                  when (NotificationType.fromRaw(notif.type)) {
                    NotificationType.SPIN_READY,
                    NotificationType.LOYALTY_REWARD -> {
                      pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.REWARDS) }
                      true
                    }
                    NotificationType.CUSTOMER_MESSAGE -> {
                      pushCustomerNav {
                        it.copy(
                          showNotificationsScreen = false,
                          showMessagesSheet = true,
                        )
                      }
                      true
                    }
                    NotificationType.BALANCE_SETTLED -> {
                      pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.ORDERS) }
                      true
                    }
                    NotificationType.ORDER_STATUS,
                    NotificationType.NEW_ORDER -> {
                      if (notif.orderId.isNotBlank()) {
                        pushCustomerNav {
                          CustomerNavState(
                            selectedTab = CustomerTab.ORDERS,
                            trackedOrderId = notif.orderId,
                          )
                        }
                        true
                      } else {
                        false
                      }
                    }
                    NotificationType.ADMIN_BROADCAST -> false
                  }
                },
                onBack = { popCustomerNav() },
              )

            tabIndex == CustomerTab.MENU ->
              CustomerMenuScreen(
                cafeConfig = cafeConfig,
                userProfile = userProfile,
                loyaltyCoupon = loyaltyCoupon,
                menuState = menuItemsState,
                cart = cartItems,
                cartSubtotal = cartSubtotal,
                activeOrderState = activeOrderState,
                customerOrders = customerOrders,
                favoriteIds = favoriteItemIds,
                popularItemIds = popularItemIds,
                layoutMode = menuLayoutMode,
                onPromoAdClick = ::handlePromoAdClick,
                onLayoutModeChange = viewModel::setMenuLayoutMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddToCart = cartViewModel::addItem,
                onUpdateCartQuantity = cartViewModel::updateItemQuantity,
                onOpenCart = {
                  pushCustomerNav { CustomerNavState(selectedTab = CustomerTab.CART) }
                },
                onTrackOrder = { orderId ->
                  pushCustomerNav {
                    CustomerNavState(
                      selectedTab = CustomerTab.ORDERS,
                      trackedOrderId = orderId,
                    )
                  }
                },
                onCancelOrder = viewModel::cancelOrder,
                cancellingOrderIds = cancellingOrderIds,
              )

            tabIndex == CustomerTab.CART ->
              Box(modifier = Modifier.fillMaxSize().testTag("cart_tab_screen")) {
                CartOrderContent(
                  cafeConfig = cafeConfig,
                  userProfile = userProfile,
                  loyaltyCoupon = loyaltyCoupon,
                  cartEntries = cartItems,
                  popularItemIds = popularItemIds,
                  specialInstructions = specialInstructions,
                  isConfirming = isConfirmingOrder,
                  bottomSpacing = 28.dp,
                  onSpecialInstructionsChange = cartViewModel::updateSpecialInstructions,
                  onQuickInstructionAdd = cartViewModel::appendQuickInstruction,
                  onUpdateQuantity = cartViewModel::updateQuantity,
                  onRemoveItem = cartViewModel::removeItem,
                  onClearCart = cartViewModel::clearCart,
                  onCustomizeEntry = cartViewModel::updateEntryCustomization,
                  onConfirmOrder = { name, phone, shop, floor, note, _, useLoyalty, useWheelFree, useDiscount, useReferralDiscount ->
                    cartViewModel.confirmOrder(
                      cafeOpen = cafeConfig.open,
                      userProfile = userProfile,
                      loyaltyCoupon = loyaltyCoupon,
                      customerName = name,
                      customerPhone = phone,
                      shopName = shop,
                      floor = floor,
                      note = note,
                      payOnTab = true,
                      redeemLoyaltyDrink = useLoyalty,
                      redeemWheelFreeDrink = useWheelFree,
                      applyWheelDiscount = useDiscount,
                      popularItemIds = popularItemIds,
                      applyReferralDiscount = useReferralDiscount,
                      onSuccess = { orderId ->
                        pushCustomerNav {
                          CustomerNavState(
                            selectedTab = CustomerTab.ORDERS,
                            trackedOrderId = orderId,
                          )
                        }
                      },
                    )
                  },
                )
              }

            tabIndex == CustomerTab.ORDERS ->
              if (hasTrackedOrder && !trackedOrderId.isNullOrBlank()) {
                OrderStatusTrackerScreen(
                  orderState = trackedOrderState,
                  currencyLabel = cafeConfig.currencyLabel,
                  cafeOpen = cafeConfig.open,
                  cancellingOrderIds = cancellingOrderIds,
                  onCancelOrder = viewModel::cancelOrder,
                  onReorder = handleReorder,
                  onBack = { popCustomerNav() },
                )
              } else {
                CustomerOrdersScreen(
                  cafeConfig = cafeConfig,
                  userProfileState = userProfileState,
                  ordersState = customerOrdersState,
                  cancellingOrderIds = cancellingOrderIds,
                  onUpdateProfile = viewModel::updateProfile,
                  onCancelOrder = viewModel::cancelOrder,
                  onTrackOrder = { orderId ->
                    pushCustomerNav {
                      it.copy(
                        selectedTab = CustomerTab.ORDERS,
                        trackedOrderId = orderId,
                      )
                    }
                  },
                  onReorder = handleReorder,
                  onOpenProfile = {
                    pushCustomerNav { it.copy(showProfileScreen = true) }
                  },
                )
              }

            else ->
              LoyaltyAndWheelScreen(
                cafeConfig = cafeConfig,
                userProfile = userProfile,
                couponState = loyaltyCouponState,
                isClaimingWheel = isClaimingWheel,
                onSpinPrize = viewModel::claimWheelPrize,
              )
            }
          }
        }

        if (inMainTabs && activeTab != CustomerTab.CART) {
          CustomerFloatingMessageFab(
            replyCount = unreadAdminReplies,
            onClick = {
              pushCustomerNav { it.copy(showMessagesSheet = true) }
            },
            modifier =
              Modifier
                .align(Alignment.BottomStart)
                .padding(
                  start = 16.dp,
                  bottom = if (activeTab == CustomerTab.MENU && cartItemCount > 0) 92.dp else 16.dp,
                ),
          )
        }
      }
    }

    if (customerNavState.showMessagesSheet) {
      CustomerMessagesSheet(
        cafeName = cafeConfig.cafeName,
        messagesState = customerMessagesState,
        onSendMessage = viewModel::sendCustomerMessage,
        onDismiss = { popCustomerNav() },
      )
    }

    if (customerNavState.showAboutDialog) {
      AboutAppDialog(
        cafeConfig = cafeConfig,
        onDismiss = { popCustomerNav() },
      )
    }
  }
}
