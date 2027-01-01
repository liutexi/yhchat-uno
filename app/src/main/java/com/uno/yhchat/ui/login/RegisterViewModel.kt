// ============================================================
// Uno — RegisterViewModel.kt
// 手机号验证码注册：
//  1) POST /v1/user/captcha                       获取图文验证码
//  2) POST /v1/verification/get-verification-code 校验图文验证码并下发短信验证码
//  3) POST /v1/user/verification-register         注册并签发 Token
//  4) 若注册响应未携带 Token，用同一验证码走 verification-login 兜底
//  5) 最终复用 AuthRepository.completeLogin 落库并通知 UI 进入主界面
// ============================================================
package com.uno.yhchat.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.GetVerificationCodeRequest
import com.uno.yhchat.data.model.VerificationLoginRequest
import com.uno.yhchat.data.model.VerificationRegisterRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = false,
        val sendingSms: Boolean = false,
        val error: String? = null,
        val captchaB64: String = "",
        val captchaId: String = "",
        val smsCooldown: Int = 0,
        val smsSent: Boolean = false,
        val registerSuccess: Boolean = false,
        val userId: String = ""
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    init {
        loadCaptcha()
    }

    /** 拉取 / 刷新图文验证码；自动刷新时保留上一条错误提示，避免刚提示就消失 */
    fun loadCaptcha(clearError: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                val response = ApiClient.apiService.getCaptcha()
                val body = response.body()
                if (!response.isSuccessful || body == null || !body.isSuccess) {
                    throw IllegalStateException(
                        body?.msg?.takeIf { it.isNotBlank() } ?: "获取验证码失败（HTTP ${response.code()}）"
                    )
                }
                val data = body.data ?: throw IllegalStateException("验证码响应为空")
                _uiState.value = _uiState.value.copy(
                    captchaB64 = data.b64s,
                    captchaId = data.id,
                    error = if (clearError) null else _uiState.value.error
                )
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    error = e.message ?: "获取图形验证码失败，请点击图片重试",
                    captchaB64 = "",
                    captchaId = ""
                )
            }
        }
    }

    /** 校验图文验证码并发送短信验证码 */
    fun sendSmsCode(mobile: String, captchaCode: String) {
        if (_uiState.value.sendingSms || _uiState.value.smsCooldown > 0) return
        val phone = mobile.trim()
        if (!PHONE_REGEX.matches(phone)) {
            showError("请输入正确的 11 位手机号")
            return
        }
        if (captchaCode.isBlank()) {
            showError("请输入图形验证码")
            return
        }
        val captchaId = _uiState.value.captchaId
        if (captchaId.isBlank()) {
            showError("图形验证码已过期，请点击图片刷新")
            loadCaptcha()
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sendingSms = true, error = null)
            runCatching {
                val response = ApiClient.apiService.getVerificationCode(
                    GetVerificationCodeRequest(
                        mobile = phone,
                        code = captchaCode.trim(),
                        id = captchaId
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body == null || !body.isSuccess) {
                    throw IllegalStateException(
                        body?.msg?.takeIf { it.isNotBlank() } ?: "发送验证码失败（HTTP ${response.code()}）"
                    )
                }
                _uiState.value = _uiState.value.copy(
                    sendingSms = false,
                    smsSent = true,
                    smsCooldown = SMS_COOLDOWN_SECONDS
                )
                startCooldown()
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(sendingSms = false)
                showError(e.message ?: "发送验证码失败")
                // 图文验证码输错或过期，自动换一张
                loadCaptcha()
            }
        }
    }

    /** 提交注册，成功后自动登录 */
    fun register(mobile: String, smsCode: String, password: String) {
        if (_uiState.value.isLoading) return
        val phone = mobile.trim()
        val code = smsCode.trim()
        if (!PHONE_REGEX.matches(phone)) {
            showError("请输入正确的 11 位手机号")
            return
        }
        if (code.length < 4) {
            showError("请输入短信验证码")
            return
        }
        if (password.length < 6) {
            showError("密码至少需要 6 位")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching {
                val deviceId = AuthRepository.ensureDeviceId(tokenDataStore)
                val response = ApiClient.apiService.verificationRegister(
                    VerificationRegisterRequest(
                        mobile = phone,
                        captcha = code,
                        password = password,
                        deviceId = deviceId
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body == null || !body.isSuccess) {
                    throw IllegalStateException(
                        body?.msg?.takeIf { it.isNotBlank() } ?: "注册失败（HTTP ${response.code()}）"
                    )
                }
                var token = body.data?.token?.takeIf { it.isNotBlank() }
                if (token == null) {
                    // 部分服务端注册只建号不签发凭证，用同一短信验证码补一次登录
                    val loginResp = ApiClient.apiService.verificationLogin(
                        VerificationLoginRequest(
                            mobile = phone,
                            captcha = code,
                            deviceId = deviceId
                        )
                    )
                    val loginBody = loginResp.body()
                    if (loginResp.isSuccessful && loginBody != null && loginBody.isSuccess) {
                        token = loginBody.data?.token?.takeIf { it.isNotBlank() }
                    }
                }
                if (token == null) {
                    throw IllegalStateException("注册成功但未返回登录凭证，请返回登录页")
                }
                val userId = AuthRepository.completeLogin(tokenDataStore, token, requireVerify = false)
                _uiState.value = _uiState.value.copy(isLoading = false, registerSuccess = true, userId = userId)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(isLoading = false)
                showError(e.message ?: "注册失败，请稍后重试")
            }
        }
    }

    fun clearError() {
        if (_uiState.value.error != null) {
            _uiState.value = _uiState.value.copy(error = null)
        }
    }

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    private fun startCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            var left = _uiState.value.smsCooldown
            while (left > 0) {
                delay(1000)
                left--
                _uiState.value = _uiState.value.copy(smsCooldown = left)
            }
        }
    }

    override fun onCleared() {
        cooldownJob?.cancel()
        super.onCleared()
    }

    companion object {
        private val PHONE_REGEX = Regex("^1[3-9]\\d{9}$")
        private const val SMS_COOLDOWN_SECONDS = 60
    }
}
