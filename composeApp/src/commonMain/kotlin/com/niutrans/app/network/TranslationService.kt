package com.niutrans.app.network

import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.NIUTRANS_MAX_CHARS
import com.niutrans.app.model.TranslationProvider
import com.niutrans.app.model.TranslationResult
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.random.Random

private const val DEEPL_FREE_URL = "https://api-free.deepl.com/v2/translate"
private const val DEEPL_PRO_URL = "https://api.deepl.com/v2/translate"
private const val BAIDU_URL = "https://fanyi-api.baidu.com/api/trans/vip/translate"
private const val TENCENT_HOST = "tmt.tencentcloudapi.com"
private const val TENCENT_URL = "https://$TENCENT_HOST/"
private const val GOOGLE_URL = "https://translate.googleapis.com/translate_a/single"

@Serializable
private data class DeepLResponse(
    val translations: List<DeepLTranslationItem> = emptyList(),
    val message: String? = null,
)

@Serializable
private data class DeepLTranslationItem(
    @SerialName("detected_source_language") val detectedSourceLanguage: String? = null,
    val text: String? = null,
)

@Serializable
private data class BaiduResponse(
    val from: String? = null,
    val to: String? = null,
    @SerialName("trans_result") val transResult: List<BaiduTransItem> = emptyList(),
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("error_msg") val errorMsg: String? = null,
)

@Serializable
private data class BaiduTransItem(
    val src: String? = null,
    val dst: String? = null,
)

class TranslationService(
    private val httpClient: HttpClient = NiuTransClient.createDefaultHttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val niuTransClient = NiuTransClient(httpClient)

    suspend fun translate(
        text: String,
        config: AppConfig,
    ): TranslationResult {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            throw TranslationException("先输入或粘贴点内容吧")
        }
        if (cleaned.length > NIUTRANS_MAX_CHARS) {
            throw TranslationException("单次最多支持 $NIUTRANS_MAX_CHARS 字符（当前 ${cleaned.length}）")
        }

        return when (config.provider) {
            TranslationProvider.NIUTRANS -> niuTransClient.translate(
                text = cleaned,
                apiKey = config.apiKey,
                fromLang = config.fromLang,
                toLang = config.toLang,
            )

            TranslationProvider.DEEPL -> translateDeepL(
                text = cleaned,
                apiKey = config.deeplApiKey,
                fromLang = config.fromLang,
                toLang = config.toLang,
            )

            TranslationProvider.BAIDU -> translateBaidu(
                text = cleaned,
                appId = config.baiduAppId,
                secret = config.baiduSecret,
                fromLang = config.fromLang,
                toLang = config.toLang,
            )

            TranslationProvider.TENCENT -> translateTencent(
                text = cleaned,
                secretId = config.tencentSecretId,
                secretKey = config.tencentSecretKey,
                fromLang = config.fromLang,
                toLang = config.toLang,
            )

            TranslationProvider.GOOGLE -> translateGoogle(
                text = cleaned,
                fromLang = config.fromLang,
                toLang = config.toLang,
            )
        }
    }

    private suspend fun translateDeepL(
        text: String,
        apiKey: String,
        fromLang: String,
        toLang: String,
    ): TranslationResult {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw TranslationException("请先配置 DeepL API Key")
        }
        val endpoint = if (cleanKey.endsWith(":fx")) DEEPL_FREE_URL else DEEPL_PRO_URL
        val bodyJson = buildJsonObject {
            putJsonArray("text") { add(JsonPrimitive(text)) }
            put("target_lang", mapToDeepL(toLang, isTarget = true))
            if (fromLang != "auto") {
                put("source_lang", mapToDeepL(fromLang, isTarget = false))
            }
        }.toString()

        val response = executeRequest {
            httpClient.post(endpoint) {
                header(HttpHeaders.Authorization, "DeepL-Auth-Key $cleanKey")
                contentType(ContentType.Application.Json)
                setBody(bodyJson)
            }
        }
        return parseDeepLResponse(response.bodyAsText(), response.status.isSuccess(), response.status.value, fromLang, toLang)
    }

    internal fun parseDeepLResponse(
        rawJson: String,
        isSuccess: Boolean,
        statusCode: Int,
        fallbackFrom: String,
        fallbackTo: String,
    ): TranslationResult {
        val parsed = try {
            json.decodeFromString<DeepLResponse>(rawJson)
        } catch (e: Exception) {
            throw TranslationException("DeepL 返回了无效数据 (HTTP $statusCode)")
        }
        if (!isSuccess || !parsed.message.isNullOrBlank()) {
            throw TranslationException("DeepL 翻译失败 [$statusCode]: ${parsed.message ?: "请检查 API Key"}")
        }
        val item = parsed.translations.firstOrNull()
        val target = item?.text ?: throw TranslationException("DeepL 未返回译文")
        val detectedFrom = item.detectedSourceLanguage?.let(::mapFromDeepL) ?: fallbackFrom
        return TranslationResult(tgtText = target, fromLang = detectedFrom, toLang = fallbackTo)
    }

    private suspend fun translateBaidu(
        text: String,
        appId: String,
        secret: String,
        fromLang: String,
        toLang: String,
    ): TranslationResult {
        val cleanAppId = appId.trim()
        val cleanSecret = secret.trim()
        if (cleanAppId.isEmpty() || cleanSecret.isEmpty()) {
            throw TranslationException("请先配置百度翻译 APP ID 和密钥")
        }
        val salt = Random.nextInt(100000, 999999).toString()
        val sign = CryptoUtils.md5Hex("$cleanAppId$text$salt$cleanSecret")
        val response = executeRequest {
            httpClient.post(BAIDU_URL) {
                setBody(
                    FormDataContent(
                        Parameters.build {
                            append("q", text)
                            append("from", mapToBaidu(fromLang))
                            append("to", mapToBaidu(toLang))
                            append("appid", cleanAppId)
                            append("salt", salt)
                            append("sign", sign)
                        }
                    )
                )
            }
        }
        return parseBaiduResponse(response.bodyAsText(), fromLang, toLang)
    }

    internal fun parseBaiduResponse(
        rawJson: String,
        fallbackFrom: String,
        fallbackTo: String,
    ): TranslationResult {
        val parsed = try {
            json.decodeFromString<BaiduResponse>(rawJson)
        } catch (e: Exception) {
            throw TranslationException("百度翻译返回了无效数据")
        }
        if (!parsed.errorCode.isNullOrBlank()) {
            throw TranslationException(
                "百度翻译失败 [${parsed.errorCode}]: ${parsed.errorMsg ?: "未知错误"}",
                parsed.errorCode,
            )
        }
        if (parsed.transResult.isEmpty()) {
            throw TranslationException("百度翻译未返回译文")
        }
        val target = parsed.transResult.mapNotNull { it.dst }.joinToString("\n")
        return TranslationResult(
            tgtText = target,
            fromLang = parsed.from?.let(::mapFromBaidu) ?: fallbackFrom,
            toLang = parsed.to?.let(::mapFromBaidu) ?: fallbackTo,
        )
    }

    private suspend fun translateTencent(
        text: String,
        secretId: String,
        secretKey: String,
        fromLang: String,
        toLang: String,
    ): TranslationResult {
        val cleanId = secretId.trim()
        val cleanKey = secretKey.trim()
        if (cleanId.isEmpty() || cleanKey.isEmpty()) {
            throw TranslationException("请先配置腾讯翻译 SecretId 和 SecretKey")
        }

        val timestamp = currentEpochSeconds()
        val payload = buildJsonObject {
            put("SourceText", text)
            put("Source", mapToTencent(fromLang))
            put("Target", mapToTencent(toLang))
            put("ProjectId", 0)
        }.toString()

        val authorization = buildTencentAuthorization(
            secretId = cleanId,
            secretKey = cleanKey,
            payload = payload,
            timestamp = timestamp,
        )

        val response = executeRequest {
            httpClient.post(TENCENT_URL) {
                header(HttpHeaders.Host, TENCENT_HOST)
                header(HttpHeaders.Authorization, authorization)
                header("X-TC-Action", "TextTranslate")
                header("X-TC-Version", "2018-03-21")
                header("X-TC-Region", "ap-beijing")
                header("X-TC-Timestamp", timestamp.toString())
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        }
        return parseTencentResponse(response.bodyAsText(), fromLang, toLang)
    }

    internal fun buildTencentAuthorization(
        secretId: String,
        secretKey: String,
        payload: String,
        timestamp: Long,
    ): String {
        val service = "tmt"
        val date = CryptoUtils.utcDateFromEpochSeconds(timestamp)
        val canonicalHeaders = "content-type:application/json; charset=utf-8\nhost:$TENCENT_HOST\n"
        val signedHeaders = "content-type;host"
        val hashedPayload = CryptoUtils.sha256Hex(payload)
        val canonicalRequest = "POST\n/\n\n$canonicalHeaders\n$signedHeaders\n$hashedPayload"

        val credentialScope = "$date/$service/tc3_request"
        val hashedCanonicalRequest = CryptoUtils.sha256Hex(canonicalRequest)
        val stringToSign = "TC3-HMAC-SHA256\n$timestamp\n$credentialScope\n$hashedCanonicalRequest"

        val secretDate = CryptoUtils.hmacSha256("TC3$secretKey".encodeToByteArray(), date.encodeToByteArray())
        val secretService = CryptoUtils.hmacSha256(secretDate, service.encodeToByteArray())
        val secretSigning = CryptoUtils.hmacSha256(secretService, "tc3_request".encodeToByteArray())
        val signature = CryptoUtils.toHex(CryptoUtils.hmacSha256(secretSigning, stringToSign.encodeToByteArray()))

        return "TC3-HMAC-SHA256 Credential=$secretId/$credentialScope, SignedHeaders=$signedHeaders, Signature=$signature"
    }

    internal fun parseTencentResponse(
        rawJson: String,
        fallbackFrom: String,
        fallbackTo: String,
    ): TranslationResult {
        val root = try {
            json.parseToJsonElement(rawJson).jsonObject["Response"]?.jsonObject
                ?: throw TranslationException("腾讯翻译返回格式异常")
        } catch (e: TranslationException) {
            throw e
        } catch (e: Exception) {
            throw TranslationException("腾讯翻译返回了无效数据")
        }

        val errorObj = root["Error"]?.jsonObject
        if (errorObj != null) {
            val code = errorObj["Code"]?.jsonPrimitive?.content ?: "Unknown"
            val msg = errorObj["Message"]?.jsonPrimitive?.content ?: "未知错误"
            throw TranslationException("腾讯翻译失败 [$code]: $msg", code)
        }

        val target = root["TargetText"]?.jsonPrimitive?.content
            ?: throw TranslationException("腾讯翻译未返回译文")
        val from = root["Source"]?.jsonPrimitive?.content?.let(::mapFromTencent) ?: fallbackFrom
        val to = root["Target"]?.jsonPrimitive?.content?.let(::mapFromTencent) ?: fallbackTo
        return TranslationResult(tgtText = target, fromLang = from, toLang = to)
    }

    private suspend fun translateGoogle(
        text: String,
        fromLang: String,
        toLang: String,
    ): TranslationResult {
        val response = executeRequest {
            httpClient.get(GOOGLE_URL) {
                parameter("client", "gtx")
                parameter("sl", mapToGoogle(fromLang))
                parameter("tl", mapToGoogle(toLang))
                parameter("dt", "t")
                parameter("q", text)
            }
        }
        return parseGoogleResponse(response.bodyAsText(), response.status.isSuccess(), response.status.value, fromLang, toLang)
    }

    internal fun parseGoogleResponse(
        rawJson: String,
        isSuccess: Boolean,
        statusCode: Int,
        fallbackFrom: String,
        fallbackTo: String,
    ): TranslationResult {
        if (!isSuccess) {
            throw TranslationException("Google 翻译请求失败 [HTTP $statusCode]")
        }
        val array = try {
            json.parseToJsonElement(rawJson).jsonArray
        } catch (e: Exception) {
            throw TranslationException("Google 翻译返回了无效数据（可能需要代理或触发限流）")
        }
        val segments = array.getOrNull(0) as? JsonArray
            ?: throw TranslationException("Google 翻译未返回译文")
        val target = buildString {
            for (segment in segments) {
                val part = (segment as? JsonArray)?.getOrNull(0)?.jsonPrimitive?.content
                if (part != null) append(part)
            }
        }
        if (target.isEmpty()) {
            throw TranslationException("Google 翻译未返回译文")
        }
        val detectedFrom = (array.getOrNull(2) as? JsonPrimitive)?.content?.let(::mapFromGoogle) ?: fallbackFrom
        return TranslationResult(tgtText = target, fromLang = detectedFrom, toLang = fallbackTo)
    }

    private suspend inline fun executeRequest(block: () -> HttpResponse): HttpResponse =
        try {
            block()
        } catch (e: Exception) {
            throw TranslationException("网络请求失败: ${e.message ?: "请检查网络连接"}")
        }

    private fun mapToDeepL(code: String, isTarget: Boolean): String = when (code) {
        "zh" -> if (isTarget) "ZH-HANS" else "ZH"
        "cht" -> if (isTarget) "ZH-HANT" else "ZH"
        "en" -> if (isTarget) "EN-US" else "EN"
        else -> code.uppercase()
    }

    private fun mapFromDeepL(code: String): String = when (code.uppercase()) {
        "ZH", "ZH-HANS" -> "zh"
        "ZH-HANT" -> "cht"
        "EN", "EN-US", "EN-GB" -> "en"
        else -> code.lowercase()
    }

    private fun mapToBaidu(code: String): String = when (code) {
        "ja" -> "jp"
        "ko" -> "kor"
        "fr" -> "fra"
        "es" -> "spa"
        else -> code
    }

    private fun mapFromBaidu(code: String): String = when (code) {
        "jp" -> "ja"
        "kor" -> "ko"
        "fra" -> "fr"
        "spa" -> "es"
        else -> code
    }

    private fun mapToTencent(code: String): String = when (code) {
        "cht" -> "zh-TW"
        else -> code
    }

    private fun mapFromTencent(code: String): String = when (code) {
        "zh-TW" -> "cht"
        else -> code
    }

    private fun mapToGoogle(code: String): String = when (code) {
        "zh" -> "zh-CN"
        "cht" -> "zh-TW"
        else -> code
    }

    private fun mapFromGoogle(code: String): String = when (code.lowercase()) {
        "zh-cn", "zh" -> "zh"
        "zh-tw", "zh-hk" -> "cht"
        else -> code.lowercase()
    }
}
