package com.example.data

import android.content.Context
import android.content.SharedPreferences

object FavoriteDrinksStore {
  fun toggle(current: Set<String>, menuItemId: String): Set<String> {
    val cleanId = menuItemId.trim()
    if (cleanId.isBlank()) return current
    val next = current.toMutableSet()
    if (!next.add(cleanId)) {
      next.remove(cleanId)
    }
    return next
  }
}

class FavoriteDrinksCache(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(userId: String): Set<String> {
    if (userId.isBlank()) return emptySet()
    val stored = prefs.getStringSet(keyForUser(userId), null) ?: return emptySet()
    return stored.filter { it.isNotBlank() }.toSet()
  }

  fun save(userId: String, favoriteIds: Set<String>) {
    if (userId.isBlank()) return
    prefs.edit()
      .putStringSet(keyForUser(userId), favoriteIds.filter { it.isNotBlank() }.toSet())
      .apply()
  }

  fun loadMenuLayoutMode(userId: String): MenuLayoutMode {
    val key = layoutKeyForUser(userId)
    val raw = prefs.getString(key, null) ?: return MenuLayoutMode.GRID
    return runCatching { MenuLayoutMode.valueOf(raw) }.getOrDefault(MenuLayoutMode.GRID)
  }

  fun saveMenuLayoutMode(userId: String, mode: MenuLayoutMode) {
    prefs.edit()
      .putString(layoutKeyForUser(userId), mode.name)
      .apply()
  }

  private companion object {
    const val PREFS_NAME = "roast_order_favorite_drinks"
    fun keyForUser(userId: String): String = "fav_$userId"
    fun layoutKeyForUser(userId: String): String = "menu_layout_${userId.ifBlank { "default" }}"
  }
}
