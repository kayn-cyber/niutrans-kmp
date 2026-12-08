package com.niutrans.app.storage

import android.content.Context
import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.TranslationProvider

object AndroidContextHolder {
    lateinit var appContext: Context
}

private class AndroidConfigStore(context: Context) : ConfigStore {
    private val prefs = context.getSharedPreferences("niutrans_prefs", Context.MODE_PRIVATE)

    override fun load(): AppConfig = AppConfig(
        provider = TranslationProvider.fromId(prefs.getString("provider", TranslationProvider.NIUTRANS.id)),
        apiKey = prefs.getString("apiKey", "") ?: "",
        deeplApiKey = prefs.getString("deeplApiKey", "") ?: "",
        baiduAppId = prefs.getString("baiduAppId", "") ?: "",
        baiduSecret = prefs.getString("baiduSecret", "") ?: "",
        tencentSecretId = prefs.getString("tencentSecretId", "") ?: "",
        tencentSecretKey = prefs.getString("tencentSecretKey", "") ?: "",
        fromLang = prefs.getString("fromLang", "auto") ?: "auto",
        toLang = prefs.getString("toLang", "zh") ?: "zh",
        isPinned = true,
        isDarkTheme = prefs.getBoolean("isDarkTheme", false),
        opacity = 1.0f,
        autoTranslate = prefs.getBoolean("autoTranslate", false),
    )

    override fun save(config: AppConfig) {
        prefs.edit()
            .putString("provider", config.provider.id)
            .putString("apiKey", config.apiKey)
            .putString("deeplApiKey", config.deeplApiKey)
            .putString("baiduAppId", config.baiduAppId)
            .putString("baiduSecret", config.baiduSecret)
            .putString("tencentSecretId", config.tencentSecretId)
            .putString("tencentSecretKey", config.tencentSecretKey)
            .putString("fromLang", config.fromLang)
            .putString("toLang", config.toLang)
            .putBoolean("isDarkTheme", config.isDarkTheme)
            .putBoolean("autoTranslate", config.autoTranslate)
            .apply()
    }
}

actual fun createConfigStore(): ConfigStore = AndroidConfigStore(AndroidContextHolder.appContext)
