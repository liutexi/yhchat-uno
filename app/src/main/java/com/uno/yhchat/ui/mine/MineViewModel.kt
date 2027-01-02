// ============================================================
// Uno — MineViewModel.kt
// 「我的」：GET /v1/user/info（Protobuf），拿到当前登录用户资料。
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.ChangeInviteCodeRequest
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.GetUserRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class MineViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val profile: UserInfo? = null,
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** 拉取自身资料（进入页面、点刷新、失败重试） */
    fun load() {
        if (_uiState.value.isLoading && _uiState.value.profile != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(isLoading = false, sessionExpired = true)
                    return@launch
                }

                val response = ApiClient.apiService.getUserInfo(token)
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) {
                    _uiState.value = UiState(
                        isLoading = false,
                        error = "加载失败（HTTP ${response.code()}）"
                    )
                    return@launch
                }

                val bytes = response.body()?.bytes()
                    ?: throw IllegalStateException("用户信息响应为空")
                val profile = ProtoDecoder.decodeUserInfo(bytes).getOrThrow()

                // 附加数据（勋章 / 在线天数）失败不影响基础资料展示：
                // 并行拉取、各自降级，任一接口异常都只丢这一块数据。
                val extras = coroutineScope {
                    val detailDeferred = async {
                        runCatching {
                            val req = GetUserRequest.newBuilder()
                                .setId(profile.id)
                                .build()
                                .toByteArray()
                                .toRequestBody(PROTO_MEDIA_TYPE)
                            val resp = ApiClient.apiService.getUserDetail(token, req)
                            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
                            val body = resp.body()?.bytes()
                                ?: throw IllegalStateException("用户详情为空")
                            ProtoDecoder.decodeUserDetail(body).getOrThrow()
                        }.getOrNull()
                    }
                    val medalDeferred = async {
                        runCatching {
                            val resp = ApiClient.apiService.getSelfMedal(token)
                            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
                            val body = resp.body()?.bytes()
                                ?: throw IllegalStateException("勋章响应为空")
                            ProtoDecoder.decodeSelfMedal(body).getOrThrow()
                        }.getOrDefault(emptyList())
                    }
                    val detail = detailDeferred.await()
                    val medalNames = medalDeferred.await()
                    // get-user 自带 medal 字段；与 medal 接口结果合并去重
                    com.uno.yhchat.data.network.UserExtras(
                        medals = ((detail?.medals ?: emptyList()) + medalNames).distinct(),
                        onlineDay = detail?.onlineDay ?: 0,
                        continuousOnlineDay = detail?.continuousOnlineDay ?: 0,
                        ipGeo = detail?.ipGeo.orEmpty(),
                        introduction = detail?.introduction.orEmpty(),
                        gender = detail?.gender ?: 0,
                        city = detail?.city.orEmpty(),
                        registerTime = detail?.registerTime.orEmpty()
                    )
                }

                val merged = profile.copy(
                    medals = extras.medals,
                    onlineDay = extras.onlineDay,
                    continuousOnlineDay = extras.continuousOnlineDay,
                    introduction = extras.introduction,
                    gender = extras.gender,
                    city = extras.city,
                    ipGeo = extras.ipGeo,
                    registerTime = extras.registerTime
                )
                _uiState.value = UiState(isLoading = false, profile = merged)
            } catch (e: SessionExpiredException) {
                tokenDataStore.clear()
                _uiState.value = UiState(isLoading = false, sessionExpired = true)
            } catch (e: IOException) {
                val old = _uiState.value.profile
                _uiState.value = if (old != null) {
                    _uiState.value.copy(isLoading = false, error = null)
                } else {
                    UiState(isLoading = false, error = "网络连接失败，请稍后重试")
                }
            } catch (e: Exception) {
                val old = _uiState.value.profile
                _uiState.value = if (old != null) {
                    _uiState.value.copy(isLoading = false, error = null)
                } else {
                    UiState(isLoading = false, error = e.message ?: "加载失败")
                }
            }
        }
    }

    /**
     * 修改邀请码：POST /v1/user/invite/change-user-invite-code。
     * 成功后即时更新本地资料并静默重新拉取校准，失败时把服务端提示透传给调用方。
     */
    suspend fun changeInviteCode(code: String): Result<Unit> {
        val token = tokenDataStore.tokenFlow.firstOrNull()
            ?: return Result.failure(IllegalStateException("登录已过期，请重新登录"))
        return try {
            val response = ApiClient.apiService.changeInviteCode(
                token,
                ChangeInviteCodeRequest(code = code)
            )
            if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
            val body = response.body()
            if (!response.isSuccessful || body == null || !body.isSuccess) {
                val msg = body?.msg?.takeIf { it.isNotBlank() }
                    ?: "修改失败（HTTP ${response.code()}）"
                return Result.failure(IllegalStateException(msg))
            }
            _uiState.value = _uiState.value.copy(
                profile = _uiState.value.profile?.copy(invitationCode = code)
            )
            load()
            Result.success(Unit)
        } catch (e: SessionExpiredException) {
            tokenDataStore.clear()
            _uiState.value = UiState(isLoading = false, sessionExpired = true)
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 退出登录：清本地凭证，UI 收到 sessionExpired 后回登录页 */
    fun logout() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.value = UiState(isLoading = false, sessionExpired = true)
        }
    }

    companion object {
        private val PROTO_MEDIA_TYPE = "application/x-protobuf".toMediaType()
    }
}
