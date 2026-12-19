package com.wildcreator.sonorus.data.remote.protocol

import com.wildcreator.sonorus.domain.agent.RemoteModel
import com.wildcreator.sonorus.domain.agent.StreamDelta
import com.wildcreator.sonorus.domain.agent.UnifiedChatRequest
import com.wildcreator.sonorus.domain.model.ProviderProtocol
import com.wildcreator.sonorus.domain.model.isTokenDanceUrl
import okhttp3.Request

/**
 * 线协议适配器：把"统一会话模型"翻译为各家 wire format，并把各家响应翻译回统一模型。
 *
 * 新增一家协议 = 实现本接口 + 在 ProtocolAdapterFactory 注册，domain / ui 层无需改动。
 */
interface ProtocolAdapter {

    val protocol: ProviderProtocol

    /** 规整用户填写的 baseUrl（补默认路径、去尾斜杠） */
    fun normalizeBaseUrl(raw: String): String

    /** 拉取模型列表的请求 */
    fun modelsRequest(baseUrl: String, apiKey: String, appUrl: String? = null): Request

    /** 解析模型列表响应体 */
    fun parseModels(body: String): List<RemoteModel>

    /** 流式聊天请求 */
    fun chatRequest(baseUrl: String, apiKey: String, request: UnifiedChatRequest, appUrl: String? = null): Request

    /**
     * 给请求补上应用归因请求头。
     *
     * TokenDance 网关按 `X-App-URL` 把调用记到对应应用下（见其「应用归因」文档）。
     * 只在提供商配置了 appUrl 时发送，且仅当 baseUrl 为 TokenDance 网关 —— 其他网关不认识这个头，
     * 不必让它出现在发往别处的请求里。
     */
    fun Request.Builder.withAppAttribution(baseUrl: String, appUrl: String?): Request.Builder {
        if (appUrl.isNullOrBlank() || !isTokenDanceUrl(baseUrl)) return this
        return header("X-App-URL", appUrl.trim())
    }

    /**
     * TokenDance 的模型目录对所有协议统一在 `<gateway>/v1/models`，响应里的 `supported_protocols`
     * 标明每个模型支持哪些协议。Anthropic / Gemini 适配器的默认 /models 路径在那里是 404，
     * 所以 TokenDance 下改走统一目录，并只保留支持本适配器协议的模型。
     */
    fun modelsUrlFor(baseUrl: String, defaultSuffix: String = "/models"): String =
        if (isTokenDanceUrl(baseUrl)) TOKEN_DANCE_MODELS_URL else baseUrl.trimEnd('/') + defaultSuffix

    /**
     * 解析一行 SSE 数据。
     * @param event SSE `event:` 字段（Anthropic 依赖它区分事件类型，OpenAI/Gemini 为 null）
     * @param data  SSE `data:` 字段的 JSON 文本
     * @return null 表示该行无需处理（心跳、未知事件、非 JSON）
     */
    fun parseStream(event: String?, data: String): StreamDelta?

    /** 网关忽略 stream=true、直接返回完整 JSON 时的兜底解析；null = 该协议不支持 */
    fun parseNonStream(body: String): StreamDelta? = null
}

/** TokenDance 模型目录（与协议无关的统一入口） */
const val TOKEN_DANCE_MODELS_URL = "https://tokendance.space/gateway/v1/models"

/** TokenDance 模型目录里每个模型支持的协议标识（与 ProviderProtocol 一一对应） */
val ProviderProtocol.tokendanceProtocolId: String
    get() = when (this) {
        ProviderProtocol.OPENAI -> "openai:chat-completions"
        ProviderProtocol.ANTHROPIC -> "anthropic:messages"
        ProviderProtocol.GEMINI -> "gemini:generate-content"
    }
