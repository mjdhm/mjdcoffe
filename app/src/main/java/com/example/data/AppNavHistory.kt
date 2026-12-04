package com.example.data

object CustomerTab {
  const val MENU = 0
  const val CART = 1
  const val ORDERS = 2
  const val REWARDS = 3
}

data class CustomerNavState(
  val selectedTab: Int = CustomerTab.MENU,
  val showProfileScreen: Boolean = false,
  val showNotificationsScreen: Boolean = false,
  val trackedOrderId: String? = null,
  val showMessagesSheet: Boolean = false,
  val showAboutDialog: Boolean = false,
)

data class AdminNavState(
  val selectedTab: Int = 0,
  val showNotificationsSheet: Boolean = false,
)

class NavHistoryStack<T>(initialState: T) {
  private val stack = mutableListOf(initialState)

  val current: T
    get() = stack.last()

  val canGoBack: Boolean
    get() = stack.size > 1

  fun push(nextState: T): T {
    if (stack.last() == nextState) return nextState
    stack.add(nextState)
    if (stack.size > MAX_HISTORY_SIZE) {
      stack.removeAt(1)
    }
    return nextState
  }

  fun replaceTop(nextState: T): T {
    stack[stack.lastIndex] = nextState
    return nextState
  }

  fun pop(): T? {
    if (stack.size <= 1) return null
    stack.removeAt(stack.lastIndex)
    return stack.last()
  }

  fun reset(rootState: T): T {
    stack.clear()
    stack.add(rootState)
    return rootState
  }

  fun size(): Int = stack.size

  private companion object {
    const val MAX_HISTORY_SIZE = 40
  }
}
