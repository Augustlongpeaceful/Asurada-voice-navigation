package com.example.util

import com.example.BuildConfig

object MapsConfig {
    val apiKey: String
        get() = runCatching { BuildConfig.MAPS_API_KEY }.getOrDefault("")

    val isGoogleMapsConfigured: Boolean
        get() {
            val key = apiKey.trim()
            return key.isNotEmpty() &&
                key != "MY_MAPS_API_KEY" &&
                key != "YOUR_API_KEY" &&
                key != "null"
        }
}
