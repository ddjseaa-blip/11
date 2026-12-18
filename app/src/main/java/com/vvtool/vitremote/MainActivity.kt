package com.vvtool.vitremote

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * Launcher hand-off. The old native vitRemote control/settings screen is no longer
 * presented as the app's home UI. The owner-facing home surface is the Admin-configured
 * Feature 1 website rendered by AppPilotActivity's immersive WebView. The legacy local
 * HTTPS/PIN service remains a separate background capability and is not removed here.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selectedPackage = AppPilotPrefs.detectionTarget(this)
        val configuredUrl = AppPilotWebsiteConfig.websiteFor(this, selectedPackage)
        if (!configuredUrl.startsWith("https://") && !configuredUrl.startsWith("http://")) {
            Toast.makeText(this, "The Admin website URL is not valid. Check Feature 1 website settings.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        startActivity(Intent(this, AppPilotActivity::class.java).apply {
            putExtra(EXTRA_MAIN_HOME, true)
            putExtra(EXTRA_MAIN_HOME_URL, configuredUrl)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        })
        finish()
    }

    companion object {
        const val EXTRA_MAIN_HOME = "kita_main_home"
        const val EXTRA_MAIN_HOME_URL = "kita_main_home_url"
    }
}
