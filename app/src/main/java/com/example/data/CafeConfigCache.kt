package com.example.data

import android.content.Context

class CafeConfigCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun save(config: CafeConfig) {
    prefs.edit().putString(KEY_CONFIG, serialize(config)).apply()
  }

  fun load(): CafeConfig {
    val raw = prefs.getString(KEY_CONFIG, null) ?: return CafeConfig()
    return deserialize(raw) ?: CafeConfig()
  }

  companion object {
    private const val PREFS_NAME = "roast_order_cafe_config_cache"
    private const val KEY_CONFIG = "cafe_config_json"

    fun serialize(config: CafeConfig): String {
      val map = linkedMapOf<String, Any?>(
        "cafeName" to config.cafeName,
        "open" to config.open,
        "couponFeatureEnabled" to config.couponFeatureEnabled,
        "wheelFeatureEnabled" to config.wheelFeatureEnabled,
        "primaryColorHex" to config.primaryColorHex,
        "accentColorHex" to config.accentColorHex,
        "backgroundColorHex" to config.backgroundColorHex,
        "fontStyle" to config.fontStyle,
        "bannerImageKey" to config.bannerImageKey,
        "startHeroImageKey" to config.startHeroImageKey,
        "signatureImageKey" to config.signatureImageKey,
        "startBadgeText" to config.startBadgeText,
        "startTitle" to config.startTitle,
        "startSubtitle" to config.startSubtitle,
        "startCardTitle" to config.startCardTitle,
        "startCardSubtitle" to config.startCardSubtitle,
        "aboutTitle" to config.aboutTitle,
        "aboutBody" to config.aboutBody,
        "copyrightText" to config.copyrightText,
        "referralEnabled" to config.referralEnabled,
        "referralRewardType" to config.referralRewardType,
        "referralDiscountPercent" to config.referralDiscountPercent,
        "currencyLabel" to config.currencyLabel,
        "statusNoticeVisible" to config.statusNoticeVisible,
        "workingHoursVisible" to config.workingHoursVisible,
        "workingHoursText" to config.workingHoursText,
        "closedStatusMessage" to config.closedStatusMessage,
        "startHighlights" to config.startHighlights,
        "startCustomFields" to config.startCustomFields.map { field ->
          linkedMapOf<String, Any?>(
            "id" to field.id,
            "label" to field.label,
            "value" to field.value,
            "inputRequiredForCustomer" to field.inputRequiredForCustomer,
          )
        },
        "promoAds" to config.promoAds.map { ad ->
          linkedMapOf<String, Any?>(
            "id" to ad.id,
            "title" to ad.title,
            "subtitle" to ad.subtitle,
            "discountBadge" to ad.discountBadge,
            "imageUrl" to ad.imageUrl,
            "active" to ad.active,
            "linkType" to ad.linkType,
            "linkTarget" to ad.linkTarget,
          )
        },
        "menuCategories" to config.menuCategories.map { cat ->
          linkedMapOf<String, Any?>(
            "id" to cat.id,
            "name" to cat.name,
            "active" to cat.active,
            "customizationMode" to cat.customizationMode,
            "sortOrder" to cat.sortOrder,
            "imageUrl" to cat.imageUrl,
          )
        },
      )
      return SimpleJson.encodeObject(map)
    }

    @Suppress("UNCHECKED_CAST")
    fun deserialize(raw: String): CafeConfig? {
      val json = SimpleJson.decodeObject(raw) ?: return null
      val defaults = CafeConfig()

      fun str(key: String, fallback: String): String =
        (json[key] as? String) ?: fallback

      fun bool(key: String, fallback: Boolean): Boolean =
        (json[key] as? Boolean) ?: fallback

      val highlights =
        (json["startHighlights"] as? List<*>)
          ?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
          .orEmpty()

      val fields =
        (json["startCustomFields"] as? List<*>)
          ?.mapIndexedNotNull { i, item ->
            val obj = item as? Map<*, *> ?: return@mapIndexedNotNull null
            StartCustomField(
              id = (obj["id"] as? String) ?: "field_$i",
              label = (obj["label"] as? String) ?: "",
              value = (obj["value"] as? String) ?: "",
              inputRequiredForCustomer = (obj["inputRequiredForCustomer"] as? Boolean) ?: false,
            )
          }
          .orEmpty()

      val hasPromoAdsKey = json.containsKey("promoAds")
      val promoAds =
        (json["promoAds"] as? List<*>)
          ?.mapIndexedNotNull { i, item ->
            val obj = item as? Map<*, *> ?: return@mapIndexedNotNull null
            PromoBannerAd(
              id = (obj["id"] as? String) ?: "promo_$i",
              title = (obj["title"] as? String) ?: "",
              subtitle = (obj["subtitle"] as? String) ?: "",
              discountBadge = (obj["discountBadge"] as? String) ?: "",
              imageUrl = (obj["imageUrl"] as? String) ?: "preset:signature",
              active = (obj["active"] as? Boolean) ?: true,
              linkType = (obj["linkType"] as? String) ?: PromoLinkType.NONE.name,
              linkTarget = (obj["linkTarget"] as? String) ?: "",
            )
          }
          .orEmpty()

      val hasMenuCategoriesKey = json.containsKey("menuCategories")
      val menuCategories =
        (json["menuCategories"] as? List<*>)
          ?.mapIndexedNotNull { i, item ->
            val obj = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val sortVal = (obj["sortOrder"] as? Number)?.toLong() ?: (i + 1L)
            MenuCategory(
              id = (obj["id"] as? String) ?: "cat_$i",
              name = (obj["name"] as? String) ?: "",
              active = (obj["active"] as? Boolean) ?: true,
              customizationMode = (obj["customizationMode"] as? String) ?: CustomizationMode.DRINK.name,
              sortOrder = sortVal,
              imageUrl = (obj["imageUrl"] as? String) ?: "preset:signature",
            )
          }
          ?.filter { it.name.isNotBlank() }
          .orEmpty()

      return CafeConfig(
        cafeName = str("cafeName", defaults.cafeName).ifBlank { defaults.cafeName },
        open = bool("open", defaults.open),
        couponFeatureEnabled = bool("couponFeatureEnabled", defaults.couponFeatureEnabled),
        wheelFeatureEnabled = bool("wheelFeatureEnabled", defaults.wheelFeatureEnabled),
        primaryColorHex = str("primaryColorHex", defaults.primaryColorHex),
        accentColorHex = str("accentColorHex", defaults.accentColorHex),
        backgroundColorHex = str("backgroundColorHex", defaults.backgroundColorHex),
        fontStyle = str("fontStyle", defaults.fontStyle),
        bannerImageKey = str("bannerImageKey", defaults.bannerImageKey),
        startHeroImageKey = str("startHeroImageKey", defaults.startHeroImageKey),
        signatureImageKey = str("signatureImageKey", defaults.signatureImageKey),
        startBadgeText = str("startBadgeText", defaults.startBadgeText),
        startTitle = str("startTitle", defaults.startTitle),
        startSubtitle = str("startSubtitle", defaults.startSubtitle),
        startCardTitle = str("startCardTitle", defaults.startCardTitle),
        startCardSubtitle = str("startCardSubtitle", defaults.startCardSubtitle),
        startHighlights = if (highlights.isEmpty()) defaults.startHighlights else highlights,
        startCustomFields = fields,
        aboutTitle = str("aboutTitle", defaults.aboutTitle),
        aboutBody = str("aboutBody", defaults.aboutBody),
        copyrightText = str("copyrightText", defaults.copyrightText),
        referralEnabled = bool("referralEnabled", defaults.referralEnabled),
        referralRewardType = str("referralRewardType", defaults.referralRewardType),
        referralDiscountPercent = ((json["referralDiscountPercent"] as? Number)?.toLong() ?: defaults.referralDiscountPercent).coerceIn(1L, 50L),
        currencyLabel = str("currencyLabel", defaults.currencyLabel).trim().ifBlank { defaults.currencyLabel },
        statusNoticeVisible = bool("statusNoticeVisible", defaults.statusNoticeVisible),
        workingHoursVisible = bool("workingHoursVisible", defaults.workingHoursVisible),
        workingHoursText = str("workingHoursText", defaults.workingHoursText),
        closedStatusMessage = str("closedStatusMessage", defaults.closedStatusMessage),
        promoAds = if (hasPromoAdsKey) promoAds else defaults.promoAds,
        menuCategories = if (hasMenuCategoriesKey) menuCategories else defaults.menuCategories,
      )
    }
  }
}
