package dev.glass.soundbar

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import dev.liquidglass.ios27.LocalIos27ListTypography

/**
 * Secondary host Activity for the Sponsor page so ColorOS 17 WMShell provides native
 * Activity transitions and Predictive Back follow-hand gestures.
 */
class SponsorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.isForceDarkAllowed = false
        setContent {
            val dark = isSystemInDarkTheme()
            SettingsAppearanceHost(this) {
                CompositionLocalProvider(LocalIos27ListTypography provides SettingsListTypography) {
                    SettingsPageTheme(dark) {
                        ConfigureSoundbarSystemBars(this, dark)
                        SponsorPage(dark = dark, onBack = { finish() })
                    }
                }
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, SponsorActivity::class.java)
    }
}
