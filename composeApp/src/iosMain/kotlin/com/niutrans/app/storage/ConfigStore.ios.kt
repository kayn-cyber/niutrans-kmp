package com.niutrans.app.storage

import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.TranslationProvider
import platform.Foundation.NSUserDefaults

private class IosConfigStore : ConfigStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun load(): AppConfig = AppConfig(
        provider = TranslationProvider.fromId(defaults.stringForKey("niutrans_provider")),
        apiKey = defaults.stringForKey("niutrans_apiKey") ?: "",
        deeplApiKey = defaults.stringForKey("niutrans_deeplApiKey") ?: "",
        baiduAppId = defaults.stringForKey("niutrans_baiduAppId") ?: "",
        baiduSecret = defaults.stringForKey("niutrans_baiduSecret") ?: "",
        tencentSecretId = defaults.stringForKey("niutrans_tencentSecretId") ?: "",
        tencentSecretKey = defaults.stringForKey("niutrans_tencentSecretKey") ?: "",
        fromLang = defaults.stringForKey("niutrans_fromLang") ?: "auto",
        toLang = defaults.stringForKey("niutrans_toLang") ?: "zh",
        isPinned = true,
        isDarkTheme = defaults.boolForKey("niutrans_isDarkTheme"),
        opacity = 1.0f,
        autoTranslate = defaults.boolForKey("niutrans_autoTranslate"),
    )

    override fun save(config: AppConfig) {
        defaults.setObject(config.provider.id, forKey = "niutrans_provider")
        defaults.setObject(config.apiKey, forKey = "niutrans_apiKey")
        defaults.setObject(config.deeplApiKey, forKey = "niutrans_deeplApiKey")
        defaults.setObject(config.baiduAppId, forKey = "niutrans_baiduAppId")
        defaults.setObject(config.baiduSecret, forKey = "niutrans_baiduSecret")
        defaults.setObject(config.tencentSecretId, forKey = "niutrans_tencentSecretId")
        defaults.setObject(config.tencentSecretKey, forKey = "niutrans_tencentSecretKey")
        defaults.setObject(config.fromLang, forKey = "niutrans_fromLang")
        defaults.setObject(config.toLang, forKey = "niutrans_toLang")
        defaults.setBool(config.isDarkTheme, forKey = "niutrans_isDarkTheme")
        defaults.setBool(config.autoTranslate, forKey = "niutrans_autoTranslate")
    }
}

actual fun createConfigStore(): ConfigStore = IosConfigStore()
