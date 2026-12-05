package com.example.data

import android.content.Context

class MenuItemsCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun save(items: List<MenuItem>) {
    val bounded = items.take(MAX_CACHED_ITEMS)
    prefs.edit().putString(KEY_MENU_ITEMS, serialize(bounded)).apply()
  }

  fun load(): List<MenuItem> {
    val raw = prefs.getString(KEY_MENU_ITEMS, null) ?: return emptyList()
    return deserialize(raw)
  }

  companion object {
    private const val PREFS_NAME = "roast_order_menu_items_cache"
    private const val KEY_MENU_ITEMS = "menu_items_json"
    private const val MAX_CACHED_ITEMS = 120

    fun serialize(items: List<MenuItem>): String {
      val mapped =
        items.map { item ->
          linkedMapOf<String, Any?>(
            "id" to item.id,
            "name" to item.name,
            "description" to item.description,
            "category" to item.category,
            "price" to item.price,
            "imageUrl" to item.imageUrl,
            "available" to item.available,
            "featured" to item.featured,
            "sortOrder" to item.sortOrder,
          )
        }
      return SimpleJson.encodeObject(mapOf("items" to mapped))
    }

    fun deserialize(raw: String?): List<MenuItem> {
      val root = SimpleJson.decodeObject(raw) ?: return emptyList()
      val list = root["items"] as? List<*> ?: return emptyList()
      return list.mapNotNull { entry ->
        val obj = entry as? Map<*, *> ?: return@mapNotNull null
        val id = (obj["id"] as? String)?.trim().orEmpty()
        val name = (obj["name"] as? String)?.trim().orEmpty()
        if (id.isBlank() || name.isBlank()) return@mapNotNull null
        MenuItem(
          id = id,
          name = name,
          description = (obj["description"] as? String).orEmpty(),
          category = (obj["category"] as? String).orEmpty().ifBlank { "إسبريسو" },
          price = (obj["price"] as? Number)?.toDouble() ?: 0.0,
          imageUrl = (obj["imageUrl"] as? String).orEmpty().ifBlank { "preset:signature" },
          available = (obj["available"] as? Boolean) ?: true,
          featured = (obj["featured"] as? Boolean) ?: false,
          sortOrder = (obj["sortOrder"] as? Number)?.toLong() ?: 0L,
        )
      }
    }
  }
}
