package com.wildcreator.sonorus.protocol

import com.wildcreator.sonorus.data.remote.protocol.AnthropicAdapter
import com.wildcreator.sonorus.data.remote.protocol.GeminiAdapter
import com.wildcreator.sonorus.data.remote.protocol.OpenAiCompatAdapter
import com.wildcreator.sonorus.data.remote.protocol.TOKEN_DANCE_MODELS_URL
import com.wildcreator.sonorus.domain.agent.UnifiedChatRequest
import com.wildcreator.sonorus.domain.agent.UnifiedMessage
import com.wildcreator.sonorus.domain.agent.UnifiedRole
import com.wildcreator.sonorus.domain.model.ProviderPreset
import com.wildcreator.sonorus.domain.model.ProviderProtocol
import com.wildcreator.sonorus.domain.model.isTokenDanceUrl
import com.wildcreator.sonorus.testJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * TokenDance 网关接入：预设地址、归因头、统一模型目录与按协议过滤。
 * 请求构造与解析都是纯函数，无需设备或网络。
 */
class TokenDanceIntegrationTest {

    private lateinit var openAi: OpenAiCompatAdapter
    private lateinit var anthropic: AnthropicAdapter
    private lateinit var gemini: GeminiAdapter

    /** 预设里 OpenAI 协议对应的网关地址 */
    private val gateway = ProviderPreset.TOKENDANCE.baseUrlByProtocol.getValue(ProviderProtocol.OPENAI)

    @Before
    fun setUp() {
        openAi = OpenAiCompatAdapter(testJson)
        anthropic = AnthropicAdapter(testJson)
        gemini = GeminiAdapter(testJson)
    }

    // ---------- 地址识别 ----------

    @Test
    fun 地址识别_三种协议路径都认() {
        assertTrue(isTokenDanceUrl("https://tokendance.space/gateway"))
        assertTrue(isTokenDanceUrl("https://tokendance.space/gateway/v1"))
        assertTrue(isTokenDanceUrl("https://tokendance.space/gateway/v1beta"))
        assertTrue(isTokenDanceUrl(" https://tokendance.space/gateway/v1/ "))
        assertFalse(isTokenDanceUrl("https://api.openai.com/v1"))
        assertFalse(isTokenDanceUrl("https://tokendance.space/gateway/other"))
    }

    // ---------- 预设 ----------

    @Test
    fun 预设_三协议地址齐全且默认OpenAI() {
        val preset = ProviderPreset.TOKENDANCE
        assertEquals(ProviderProtocol.OPENAI, preset.defaultProtocol)
        assertEquals("https://tokendance.space/gateway/v1", preset.baseUrlByProtocol[ProviderProtocol.OPENAI])
        assertEquals("https://tokendance.space/gateway", preset.baseUrlByProtocol[ProviderProtocol.ANTHROPIC])
        assertEquals("https://tokendance.space/gateway", preset.baseUrlByProtocol[ProviderProtocol.GEMINI])
        // 预设自带本应用的 App URL，套用后无需手填即可归因
        assertEquals("https://tokendance.space/apps/01MA7MFWKBEZ3ZTE3BDTSZZJST", preset.defaultAppUrl)
    }

    // ---------- 模型目录统一入口 ----------

    @Test
    fun 模型目录_TokenDance下三种协议都走统一入口() {
        val cases = listOf(
            openAi to "https://tokendance.space/gateway/v1",
            anthropic to "https://tokendance.space/gateway",
            gemini to "https://tokendance.space/gateway"
        )
        for ((adapter, base) in cases) {
            val request = adapter.modelsRequest(base, "sk-td")
            assertEquals(TOKEN_DANCE_MODELS_URL, request.url.toString())
        }
    }

    @Test
    fun 模型目录_非TokenDance保持各协议默认路径() {
        assertEquals(
            "https://api.openai.com/v1/models",
            openAi.modelsRequest("https://api.openai.com/v1", "k").url.toString()
        )
        assertEquals(
            "https://api.anthropic.com/v1/models",
            anthropic.modelsRequest("https://api.anthropic.com/v1", "k").url.toString()
        )
    }

    // ---------- 归因头 ----------

    @Test
    fun 归因头_配置了appUrl时带X_App_URL() {
        val chat = openAi.chatRequest(gateway, "sk-td", sampleRequest(), appUrl = "app://sonorus")
        assertEquals("app://sonorus", chat.header("X-App-URL"))
        val models = openAi.modelsRequest(gateway, "k", appUrl = "app://sonorus")
        assertEquals("app://sonorus", models.header("X-App-URL"))
    }

    @Test
    fun 归因头_未配置则不发送() {
        val request = openAi.chatRequest(gateway, "sk-td", sampleRequest())
        assertNull(request.header("X-App-URL"))
    }

    @Test
    fun 归因头_非TokenDance网关不发送() {
        val request = openAi.chatRequest(
            "https://api.openai.com/v1", "sk", sampleRequest(), appUrl = "app://x"
        )
        assertNull(request.header("X-App-URL"))
    }

    @Test
    fun 归因头_三协议聊天请求都带() {
        val a = anthropic.chatRequest(
            ProviderPreset.TOKENDANCE.baseUrlByProtocol.getValue(ProviderProtocol.ANTHROPIC),
            "k", sampleRequest(), appUrl = "app://sonorus"
        )
        val g = gemini.chatRequest(
            ProviderPreset.TOKENDANCE.baseUrlByProtocol.getValue(ProviderProtocol.GEMINI),
            "k", sampleRequest(), appUrl = "app://sonorus"
        )
        assertEquals("app://sonorus", a.header("X-App-URL"))
        assertEquals("app://sonorus", g.header("X-App-URL"))
    }

    // ---------- 模型按协议过滤 ----------

    @Test
    fun 模型过滤_只保留支持当前协议的模型() {
        val body = """
            {"data":[
              {"id":"m-openai","supported_protocols":["openai:chat-completions"]},
              {"id":"m-anthropic","supported_protocols":["anthropic:messages"]},
              {"id":"m-both","supported_protocols":["openai:chat-completions","anthropic:messages"]},
              {"id":"m-none"}
            ]}
        """.trimIndent()
        // OpenAI 适配器：m-openai、m-both 保留；m-anthropic 过滤掉；无字段视为支持
        assertEquals(
            listOf("m-openai", "m-both", "m-none"),
            openAi.parseModels(body).map { it.id }
        )
        assertEquals(
            listOf("m-anthropic", "m-both", "m-none"),
            anthropic.parseModels(body).map { it.id }
        )
        assertEquals(
            listOf("m-none"),
            gemini.parseModels(body).map { it.id }
        )
    }

    @Test
    fun 模型过滤_非TokenDance响应不受影响() {
        val openAiBody = """{"data":[{"id":"gpt-4o","owned_by":"openai"}]}"""
        assertEquals(listOf("gpt-4o"), openAi.parseModels(openAiBody).map { it.id })

        val geminiBody = """
            {"models":[{"name":"models/gemini-pro","supportedGenerationMethods":["generateContent"]}]}
        """.trimIndent()
        assertEquals(listOf("gemini-pro"), gemini.parseModels(geminiBody).map { it.id })
    }

    // ---------- 样例请求 ----------

    private fun sampleRequest(): UnifiedChatRequest = UnifiedChatRequest(
        model = "deepseek-v3.2",
        messages = listOf(UnifiedMessage(role = UnifiedRole.USER, text = "你好")),
        systemPrompt = null,
        tools = null,
        maxTokens = 1024,
        thinkingLevel = com.wildcreator.sonorus.domain.agent.ThinkingLevel.OFF
    )
}
