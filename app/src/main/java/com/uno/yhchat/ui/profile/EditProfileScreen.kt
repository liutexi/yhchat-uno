// ============================================================
// Uno — EditProfileScreen.kt
// 编辑个人资料：头像 / 昵称 / 简介 / 性别 / 地区。
// 昵称与简介改为页内直接输入；性别用分段选择；地区与地区编码用专用弹窗。
// 接口：edit-avatar / edit-nickname / save-user-data / get-user-data（JSON）。
// ============================================================
package com.uno.yhchat.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.EditAvatarRequest
import com.uno.yhchat.data.model.EditNicknameRequest
import com.uno.yhchat.data.model.SaveUserDataRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.QiniuUploader
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/** 编辑页的完整资料快照：既作为表单状态，也用来和已保存值比对是否有改动。 */
private data class ProfileForm(
    val name: String = "",
    val avatar: String = "",
    val introduction: String = "",
    val gender: Int = 3,
    val province: String = "",
    val city: String = "",
    val district: String = "",
    val locationCode: String = ""
)

@Composable
fun EditProfileScreen(
    currentName: String = "",
    currentAvatar: String = "",
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val initialForm = remember(currentName, currentAvatar) {
        ProfileForm(name = currentName, avatar = currentAvatar)
    }
    var form by remember { mutableStateOf(initialForm) }
    var savedForm by remember { mutableStateOf(initialForm) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var uploadingAvatar by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // 加载现有资料：get-user-data 只返回简介/性别/地区，昵称与头像沿用上一页传入的值。
    // 加载失败时不展示表单，避免把空默认值当成用户资料保存回去。
    LaunchedEffect(reloadKey) {
        loading = true
        loadError = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val resp = ApiClient.apiService.getUserData(token)
            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val body = resp.body()
            if (body == null || !body.isSuccess) {
                throw IllegalStateException(
                    body?.msg?.takeIf { it.isNotBlank() } ?: "加载资料失败"
                )
            }
            val data = body.data?.data
            val loaded = form.copy(
                introduction = data?.introduction.orEmpty(),
                gender = data?.gender?.takeIf { it in 1..3 } ?: 3,
                province = data?.province.orEmpty(),
                city = data?.city.orEmpty(),
                district = data?.district.orEmpty(),
                locationCode = data?.locationCode.orEmpty()
            )
            form = loaded
            savedForm = loaded
        } catch (e: SessionExpiredException) {
            loadError = "登录已过期，请重新登录"
        } catch (e: Exception) {
            loadError = e.message?.takeIf { it.isNotBlank() } ?: "加载失败，请重试"
        } finally {
            loading = false
        }
    }

    // 头像上传：上传成功后立即生效，并把头像写进 savedForm，避免误判为未保存修改。
    fun uploadAvatar(uri: Uri) {
        if (uploadingAvatar || saving) return
        uploadingAvatar = true
        scope.launch {
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val result = QiniuUploader.uploadImage(context.applicationContext, uri, token)
                val resp = ApiClient.apiService.editAvatar(token, EditAvatarRequest(url = result.url))
                val body = resp.body()
                if (resp.isSuccessful && body?.isSuccess == true) {
                    form = form.copy(avatar = result.url)
                    savedForm = savedForm.copy(avatar = result.url)
                    Toast.makeText(context, "头像已更新", Toast.LENGTH_SHORT).show()
                    onSaved()
                } else {
                    val msg = body?.msg?.takeIf { it.isNotBlank() }
                        ?: "头像保存失败（HTTP ${resp.code()}）"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: SessionExpiredException) {
                Toast.makeText(context, "登录已过期，请重新登录", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "头像上传失败：${e.message ?: "网络异常"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                uploadingAvatar = false
            }
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) uploadAvatar(uri)
    }

    val dirty = form != savedForm
    val nameBlank = form.name.isBlank()
    val canSave = !loading && !saving && !uploadingAvatar &&
            loadError == null && dirty && !nameBlank

    fun saveAll() {
        if (!canSave) return
        val snapshot = form
        saving = true
        scope.launch {
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val errors = mutableListOf<String>()
                var committed = savedForm

                // 只提交真正改动过的部分，未改动的接口不再请求
                val trimmedName = snapshot.name.trim()
                if (trimmedName != savedForm.name.trim()) {
                    val r = ApiClient.apiService.editNickname(token, EditNicknameRequest(trimmedName))
                    val body = r.body()
                    if (r.isSuccessful && body?.isSuccess == true) {
                        committed = committed.copy(name = trimmedName)
                        form = form.copy(name = trimmedName)
                    } else {
                        errors += body?.msg?.takeIf { it.isNotBlank() }
                            ?: "昵称保存失败（HTTP ${r.code()}）"
                    }
                }

                val newIntro = snapshot.introduction.trim()
                val newProvince = snapshot.province.trim()
                val newCity = snapshot.city.trim()
                val newDistrict = snapshot.district.trim()
                val newCode = snapshot.locationCode.trim()
                val profileChanged = newIntro != savedForm.introduction ||
                        snapshot.gender != savedForm.gender ||
                        newProvince != savedForm.province ||
                        newCity != savedForm.city ||
                        newDistrict != savedForm.district ||
                        newCode != savedForm.locationCode

                if (profileChanged) {
                    val r = ApiClient.apiService.saveUserData(
                        token,
                        SaveUserDataRequest(
                            introduction = newIntro,
                            gender = snapshot.gender,
                            province = newProvince,
                            city = newCity,
                            district = newDistrict,
                            locationCode = newCode
                        )
                    )
                    val body = r.body()
                    if (r.isSuccessful && body?.isSuccess == true) {
                        committed = committed.copy(
                            introduction = newIntro,
                            gender = snapshot.gender,
                            province = newProvince,
                            city = newCity,
                            district = newDistrict,
                            locationCode = newCode
                        )
                        form = form.copy(
                            introduction = newIntro,
                            province = newProvince,
                            city = newCity,
                            district = newDistrict,
                            locationCode = newCode
                        )
                    } else {
                        errors += body?.msg?.takeIf { it.isNotBlank() }
                            ?: "资料保存失败（HTTP ${r.code()}）"
                    }
                }

                // 部分成功时更新已提交基线，重试只补发失败的字段
                savedForm = committed
                if (errors.isEmpty()) {
                    Toast.makeText(context, "个人资料已保存", Toast.LENGTH_SHORT).show()
                    onSaved()
                    onBack()
                } else {
                    Toast.makeText(
                        context,
                        errors.joinToString("；"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: SessionExpiredException) {
                Toast.makeText(context, "登录已过期，请重新登录", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "保存失败：${e.message ?: "网络异常"}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                saving = false
            }
        }
    }

    // 返回：有未保存修改时二次确认；保存中忽略返回，避免请求做到一半离开页面
    val requestBack: () -> Unit = {
        if (!saving) {
            if (dirty) showDiscardDialog = true else onBack()
        }
    }
    BackHandler {
        if (!saving) {
            if (dirty) showDiscardDialog = true else onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !saving, onClick = requestBack),
                    Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = if (saving) colors.onSurface.copy(alpha = 0.38f) else colors.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    "编辑资料",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                // 有改动才可保存；保存中显示进度
                TextButton(onClick = { saveAll() }, enabled = canSave) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                    } else {
                        Text(
                            "保存",
                            color = if (canSave) colors.primary
                            else colors.onSurface.copy(alpha = 0.38f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            when {
                loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = colors.primary
                        )
                        Text(
                            "正在加载资料…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                // 加载失败时不展示表单，防止把空默认值覆盖保存回云端
                loadError != null -> Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "资料加载失败",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 头像卡：整行可点，上传中在头像上盖进度遮罩
                    Surface(
                        shape = squircleShape(28.dp),
                        color = colors.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                0.5.dp,
                                colors.outlineVariant.copy(alpha = 0.5f),
                                squircleShape(28.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !saving && !uploadingAvatar) {
                                    pickImage.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                }
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(72.dp).clip(CircleShape)) {
                                RemoteAvatar(url = form.avatar, size = 72.dp, contentDescription = "头像")
                                if (uploadingAvatar) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    }
                                } else {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                        Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (uploadingAvatar) "正在上传头像…" else "更换头像",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (uploadingAvatar) "请稍候" else "从相册选择 JPG / PNG 图片",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // 昵称：页内直接编辑，空值给出明确错误
                    OutlinedTextField(
                        value = form.name,
                        onValueChange = { form = form.copy(name = it) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                        singleLine = true,
                        label = { Text("昵称") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        isError = nameBlank,
                        supportingText = if (nameBlank) {
                            { Text("昵称不能为空") }
                        } else null,
                        shape = squircleShape(20.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    // 简介：多行直接编辑，实时显示字数
                    OutlinedTextField(
                        value = form.introduction,
                        onValueChange = { form = form.copy(introduction = it) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text("简介") },
                        placeholder = { Text("介绍一下自己吧") },
                        minLines = 3,
                        maxLines = 6,
                        supportingText = {
                            Text("${form.introduction.length} 字")
                        },
                        shape = squircleShape(20.dp)
                    )

                    // 性别：分段单选，不再手输 1/2/3
                    Surface(
                        shape = squircleShape(24.dp),
                        color = colors.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                0.5.dp,
                                colors.outlineVariant.copy(alpha = 0.5f),
                                squircleShape(24.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Wc,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "性别",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    genderLabel(form.gender),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            GenderSelector(
                                selected = form.gender,
                                enabled = !saving,
                                onSelect = { form = form.copy(gender = it) }
                            )
                        }
                    }

                    // 地区 / 地区编码：分段卡片，点击打开各自弹窗
                    Column {
                        FieldRow(
                            icon = Icons.Default.LocationOn,
                            label = "地区",
                            value = regionLabel(form).ifBlank { "未设置" },
                            isTop = true,
                            isBottom = false,
                            enabled = !saving,
                            onClick = { showRegionDialog = true }
                        )
                        FieldRow(
                            icon = Icons.Default.LocationOn,
                            label = "地区编码",
                            value = form.locationCode.ifBlank { "未设置" },
                            isTop = false,
                            isBottom = true,
                            enabled = !saving,
                            onClick = { showLocationDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showRegionDialog) {
        RegionDialog(
            initialProvince = form.province,
            initialCity = form.city,
            initialDistrict = form.district,
            onDismiss = { showRegionDialog = false },
            onConfirm = { province, city, district ->
                form = form.copy(province = province, city = city, district = district)
                showRegionDialog = false
            }
        )
    }

    if (showLocationDialog) {
        LocationCodeDialog(
            initialCode = form.locationCode,
            onDismiss = { showLocationDialog = false },
            onConfirm = { code ->
                form = form.copy(locationCode = code)
                showLocationDialog = false
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("放弃修改？") },
            text = { Text("当前修改尚未保存，返回后将丢失。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) { Text("放弃", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("继续编辑") }
            },
            containerColor = colors.surfaceContainerHigh,
            shape = squircleShape(28.dp)
        )
    }
}

private fun genderLabel(g: Int): String = when (g) { 1 -> "男"; 2 -> "女"; else -> "其他" }

private fun regionLabel(form: ProfileForm): String = listOfNotNull(
    form.province.takeIf { it.isNotBlank() },
    form.city.takeIf { it.isNotBlank() },
    form.district.takeIf { it.isNotBlank() }
).joinToString(" ")

@Composable
private fun FieldRow(
    icon: ImageVector,
    label: String,
    value: String,
    isTop: Boolean,
    isBottom: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = settingsSquircleShape(isTop = isTop, isBottom = isBottom)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = if (enabled) colors.primary else colors.primary.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GenderSelector(
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val options = listOf(1 to "男", 2 to "女", 3 to "其他")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = selected == value
            val shape = squircleShape(16.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(shape)
                    .background(
                        if (isSelected) colors.primary else colors.surfaceContainerHigh
                    )
                    .border(
                        0.5.dp,
                        if (isSelected) colors.primary
                        else colors.outlineVariant.copy(alpha = 0.5f),
                        shape
                    )
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.onPrimary else colors.onSurface
                )
            }
        }
    }
}

@Composable
private fun RegionDialog(
    initialProvince: String,
    initialCity: String,
    initialDistrict: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var province by remember { mutableStateOf(initialProvince) }
    var city by remember { mutableStateOf(initialCity) }
    var district by remember { mutableStateOf(initialDistrict) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("地区") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogTextField("省", province, { province = it })
                DialogTextField("市", city, { city = it })
                DialogTextField("区/县", district, { district = it })
                Text(
                    "可只填到省或市，不确定的留空。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(province.trim(), city.trim(), district.trim())
            }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = colors.surfaceContainerHigh,
        shape = squircleShape(28.dp)
    )
}

@Composable
private fun LocationCodeDialog(
    initialCode: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var code by remember { mutableStateOf(initialCode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("地区编码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogTextField(
                    label = "行政区划编码",
                    value = code,
                    onValueChange = { code = it },
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                )
                Text(
                    "可选，填写后地区定位更准确。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(code.trim()) }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = colors.surfaceContainerHigh,
        shape = squircleShape(28.dp)
    )
}

@Composable
private fun DialogTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        shape = squircleShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    )
}
