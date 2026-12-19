package com.wildcreator.sonorus.domain.model

/**
 * 应用内置的更新日志：升级后（含首装）第一次打开弹一次，看过就不再打扰。
 *
 * 只存当前版本 —— 完整历史在 GitHub Release 正文里，应用内不做第二份真相。
 * 维护约定：改 `app/build.gradle.kts` 的 versionName 时必须同步改这里，
 * [ChangelogTest] 拿 BuildConfig.VERSION_NAME 断言两者一致，漏改直接红。
 */
object Changelog {

    const val version = "0.1.8"

    val notes = listOf(
        "模型服务改为只接 TokenDance：添加时只需粘贴 API Key，地址与归因自动配置；OpenAI / Anthropic / Gemini 三种协议都可用，模型列表只显示支持当前协议的模型。",
        "TokenDance 的余额不足、密钥失效、周期额度用完、定价待确认等错误，现在会给出可操作的中文提示，而不是一串 HTTP 错误码。"
    )

    /**
     * 该不该弹。
     * @param seen 用户上次看过日志的版本；null 或空串 = 从没看过（首装也算）
     */
    fun shouldShow(seen: String?): Boolean =
        seen?.takeIf { it.isNotBlank() } != version
}
