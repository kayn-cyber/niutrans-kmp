package com.niutrans.app.storage

import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.TranslationProvider
import java.util.prefs.Preferences

private class DesktopConfigStore : ConfigStore {
    private val prefs = Preferences.userRoot().node("com/niutrans/app")

    override fun load(): AppConfig = AppConfig(
        provider = TranslationProvider.fromId(prefs.get("provider", TranslationProvider.NIUTRANS.id)),
        apiKey = prefs.get("apiKey", ""),
        deeplApiKey = prefs.get("deeplApiKey", ""),
        baiduAppId = prefs.get("baiduAppId", ""),
        baiduSecret = prefs.get("baiduSecret", ""),
        tencentSecretId = prefs.get("tencentSecretId", ""),
        tencentSecretKey = prefs.get("tencentSecretKey", ""),
        fromLang = prefs.get("fromLang", "auto"),
        toLang = prefs.get("toLang", "zh"),
        isPinned = prefs.getBoolean("isPinned", true),
        isDarkTheme = prefs.getBoolean("isDarkTheme", false),
        opacity = prefs.getFloat("opacity", 0.96f),
        autoTranslate = prefs.getBoolean("autoTranslate", false),
    )

    override fun save(config: AppConfig) {
        prefs.put("provider", config.provider.id)
        prefs.put("apiKey", config.apiKey)
        prefs.put("deeplApiKey", config.deeplApiKey)
        prefs.put("baiduAppId", config.baiduAppId)
        prefs.put("baiduSecret", config.baiduSecret)
        prefs.put("tencentSecretId", config.tencentSecretId)
        prefs.put("tencentSecretKey", config.tencentSecretKey)
        prefs.put("fromLang", config.fromLang)
        prefs.put("toLang", config.toLang)
        prefs.putBoolean("isPinned", config.isPinned)
        prefs.putBoolean("isDarkTheme", config.isDarkTheme)
        prefs.putFloat("opacity", config.opacity)
        prefs.putBoolean("autoTranslate", config.autoTranslate)
    }
}

actual fun createConfigStore(): ConfigStore = DesktopConfigStore()
