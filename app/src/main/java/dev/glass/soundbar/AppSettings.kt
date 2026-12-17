package dev.glass.soundbar

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

internal object LauncherIcon {
    private fun component(context: Context) = ComponentName(context, "${context.packageName}.Launcher")

    fun isVisible(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(component(context)) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    fun setVisible(context: Context, visible: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            component(context),
            if (visible) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

internal object AppAppearance {
    private const val PREF_NAME = "appearance"
    private const val KEY_LIQUID_GLASS = "liquid_glass"
    private const val KEY_APP_MATERIAL = "app_material"

    fun material(context: Context): MaterialStyle {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_APP_MATERIAL, null)
        if (saved != null) return MaterialStyle.fromKey(saved)
        return if (prefs.getBoolean(KEY_LIQUID_GLASS, true)) {
            MaterialStyle.IOS_27
        } else {
            MaterialStyle.COLOR_OS_17
        }
    }

    fun setMaterial(context: Context, style: MaterialStyle) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_APP_MATERIAL, style.key)
            .putBoolean(KEY_LIQUID_GLASS, style != MaterialStyle.COLOR_OS_17)
            .apply()
    }

    fun liquidGlass(context: Context): Boolean = material(context) != MaterialStyle.COLOR_OS_17

    fun setLiquidGlass(context: Context, enabled: Boolean) {
        setMaterial(
            context,
            if (enabled) MaterialStyle.IOS_27 else MaterialStyle.COLOR_OS_17,
        )
    }
}

internal enum class HookLogLevel(val title: String, val priority: Int) {
    OFF("关闭", Int.MAX_VALUE),
    INFO("普通", Log.INFO),
    DEBUG("调试", Log.DEBUG),
    VERBOSE("详细", Log.VERBOSE);

    companion object {
        fun fromPriority(priority: Int) = entries.firstOrNull { it.priority == priority } ?: INFO
    }
}
