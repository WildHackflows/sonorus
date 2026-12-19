package com.wildcreator.sonorus.protocol

import com.wildcreator.sonorus.data.remote.tokendanceRecoveryMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TokenDance 恢复响应头 -> 用户可读提示 */
class TokenDanceRecoveryMessageTest {

    @Test
    fun 余额不足() {
        assertEquals(
            "账户余额不足：请先在 TokenDance 充值，到账后原密钥仍可继续使用。",
            tokendanceRecoveryMessage("top_up_balance", null)
        )
    }

    @Test
    fun 密钥失效() {
        assertEquals(
            "API Key 已失效（不存在、被禁用、已过期或总额度已用完）：请在 TokenDance 重新授权或换一把密钥。",
            tokendanceRecoveryMessage("reauthorize_api_key", null)
        )
    }

    @Test
    fun 周期额度用完() {
        assertEquals(
            "API Key 的周期额度已用完：请等待额度重置，或重新授权一把新密钥。",
            tokendanceRecoveryMessage("api_key_quota", null)
        )
    }

    @Test
    fun 定价确认_带确认页地址() {
        assertEquals(
            "请先查看并确认本应用的收费标准，确认后重试即可继续。\n确认页：https://tokendance.space/app-pricing/abc",
            tokendanceRecoveryMessage("confirm_app_pricing", "https://tokendance.space/app-pricing/abc")
        )
    }

    @Test
    fun 定价确认_无确认页地址时省略地址行() {
        assertEquals(
            "请先查看并确认本应用的收费标准，确认后重试即可继续。",
            tokendanceRecoveryMessage("confirm_app_pricing", "  ")
        )
    }

    @Test
    fun 未知动作或无头_返回null走通用错误() {
        assertNull(tokendanceRecoveryMessage(null, null))
        assertNull(tokendanceRecoveryMessage("", null))
        assertNull(tokendanceRecoveryMessage("something_new", null))
    }
}
