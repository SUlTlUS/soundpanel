package dev.glass.soundbar

import android.content.Context

/** GameSpace draws its own MultiVolumeManager window, independently of SystemUI rows. */
internal object GameMultiAppVolume {
    const val packageName = "com.oplus.games"
    const val automaticShow = "com.oplus.games.legacy.multivolume.MultiVolumeManager\$showMultiVolumeViewForUser\$1"
    const val legacyFeature = "com.oplus.games.legacy.multivolume.LegacyMultiVolumeFeature"
    const val newVolumeUiFeature = "business.module.volume.GameVolumeUiFeature"

    val disabledBooleanMethods = setOf(
        "isFeatureEnabled",
        "isNewGameVolumeBarEnabled",
        "isSupportNewVolumeBar",
        "onVolumeKeyDown",
    )

    val suppressedVoidMethods = setOf(
        "armEarlyGameVolumeIntercept",
        "ensureEarlyGameVolumeSession",
        "gameStart",
        "showSidePanel",
        "invalidateGateAndReconcile",
        "onMultiVolumeSwitchChanged",
        "onUserPresent",
        "gameAssistantSwitchChange",
    )

    private fun resolveContext(manager: Any? = null): Context? {
        manager?.javaClass?.declaredMethods?.firstOrNull {
            it.parameterCount == 0 && it.returnType == Context::class.java
        }?.let { method ->
            method.isAccessible = true
            runCatching { method.invoke(manager) as? Context }.getOrNull()?.let { return it }
        }
        return runCatching {
            Class.forName("android.app.ActivityThread")
                .getDeclaredMethod("currentApplication")
                .invoke(null) as? Context
        }.getOrNull()
    }

    private fun isTargetUnit(result: Any?): Boolean {
        if (result == null) return false
        if (result.javaClass.name in setOf("kotlin.Unit", "kotlin.q")) return true
        return runCatching { result.toString() == "kotlin.Unit" }.getOrDefault(false)
    }

    fun shouldDisableNewVolumeBar(): Boolean {
        val context = resolveContext()
        return if (context != null) {
            ModuleDebugLog.initialize(context)
            PanelSettings.read(context).enabled
        } else {
            true
        }
    }

    fun shouldHideAutomaticMultiVolume(): Boolean {
        val context = resolveContext() ?: return false
        ModuleDebugLog.initialize(context)
        return MultiAppVolumePolicy.hides(PanelSettings.read(context))
    }

    fun shouldSuppress(coroutine: Any, result: Any?): Boolean {
        // Return the target app's own initial Unit, preserving its coroutine/Job contract.
        // Never intercept resumption after suspension or swallow a cancellation/failure.
        if (Reflect.field(coroutine, "label") != 0 || !isTargetUnit(result)) return false
        val context = resolveContext(Reflect.fieldOrNull(coroutine, "this\$0")) ?: return false
        ModuleDebugLog.initialize(context)
        return MultiAppVolumePolicy.hides(PanelSettings.read(context))
    }
}
