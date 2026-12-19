// ============================================================
// Uno — EditProfileScreen.kt
// 编辑个人资料：头像 / 昵称 / 简介 / 性别 / 地区。
// 接口：edit-avatar / edit-nickname / save-user-data / get-user-data（JSON）。
// 视觉遵循 MD3e：语义色 + 分段圆角卡 + 纯色图标 + 克制留白。
// ============================================================
package com.uno.yhchat.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.EditAvatarRequest
import com.uno.yhchat.data.model.EditNicknameRequest
import com.uno.yhchat.data.model.SaveUserDataRequest
import com.uno.yhchat.data.model.UserProfileData
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.QiniuUploader
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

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

    var name by remember { mutableStateOf(currentName) }
    var avatar by remember { mutableStateOf(currentAvatar) }
    var introduction by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf(3) }
    var province by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var locationCode by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }

    // 弹窗编辑态
    var editingField by remember { mutableStateOf<Field?>(null) }
    var draft by remember { mutableStateOf("") }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                saving = true
                try {
                    val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                    if (token.isNullOrBlank()) throw SessionExpiredException()
                    val result = QiniuUploader.uploadImage(context.applicationContext, uri, token)
                    val resp = ApiClient.apiService.editAvatar(token, EditAvatarRequest(url = result.url))
                    if (resp.isSuccessful && resp.body()?.isSuccess == true) {
                        avatar = result.url
                        Toast.makeText(context, "头像已更新", Toast.LENGTH_SHORT).show()
                        onSaved()
                    } else {
                        Toast.makeText(context, "头像保存失败", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "头像上传失败：${e.message}", Toast.LENGTH_SHORT).show()
                } finally {
                    saving = false
                }
            }
        }
    }

    // 加载现有资料
    LaunchedEffect(Unit) {
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (!token.isNullOrBlank()) {
                val resp = ApiClient.apiService.getUserData(token)
                val data: UserProfileData? = resp.body()?.data?.data
                if (resp.isSuccessful && data != null) {
                    introduction = data.introduction
                    gender = data.gender
                    province = data.province
                    city = data.city
                    district = data.district
                    locationCode = data.locationCode
                }
            }
        } catch (_: Exception) {
        } finally {
            loading = false
        }
    }

    fun saveAll() {
        scope.launch {
            saving = true
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                var ok = true
                // 昵称
                if (name.isNotBlank()) {
                    val r = ApiClient.apiService.editNickname(token, EditNicknameRequest(name.trim()))
                    if (!r.isSuccessful || r.body()?.isSuccess != true) ok = false
                }
                // 简介/性别/地区
                val r = ApiClient.apiService.saveUserData(
                    token,
                    SaveUserDataRequest(
                        introduction = introduction.trim(),
                        gender = gender,
                        province = province.trim(),
                        city = city.trim(),
                        district = district.trim(),
                        locationCode = locationCode.trim()
                    )
                )
                if (!r.isSuccessful || r.body()?.isSuccess != true) ok = false
                Toast.makeText(context, if (ok) "已保存" else "部分保存失败", Toast.LENGTH_SHORT).show()
                if (ok) onSaved()
            } catch (e: Exception) {
                Toast.makeText(context, "保存失败：${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                saving = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack),
                    Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = colors.onSurface,
                        modifier = Modifier.size(22.dp))
                }
                Text(
                    "编辑资料", fontSize = 17.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = colors.onSurface, modifier = Modifier.padding(start = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { saveAll() }, enabled = !saving) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("保存", color = colors.primary)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 头像卡
                Surface(
                    shape = squircleShape(28.dp),
                    color = colors.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), squircleShape(28.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(72.dp).clip(CircleShape)) {
                            RemoteAvatar(url = avatar, size = 72.dp, contentDescription = "头像")
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                                Alignment.Center
                            ) {
                                Icon(Icons.Default.CameraAlt, null, tint = colors.onPrimary,
                                    modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        Text("点击头像更换", style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurface,
                            modifier = Modifier.clickable { pickImage.launch("image/*") })
                    }
                }

                // 分段资料项
                Column {
                    FieldRow(Icons.Default.Person, "昵称", name.ifBlank { "未设置" }, true, false) {
                        draft = name; editingField = Field.NICKNAME
                    }
                    FieldRow(Icons.Default.Edit, "简介", introduction.ifBlank { "未填写" }, false, false) {
                        draft = introduction; editingField = Field.INTRODUCTION
                    }
                    FieldRow(Icons.Default.Wc, "性别", genderLabel(gender), false, false) {
                        draft = gender.toString(); editingField = Field.GENDER
                    }
                    val region = listOfNotNull(
                        province.takeIf { it.isNotBlank() },
                        city.takeIf { it.isNotBlank() },
                        district.takeIf { it.isNotBlank() }
                    ).joinToString(" ")
                    FieldRow(Icons.Default.LocationOn, "地区", region.ifBlank { "未设置" }, false, false) {
                        draft = region; editingField = Field.REGION
                    }
                    FieldRow(Icons.Default.Face, "地区编码", locationCode.ifBlank { "未设置" }, false, true) {
                        draft = locationCode; editingField = Field.LOCATION_CODE
                    }
                }
            }
        }
    }

    // 编辑弹窗
    editingField?.let { field ->
        EditDialog(
            field = field,
            draft = draft,
            onDraftChange = { draft = it },
            onDismiss = { editingField = null },
            onConfirm = { value ->
                when (field) {
                    Field.NICKNAME -> name = value
                    Field.INTRODUCTION -> introduction = value
                    Field.GENDER -> gender = value.toIntOrNull()?.coerceIn(1, 3) ?: 3
                    Field.REGION -> {
                        val parts = value.split(Regex("[\\s/]+")).filter { it.isNotBlank() }
                        province = parts.getOrNull(0).orEmpty()
                        city = parts.getOrNull(1).orEmpty()
                        district = parts.getOrNull(2).orEmpty()
                    }
                    Field.LOCATION_CODE -> locationCode = value
                }
                editingField = null
            }
        )
    }
}

private enum class Field { NICKNAME, INTRODUCTION, GENDER, REGION, LOCATION_CODE }

private fun genderLabel(g: Int): String = when (g) { 1 -> "男"; 2 -> "女"; else -> "其他" }

@Composable
private fun FieldRow(
    icon: ImageVector,
    label: String,
    value: String,
    isTop: Boolean,
    isBottom: Boolean,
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
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant, modifier = Modifier.width(88.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EditDialog(
    field: Field,
    draft: String,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val title = when (field) {
        Field.NICKNAME -> "昵称"
        Field.INTRODUCTION -> "简介"
        Field.GENDER -> "性别（1=男 2=女 3=其他）"
        Field.REGION -> "地区（省 市 区，用空格分隔）"
        Field.LOCATION_CODE -> "地区编码"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                singleLine = field != Field.INTRODUCTION,
                maxLines = if (field == Field.INTRODUCTION) 4 else 1,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (field == Field.GENDER || field == Field.LOCATION_CODE)
                        KeyboardType.Number else KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(draft) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = colors.surfaceContainerHigh,
        shape = squircleShape(28.dp)
    )
}
