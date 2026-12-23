package com.japapp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * Persists Mistral usage cost per local calendar day and the last conversation cost.
 */
class CostRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private var cachedDate: String = LocalDate.now().toString()
    private var cachedTodayCost: Double = readDaily(cachedDate)

    private val _todayCostUsd = MutableStateFlow(cachedTodayCost)
    val todayCostUsd: StateFlow<Double> = _todayCostUsd

    private val _lastConversationCostUsd = MutableStateFlow(readLastConversationCost())
    val lastConversationCostUsd: StateFlow<Double> = _lastConversationCostUsd

    fun refresh() {
        synchronized(lock) {
            refreshDateLocked()
            _todayCostUsd.value = cachedTodayCost
            _lastConversationCostUsd.value = readLastConversationCost()
        }
    }

    fun addCost(usd: Double) {
        if (!usd.isFinite() || usd <= 0.0) return
        synchronized(lock) {
            refreshDateLocked()
            cachedTodayCost += usd
            prefs.edit()
                .putString(dailyKey(cachedDate), cachedTodayCost.toString())
                .apply()
            _todayCostUsd.value = cachedTodayCost
            pruneOldEntriesLocked()
        }
    }

    fun setLastConversationCost(usd: Double) {
        val value = if (usd.isFinite() && usd > 0.0) usd else 0.0
        synchronized(lock) {
            prefs.edit().putString(KEY_LAST_CONVERSATION_COST, value.toString()).apply()
            _lastConversationCostUsd.value = value
        }
    }

    private fun refreshDateLocked() {
        val today = LocalDate.now().toString()
        if (today != cachedDate) {
            cachedDate = today
            cachedTodayCost = readDaily(today)
        }
    }

    private fun readDaily(date: String): Double {
        return prefs.getString(dailyKey(date), null)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    }

    private fun readLastConversationCost(): Double {
        return prefs.getString(KEY_LAST_CONVERSATION_COST, null)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    }

    private fun pruneOldEntriesLocked() {
        val cutoff = try {
            LocalDate.now().minusDays(30)
        } catch (e: Exception) {
            return
        }
        val editor = prefs.edit()
        var changed = false
        prefs.all.keys.forEach { key ->
            if (key.startsWith(DAILY_PREFIX)) {
                val datePart = key.removePrefix(DAILY_PREFIX)
                val parsed = runCatching { LocalDate.parse(datePart) }.getOrNull()
                if (parsed != null && parsed.isBefore(cutoff)) {
                    editor.remove(key)
                    changed = true
                }
            }
        }
        if (changed) editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "japapp_costs"
        private const val DAILY_PREFIX = "daily_"
        private const val KEY_LAST_CONVERSATION_COST = "last_conversation_cost_usd"

        private fun dailyKey(date: String): String = DAILY_PREFIX + date
    }
}
