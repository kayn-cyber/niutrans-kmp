package com.niutrans.app

import com.niutrans.app.model.AppConfig
import com.niutrans.app.model.TranslationProvider
import com.niutrans.app.network.CryptoUtils
import com.niutrans.app.network.TranslationException
import com.niutrans.app.network.TranslationService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TranslationServiceTest {
    private val service = TranslationService()

    @Test
    fun cryptoVectorsMatchStandard() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", CryptoUtils.md5Hex("abc"))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            CryptoUtils.sha256Hex("abc"),
        )
        // RFC 4231 Test Case 2: key="Jefe", data="what do ya want for nothing?"
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            CryptoUtils.toHex(
                CryptoUtils.hmacSha256(
                    "Jefe".encodeToByteArray(),
                    "what do ya want for nothing?".encodeToByteArray(),
                ),
            ),
        )
        assertEquals("1970-01-01", CryptoUtils.utcDateFromEpochSeconds(0L))
        assertEquals("2019-02-25", CryptoUtils.utcDateFromEpochSeconds(1551110400L))
    }

    @Test
    fun parseDeepLSuccessAndError() {
        val ok = """{"translations":[{"detected_source_language":"EN","text":"你好，世界"}]}"""
        val res = service.parseDeepLResponse(ok, isSuccess = true, statusCode = 200, "auto", "zh")
        assertEquals("你好，世界", res.tgtText)
        assertEquals("en", res.fromLang)

        val err = """{"message":"Quota exceeded"}"""
        assertFailsWith<TranslationException> {
            service.parseDeepLResponse(err, isSuccess = false, statusCode = 456, "auto", "zh")
        }
    }

    @Test
    fun parseBaiduSuccessAndError() {
        val ok = """{"from":"en","to":"jp","trans_result":[{"src":"hello","dst":"こんにちは"}]}"""
        val res = service.parseBaiduResponse(ok, "auto", "ja")
        assertEquals("こんにちは", res.tgtText)
        assertEquals("en", res.fromLang)
        assertEquals("ja", res.toLang)

        val err = """{"error_code":"54003","error_msg":"Invalid Access Limit"}"""
        val ex = assertFailsWith<TranslationException> {
            service.parseBaiduResponse(err, "auto", "zh")
        }
        assertEquals("54003", ex.errorCode)
    }

    @Test
    fun parseTencentSuccessAndError() {
        val ok = """{"Response":{"TargetText":"你好","Source":"en","Target":"zh-TW","RequestId":"req-1"}}"""
        val res = service.parseTencentResponse(ok, "auto", "cht")
        assertEquals("你好", res.tgtText)
        assertEquals("en", res.fromLang)
        assertEquals("cht", res.toLang)

        val err = """{"Response":{"Error":{"Code":"AuthFailure.SignatureFailure","Message":"bad sig"}}}"""
        val ex = assertFailsWith<TranslationException> {
            service.parseTencentResponse(err, "auto", "zh")
        }
        assertEquals("AuthFailure.SignatureFailure", ex.errorCode)
    }

    @Test
    fun parseGoogleMultiSegmentSuccess() {
        val ok = """[[["你好","Hello",null,null,10],["世界"," world",null,null,10]],null,"en"]"""
        val res = service.parseGoogleResponse(ok, isSuccess = true, statusCode = 200, "auto", "zh")
        assertEquals("你好世界", res.tgtText)
        assertEquals("en", res.fromLang)
    }

    @Test
    fun requiredCredentialsCheckPerProvider() {
        val empty = AppConfig()
        assertFalse(empty.hasRequiredCredentials(TranslationProvider.NIUTRANS))
        assertFalse(empty.hasRequiredCredentials(TranslationProvider.DEEPL))
        assertFalse(empty.hasRequiredCredentials(TranslationProvider.BAIDU))
        assertFalse(empty.hasRequiredCredentials(TranslationProvider.TENCENT))
        assertTrue(empty.hasRequiredCredentials(TranslationProvider.GOOGLE))

        val partialBaidu = empty.copy(baiduAppId = "123")
        assertFalse(partialBaidu.hasRequiredCredentials(TranslationProvider.BAIDU))
        assertTrue(partialBaidu.copy(baiduSecret = "sec").hasRequiredCredentials(TranslationProvider.BAIDU))
    }
}
