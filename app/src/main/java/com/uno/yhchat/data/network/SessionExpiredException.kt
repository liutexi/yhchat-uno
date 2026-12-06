// ============================================================
// Uno — SessionExpiredException.kt
// 服务端返回 CS_NOT_LOGIN（code=2）或 HTTP 401/403 时抛出，
// 由上层清空本地 Token 并回到登录页。
// ============================================================
package com.uno.yhchat.data.network

class SessionExpiredException(
    message: String = "登录状态已失效，请重新登录"
) : Exception(message)
