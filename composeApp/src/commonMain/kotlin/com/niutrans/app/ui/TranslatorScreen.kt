package com.niutrans.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.LanguageOption
import com.niutrans.app.model.NIUTRANS_MAX_CHARS
import com.niutrans.app.model.SUPPORTED_LANGUAGES
import com.niutrans.app.model.TARGET_LANGUAGES
import com.niutrans.app.model.TranslationProvider
import com.niutrans.app.network.TranslationException
import com.niutrans.app.network.TranslationService
import com.niutrans.app.storage.ConfigStore
import com.niutrans.app.storage.createConfigStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class DesktopControls(
    val isMiniMode: Boolean = false,
    val onTogglePin: () -> Unit = {},
    val onCycleOpacity: () -> Unit = {},
    val onToggleMiniMode: () -> Unit = {},
    val onClose: () -> Unit = {},
    val headerContainer: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
)

@Composable
fun TranslatorApp(
    isDesktop: Boolean = false,
    desktopControls: DesktopControls = DesktopControls(),
    configStore: ConfigStore = remember { createConfigStore() },
    translationService: TranslationService = remember { TranslationService() },
    onConfigChanged: (AppConfig) -> Unit = {},
) {
    var config by remember { mutableStateOf(configStore.load()) }
    var sourceText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }
    var statusMessage by remember {
        mutableStateOf(
            if (!config.hasRequiredCredentials()) "点右上角 ⚙ Key 配置密钥即可开始" else "准备就绪 ✨"
        )
    }
    var isError by remember { mutableStateOf(!config.hasRequiredCredentials()) }
    var showSettings by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }

    val basePalette = if (config.isDarkTheme) DarkPalette else LightPalette
    val palette = if (isDesktop) {
        val a = config.opacity.coerceIn(0.2f, 1f)
        basePalette.copy(
            bg = basePalette.bg.copy(alpha = a),
            card = basePalette.card.copy(alpha = (a * 0.95f).coerceIn(0.15f, 1f)),
            cardOut = basePalette.cardOut.copy(alpha = (a * 0.92f).coerceIn(0.15f, 1f)),
            pill = basePalette.pill.copy(alpha = (a * 0.95f).coerceIn(0.25f, 1f)),
            pinBg = basePalette.pinBg.copy(alpha = (a * 0.95f).coerceIn(0.3f, 1f)),
            border = basePalette.border.copy(alpha = (a * 0.9f).coerceIn(0.2f, 1f)),
        )
    } else {
        basePalette
    }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var debounceJob by remember { mutableStateOf<Job?>(null) }

    fun updateConfig(newConfig: AppConfig) {
        config = newConfig
        configStore.save(newConfig)
        onConfigChanged(newConfig)
    }

    fun triggerTranslate(input: String = sourceText) {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) {
            statusMessage = "先输入或粘贴点内容吧"
            isError = true
            return
        }
        if (!config.hasRequiredCredentials()) {
            statusMessage = "请先配置 ${config.provider.displayName} 密钥"
            isError = true
            showSettings = true
            return
        }
        scope.launch {
            isTranslating = true
            isError = false
            statusMessage = "正在翻译中..."
            try {
                val res = translationService.translate(
                    text = cleaned,
                    config = config,
                )
                targetText = res.tgtText
                val fromName = SUPPORTED_LANGUAGES.find { it.code == res.fromLang }?.label ?: res.fromLang
                val toName = SUPPORTED_LANGUAGES.find { it.code == res.toLang }?.label ?: res.toLang
                statusMessage = "✨ ${config.provider.displayName} · $fromName → $toName"
                isError = false
            } catch (e: TranslationException) {
                statusMessage = e.message ?: "翻译失败"
                isError = true
            } finally {
                isTranslating = false
            }
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1500)
            copiedFeedback = false
        }
    }

    MaterialTheme {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isDesktop) Modifier.safeDrawingPadding() else Modifier),
            shape = if (isDesktop) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp),
            color = palette.bg,
            border = if (isDesktop) BorderStroke(1.dp, palette.border) else null,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isDesktop) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isDesktop) 6.dp else 8.dp),
            ) {
                // Header
                desktopControls.headerContainer {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProviderDropdown(
                            selected = config.provider,
                            palette = palette,
                            prefix = "✨ ",
                            onSelect = { nextProvider ->
                                val updated = config.copy(provider = nextProvider)
                                updateConfig(updated)
                                if (!updated.hasRequiredCredentials()) {
                                    isError = true
                                    statusMessage = "请先配置 ${nextProvider.displayName} 密钥"
                                    showSettings = true
                                } else {
                                    isError = false
                                    statusMessage = "已切换至 ${nextProvider.displayName} ✨"
                                }
                            },
                        )
                        Spacer(Modifier.weight(1f))

                        if (isDesktop) {
                            PillChip(
                                text = if (config.isPinned) "📌 已置顶" else "📌 置顶",
                                bg = if (config.isPinned) palette.pinBg else palette.pill,
                                fg = if (config.isPinned) palette.pinFg else palette.muted,
                                onClick = {
                                    updateConfig(config.copy(isPinned = !config.isPinned))
                                    desktopControls.onTogglePin()
                                },
                            )
                            Spacer(Modifier.width(5.dp))
                        }

                        PillChip(
                            text = "⚙ Key",
                            bg = palette.pill,
                            fg = palette.text,
                            onClick = { showSettings = !showSettings },
                        )
                        Spacer(Modifier.width(5.dp))

                        PillChip(
                            text = if (config.isDarkTheme) "☀️" else "🌙",
                            bg = palette.pill,
                            fg = palette.text,
                            onClick = { updateConfig(config.copy(isDarkTheme = !config.isDarkTheme)) },
                        )

                        if (isDesktop) {
                            Spacer(Modifier.width(5.dp))
                            PillChip(
                                text = if (desktopControls.isMiniMode) "▴" else "▾",
                                bg = palette.pill,
                                fg = palette.muted,
                                onClick = desktopControls.onToggleMiniMode,
                            )
                            Spacer(Modifier.width(5.dp))
                            PillChip(
                                text = "✕",
                                bg = palette.pill,
                                fg = palette.muted,
                                onClick = desktopControls.onClose,
                            )
                        }
                    }
                }

                if (!isDesktop || !desktopControls.isMiniMode) {
                    // Inline Settings Drawer
                    AnimatedVisibility(visible = showSettings) {
                        ApiKeyDrawer(
                            config = config,
                            palette = palette,
                            onSave = { updated ->
                                updateConfig(updated)
                                showSettings = false
                                isError = !updated.hasRequiredCredentials()
                                statusMessage = if (updated.hasRequiredCredentials()) {
                                    "${updated.provider.displayName} 配置已保存 ✨"
                                } else {
                                    "请先配置 ${updated.provider.displayName} 密钥"
                                }
                            },
                        )
                    }

                    // Language & Mode Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LanguageDropdown(
                            selectedCode = config.fromLang,
                            options = SUPPORTED_LANGUAGES,
                            palette = palette,
                            onSelect = { updateConfig(config.copy(fromLang = it)) },
                        )
                        Spacer(Modifier.width(4.dp))
                        PillChip(
                            text = "⇄",
                            bg = palette.pill,
                            fg = palette.text,
                            onClick = {
                                if (config.fromLang != "auto") {
                                    updateConfig(
                                        config.copy(fromLang = config.toLang, toLang = config.fromLang)
                                    )
                                }
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        LanguageDropdown(
                            selectedCode = config.toLang,
                            options = TARGET_LANGUAGES,
                            palette = palette,
                            onSelect = { updateConfig(config.copy(toLang = it)) },
                        )

                        Spacer(Modifier.weight(1f))

                        PillChip(
                            text = if (config.autoTranslate) "⚡自动开" else "⚡自动",
                            bg = if (config.autoTranslate) palette.pinBg else palette.pill,
                            fg = if (config.autoTranslate) palette.pinFg else palette.muted,
                            onClick = { updateConfig(config.copy(autoTranslate = !config.autoTranslate)) },
                        )

                        if (isDesktop) {
                            Spacer(Modifier.width(4.dp))
                            PillChip(
                                text = "💧${(config.opacity * 100).roundToInt()}%",
                                bg = palette.pill,
                                fg = palette.muted,
                                onClick = {
                                    val levels = listOf(1.0f, 0.90f, 0.75f, 0.60f, 0.45f, 0.30f)
                                    val next = levels.firstOrNull { config.opacity >= it - 0.03f }
                                        ?.let { levels[(levels.indexOf(it) + 1) % levels.size] }
                                        ?: levels.first()
                                    updateConfig(config.copy(opacity = next))
                                    desktopControls.onCycleOpacity()
                                },
                            )
                        }
                    }

                    // Source Input Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(if (isDesktop) 8.dp else 10.dp)) {
                            if (sourceText.isEmpty()) {
                                Text(
                                    text = "输入或粘贴想翻译的内容...",
                                    color = palette.muted.copy(alpha = 0.7f),
                                    fontSize = 14.sp,
                                )
                            }
                            BasicTextField(
                                value = sourceText,
                                onValueChange = { updated ->
                                    sourceText = updated
                                    if (config.autoTranslate) {
                                        debounceJob?.cancel()
                                        if (updated.isNotBlank()) {
                                            debounceJob = scope.launch {
                                                delay(650)
                                                triggerTranslate(updated)
                                            }
                                        }
                                    }
                                },
                                textStyle = TextStyle(
                                    color = palette.text,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onPreviewKeyEvent { event ->
                                        if (
                                            event.type == KeyEventType.KeyDown &&
                                            event.key == Key.Enter &&
                                            (event.isCtrlPressed || event.isMetaPressed)
                                        ) {
                                            triggerTranslate()
                                            true
                                        } else {
                                            false
                                        }
                                    },
                            )
                        }
                    }

                    // Action Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isTranslating) palette.accent.copy(alpha = 0.6f) else palette.accent)
                                .clickable(enabled = !isTranslating) { triggerTranslate() }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isTranslating) "翻译中..." else "翻译",
                                color = palette.accentFg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Spacer(Modifier.width(5.dp))
                        PillChip(
                            text = "📋 贴入即译",
                            bg = palette.pill,
                            fg = palette.text,
                            onClick = {
                                val clip = clipboard.getText()?.text.orEmpty()
                                if (clip.isBlank()) {
                                    statusMessage = "剪贴板里没有文本"
                                    isError = true
                                } else {
                                    sourceText = clip
                                    triggerTranslate(clip)
                                }
                            },
                        )

                        Spacer(Modifier.width(5.dp))
                        PillChip(
                            text = "清空",
                            bg = palette.pill,
                            fg = palette.muted,
                            onClick = {
                                sourceText = ""
                                targetText = ""
                                isError = false
                                statusMessage = "已清空"
                            },
                        )

                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${sourceText.trim().length}/$NIUTRANS_MAX_CHARS",
                            color = if (sourceText.trim().length > NIUTRANS_MAX_CHARS) palette.error else palette.muted,
                            fontSize = 11.sp,
                        )
                    }

                    // Output Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = palette.cardOut,
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(if (isDesktop) 8.dp else 10.dp),
                        ) {
                            Text(
                                text = targetText,
                                color = palette.text,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    }

                    // Bottom Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = statusMessage,
                            color = if (isError) palette.error else palette.muted,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        PillChip(
                            text = if (copiedFeedback) "✓ 已复制!" else "📋 复制译文",
                            bg = if (copiedFeedback) palette.pinBg else palette.pill,
                            fg = if (copiedFeedback) palette.pinFg else palette.text,
                            onClick = {
                                if (targetText.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(targetText))
                                    copiedFeedback = true
                                } else {
                                    statusMessage = "还没有可复制的译文"
                                    isError = true
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillChip(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LanguageDropdown(
    selectedCode: String,
    options: List<LanguageOption>,
    palette: AppPalette,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = options.find { it.code == selectedCode }?.label ?: selectedCode

    Box {
        PillChip(
            text = "$currentLabel ▾",
            bg = palette.card,
            fg = palette.text,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.card),
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = palette.text, fontSize = 13.sp) },
                    onClick = {
                        expanded = false
                        onSelect(option.code)
                    },
                )
            }
        }
    }
}

@Composable
private fun ProviderDropdown(
    selected: TranslationProvider,
    palette: AppPalette,
    prefix: String = "",
    onSelect: (TranslationProvider) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        PillChip(
            text = "$prefix${selected.displayName} ▾",
            bg = palette.pinBg,
            fg = palette.pinFg,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.card),
        ) {
            TranslationProvider.entries.forEach { provider ->
                DropdownMenuItem(
                    text = {
                        val suffix = if (provider.requiresKey) "" else " (免Key)"
                        Text("${provider.displayName}$suffix", color = palette.text, fontSize = 13.sp)
                    },
                    onClick = {
                        expanded = false
                        onSelect(provider)
                    },
                )
            }
        }
    }
}

@Composable
private fun ApiKeyDrawer(
    config: AppConfig,
    palette: AppPalette,
    onSave: (AppConfig) -> Unit,
) {
    var provider by remember(config.provider) { mutableStateOf(config.provider) }
    var niuKey by remember(config.apiKey) { mutableStateOf(config.apiKey) }
    var deeplKey by remember(config.deeplApiKey) { mutableStateOf(config.deeplApiKey) }
    var baiduId by remember(config.baiduAppId) { mutableStateOf(config.baiduAppId) }
    var baiduSecret by remember(config.baiduSecret) { mutableStateOf(config.baiduSecret) }
    var tencentId by remember(config.tencentSecretId) { mutableStateOf(config.tencentSecretId) }
    var tencentKey by remember(config.tencentSecretKey) { mutableStateOf(config.tencentSecretKey) }
    var showKey by remember { mutableStateOf(false) }

    fun buildUpdatedConfig(): AppConfig = config.copy(
        provider = provider,
        apiKey = niuKey.trim(),
        deeplApiKey = deeplKey.trim(),
        baiduAppId = baiduId.trim(),
        baiduSecret = baiduSecret.trim(),
        tencentSecretId = tencentId.trim(),
        tencentSecretKey = tencentKey.trim(),
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "🔑 ${provider.displayName} 凭据配置：",
                    color = palette.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                ProviderDropdown(
                    selected = provider,
                    palette = palette,
                    onSelect = { provider = it },
                )
            }

            when (provider) {
                TranslationProvider.NIUTRANS -> {
                    CredentialInputRow(
                        value = niuKey,
                        placeholder = "粘贴你的 NiuTrans apikey",
                        showValue = showKey,
                        palette = palette,
                        onValueChange = { niuKey = it },
                        trailing = {
                            PillChip("👁", palette.pill, palette.text) { showKey = !showKey }
                            PillChip("保存", palette.accent, palette.accentFg) { onSave(buildUpdatedConfig()) }
                        },
                    )
                }

                TranslationProvider.DEEPL -> {
                    CredentialInputRow(
                        value = deeplKey,
                        placeholder = "粘贴 DeepL Key（:fx 免费版自动识别）",
                        showValue = showKey,
                        palette = palette,
                        onValueChange = { deeplKey = it },
                        trailing = {
                            PillChip("👁", palette.pill, palette.text) { showKey = !showKey }
                            PillChip("保存", palette.accent, palette.accentFg) { onSave(buildUpdatedConfig()) }
                        },
                    )
                }

                TranslationProvider.BAIDU -> {
                    CredentialInputRow(
                        value = baiduId,
                        placeholder = "百度翻译 APP ID",
                        showValue = true,
                        palette = palette,
                        onValueChange = { baiduId = it },
                    )
                    CredentialInputRow(
                        value = baiduSecret,
                        placeholder = "百度翻译密钥 (Secret)",
                        showValue = showKey,
                        palette = palette,
                        onValueChange = { baiduSecret = it },
                        trailing = {
                            PillChip("👁", palette.pill, palette.text) { showKey = !showKey }
                            PillChip("保存", palette.accent, palette.accentFg) { onSave(buildUpdatedConfig()) }
                        },
                    )
                }

                TranslationProvider.TENCENT -> {
                    CredentialInputRow(
                        value = tencentId,
                        placeholder = "腾讯云 SecretId",
                        showValue = true,
                        palette = palette,
                        onValueChange = { tencentId = it },
                    )
                    CredentialInputRow(
                        value = tencentKey,
                        placeholder = "腾讯云 SecretKey",
                        showValue = showKey,
                        palette = palette,
                        onValueChange = { tencentKey = it },
                        trailing = {
                            PillChip("👁", palette.pill, palette.text) { showKey = !showKey }
                            PillChip("保存", palette.accent, palette.accentFg) { onSave(buildUpdatedConfig()) }
                        },
                    )
                }

                TranslationProvider.GOOGLE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Google 翻译免 Key 直接使用（国内环境可能需要代理）",
                            color = palette.muted,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        PillChip("启用", palette.accent, palette.accentFg) { onSave(buildUpdatedConfig()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CredentialInputRow(
    value: String,
    placeholder: String,
    showValue: Boolean,
    palette: AppPalette,
    onValueChange: (String) -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.bg)
                .padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
            if (value.isEmpty()) {
                Text(placeholder, color = palette.muted, fontSize = 12.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (showValue) VisualTransformation.None else PasswordVisualTransformation(),
                textStyle = TextStyle(color = palette.text, fontSize = 13.sp),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        trailing()
    }
}
