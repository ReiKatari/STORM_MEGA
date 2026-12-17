package com.stormmega.emulator.data

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.stormmega.emulator.model.PhysicalAction

object MegaGamepadPortPrefs {
    const val MAX_PLAYERS = 4
    const val DEFAULT_DEADZONE_PERCENT = 25

    private fun prefs(context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    fun getPlayerDeadzonePercent(context: Context, playerIndex: Int): Int {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        return prefs(context).getInt("gamepad_deadzone_p${clamped + 1}", DEFAULT_DEADZONE_PERCENT).coerceIn(5, 70)
    }

    fun setPlayerDeadzonePercent(context: Context, playerIndex: Int, percent: Int) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        prefs(context).edit().putInt("gamepad_deadzone_p${clamped + 1}", percent.coerceIn(5, 70)).apply()
    }

    fun getPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction): Int {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (clamped == 0) {
            return MegaPrefs.getKeyCodeForAction(action)
        }
        return prefs(context).getInt("key_map_p${clamped + 1}_${action.name}", action.defaultKeyCode)
    }

    fun setPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction, keyCode: Int) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (clamped == 0) {
            MegaPrefs.setKeyCodeForAction(action, keyCode)
            return
        }
        prefs(context).edit().putInt("key_map_p${clamped + 1}_${action.name}", keyCode).apply()
    }

    fun clearPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction) {
        setPlayerKeyCodeForAction(context, playerIndex, action, 0)
    }

    fun clearAllPlayerKeyMappings(context: Context, playerIndex: Int) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (clamped == 0) {
            MegaPrefs.clearAllKeyMappings()
            return
        }
        val edit = prefs(context).edit()
        PhysicalAction.entries.forEach { edit.putInt("key_map_p${clamped + 1}_${it.name}", 0) }
        edit.apply()
    }

    fun resetPlayerKeyMappings(context: Context, playerIndex: Int) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (clamped == 0) {
            MegaPrefs.resetKeyMappings()
            return
        }
        val edit = prefs(context).edit()
        PhysicalAction.entries.forEach { edit.remove("key_map_p${clamped + 1}_${it.name}") }
        edit.apply()
    }

    fun getPlayerDeviceDescriptor(context: Context, playerIndex: Int): String {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        return prefs(context).getString("gamepad_device_desc_p${clamped + 1}", "") ?: ""
    }

    fun setPlayerDeviceDescriptor(context: Context, playerIndex: Int, descriptor: String) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        val clean = descriptor.trim()
        val edit = prefs(context).edit()
        if (clean.isNotEmpty()) {
            for (other in 0 until MAX_PLAYERS) {
                if (other != clamped && getPlayerDeviceDescriptor(context, other) == clean) {
                    edit.putString("gamepad_device_desc_p${other + 1}", "")
                }
            }
        }
        edit.putString("gamepad_device_desc_p${clamped + 1}", clean).apply()
    }

    fun getPlayerTurboRateHz(context: Context, playerIndex: Int): Int {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (clamped == 0) return MegaPrefs.coreConfigState.value.turboRateHz.coerceIn(5, 30)
        return prefs(context).getInt("gamepad_turbo_hz_p${clamped + 1}", 15).coerceIn(5, 30)
    }

    fun setPlayerTurboRateHz(context: Context, playerIndex: Int, hz: Int) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        val v = hz.coerceIn(5, 30)
        if (clamped == 0) MegaPrefs.updateCoreConfig { it.copy(turboRateHz = v) }
        else prefs(context).edit().putInt("gamepad_turbo_hz_p${clamped + 1}", v).apply()
    }

    fun isPlayerVibrationEnabled(context: Context, playerIndex: Int): Boolean {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        return prefs(context).getBoolean("gamepad_vibration_p${clamped + 1}", true)
    }

    fun setPlayerVibrationEnabled(context: Context, playerIndex: Int, enabled: Boolean) {
        val clamped = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        prefs(context).edit().putBoolean("gamepad_vibration_p${clamped + 1}", enabled).apply()
    }

    fun swapPlayer1AndPlayer2(context: Context) {
        val p1Codes = PhysicalAction.entries.map { getPlayerKeyCodeForAction(context, 0, it) }
        val p2Codes = PhysicalAction.entries.map { getPlayerKeyCodeForAction(context, 1, it) }
        PhysicalAction.entries.forEachIndexed { idx, action ->
            setPlayerKeyCodeForAction(context, 0, action, p2Codes[idx])
            setPlayerKeyCodeForAction(context, 1, action, p1Codes[idx])
        }
        val dz1 = getPlayerDeadzonePercent(context, 0)
        val dz2 = getPlayerDeadzonePercent(context, 1)
        setPlayerDeadzonePercent(context, 0, dz2)
        setPlayerDeadzonePercent(context, 1, dz1)
    }
}
