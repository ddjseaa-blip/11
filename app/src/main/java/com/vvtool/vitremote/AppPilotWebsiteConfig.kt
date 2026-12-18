package com.vvtool.vitremote

import android.content.Context

object AppPilotWebsiteConfig {
    private const val PREFS = "apppilot_website_config"
    private const val KEY_OVERRIDE = "website_override_url"
    
    fun getWebsiteOverride(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_OVERRIDE, null)
    }
    
    fun setWebsiteOverride(context: Context, url: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_OVERRIDE, url).apply()
    }
    
    fun hasOverride(context: Context): Boolean {
        return !getWebsiteOverride(context).isNullOrBlank()
    }
    
    fun getEffectiveUrl(context: Context, defaultUrl: String): String {
        val override = getWebsiteOverride(context)
        return if (override.isNullOrBlank()) defaultUrl else override
    }
}
