package com.example

import android.app.Application
import android.content.Context
import androidx.core.content.res.ResourcesCompat
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import com.example.data.CachedCustomerRegistration
import com.example.data.CafeConfig
import com.example.data.CafeConfigCache
import com.example.data.CafeFontStyle
import com.example.data.CustomerProfileCache
import com.example.data.FavoriteDrinksCache
import com.example.data.MenuItem
import com.example.data.MenuItemsCache
import com.example.data.MenuLayoutMode
import com.example.notifications.CafeNotificationHelper
import com.example.ui.components.DataUriByteCache
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PrewarmedStartup(
  val auth: FirebaseAuth,
  val db: FirebaseFirestore,
  val initialUser: FirebaseUser?,
  val configCache: CafeConfigCache,
  val cachedConfig: CafeConfig,
  val cachedMenuItems: List<MenuItem>,
  val cachedForUid: CachedCustomerRegistration?,
  val lastSavedRegistration: CachedCustomerRegistration?,
  val initialCachedAdmin: Boolean,
  val initialFavorites: Set<String>,
  val initialMenuLayoutMode: MenuLayoutMode,
)

class RoastAndOrderApp : Application(), ImageLoaderFactory {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val startupDeferred = CompletableDeferred<PrewarmedStartup>()

  override fun onCreate() {
    super.onCreate()
    instance = this
    appScope.launch {
      val snapshot = buildStartupSnapshot(applicationContext, authOverride = null)
      startupDeferred.complete(snapshot)
      prewarmVisualsAndSecondaryFonts(applicationContext, snapshot.cachedConfig, snapshot.cachedMenuItems)
    }
  }

  override fun newImageLoader(): ImageLoader =
    ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.22)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("coil_image_cache"))
          .maxSizeBytes(40L * 1024L * 1024L)
          .build()
      }
      .allowRgb565(true)
      .crossfade(false)
      .respectCacheHeaders(false)
      .build()

  companion object {
    @Volatile private var instance: RoastAndOrderApp? = null

    suspend fun awaitStartup(
      context: Context,
      authOverride: FirebaseAuth? = null,
    ): PrewarmedStartup {
      val app = instance
      if (authOverride == null && app != null) {
        return app.startupDeferred.await()
      }
      return withContext(Dispatchers.IO) {
        buildStartupSnapshot(context.applicationContext, authOverride)
      }
    }

    private fun buildStartupSnapshot(
      appCtx: Context,
      authOverride: FirebaseAuth?,
    ): PrewarmedStartup {
      val cfgCache = CafeConfigCache(appCtx)
      val menuCache = MenuItemsCache(appCtx)
      val profCache = CustomerProfileCache(appCtx)
      val favCache = FavoriteDrinksCache(appCtx)

      val loadedConfig = cfgCache.load()
      val loadedMenu = menuCache.load()
      runCatching {
        CafeNotificationHelper.ensureChannels(appCtx)
        CafeNotificationHelper.isAdminRealtimeServiceEnabled(appCtx)
      }

      // Warm only the active theme font immediately so first frame doesn't block on unused fonts.
      runCatching {
        val activeFontRes =
          when (CafeFontStyle.fromRaw(loadedConfig.fontStyle)) {
            CafeFontStyle.CLASSIC -> R.font.cairo
            CafeFontStyle.MODERN -> R.font.plus_jakarta_sans
            CafeFontStyle.EDITORIAL -> R.font.playfair_display
          }
        ResourcesCompat.getFont(appCtx, activeFontRes)
        if (CafeFontStyle.fromRaw(loadedConfig.fontStyle) == CafeFontStyle.EDITORIAL) {
          ResourcesCompat.getFont(appCtx, R.font.cairo)
        }
      }

      val initAuth = authOverride ?: Firebase.auth
      val databaseId = appCtx.getString(R.string.firestore_database_id)
      val initDb = FirebaseFirestore.getInstance(databaseId)
      val currentUser = initAuth.currentUser
      val uid = currentUser?.uid

      return PrewarmedStartup(
        auth = initAuth,
        db = initDb,
        initialUser = currentUser,
        configCache = cfgCache,
        cachedConfig = loadedConfig,
        cachedMenuItems = loadedMenu,
        cachedForUid = uid?.let { profCache.getForUid(it) },
        lastSavedRegistration = profCache.getLastSaved(),
        initialCachedAdmin = uid?.let { profCache.isCachedAdmin(it) } ?: false,
        initialFavorites = uid?.let { favCache.load(it) } ?: emptySet(),
        initialMenuLayoutMode = uid?.let { favCache.loadMenuLayoutMode(it) } ?: MenuLayoutMode.GRID,
      )
    }

    private fun prewarmVisualsAndSecondaryFonts(
      appCtx: Context,
      config: CafeConfig,
      menuItems: List<MenuItem>,
    ) {
      CoroutineScope(Dispatchers.Default).launch {
        delay(600L)
        runCatching { appCtx.imageLoader }
        val keys = buildList {
          add(config.bannerImageKey)
          add(config.startHeroImageKey)
          add(config.signatureImageKey)
          config.promoAds.forEach { if (it.active) add(it.imageUrl) }
          config.menuCategories.forEach { if (it.active) add(it.imageUrl) }
          menuItems.take(12).forEach { add(it.imageUrl) }
        }
        DataUriByteCache.prewarmDataUris(keys)
        runCatching {
          ResourcesCompat.getFont(appCtx, R.font.cairo)
          ResourcesCompat.getFont(appCtx, R.font.plus_jakarta_sans)
          ResourcesCompat.getFont(appCtx, R.font.playfair_display)
        }
      }
    }
  }
}
