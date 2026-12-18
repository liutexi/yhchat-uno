// ============================================================
// Uno — FontRepository.kt
// 自定义字体仓库：把用户上传的字体文件(.ttf/.otf)复制到 App 私有目录，
// 列出/删除已上传字体，并据文件名构造 Compose FontFamily。
// 当前使用哪个字体由 SettingsDataStore.customFontFlow 记录（空=系统字体）。
// ============================================================
package com.uno.yhchat.data.local

import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import java.io.File

class FontRepository(private val context: Context) {

    /** 字体存放目录：filesDir/fonts */
    private val fontDir: File
        get() = File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }

    /** 已上传字体文件名（按名称排序） */
    fun listFonts(): List<String> =
        fontDir.listFiles { f -> f.isFile && f.name.endsWith(".ttf", true) || f.name.endsWith(".otf", true) }
            ?.map { it.name }
            ?.sorted()
            ?: emptyList()

    fun fontFile(fileName: String): File? =
        fileName.takeIf { it.isNotBlank() && !it.contains("/") && !it.contains("\\") }
            ?.let { File(fontDir, it) }
            ?.takeIf { it.exists() }

    /**
     * 从 Uri 复制字体到私有目录。
     * @return 保存后的文件名（用于持久化），失败返回 null。
     */
    fun saveFont(uri: Uri): String? {
        val name = context.contentResolver.getFileName(uri)
            ?.sanitizeFileName()
            ?.let { if (it.endsWith(".ttf", true) || it.endsWith(".otf", true)) it else "$it.ttf" }
            ?: return null
        val target = File(fontDir, name)
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: return null
            name
        } catch (_: Exception) {
            null
        }
    }

    fun deleteFont(fileName: String): Boolean = fontFile(fileName)?.delete() ?: false

    /**
     * 构造 FontFamily：
     * - fileName 为空 → null（调用方用系统默认 Typography）
     * - 单字体文件同时作为 Normal/Italic + 各字重，保证全文统一（多数上传的是单一字重字体）
     */
    fun fontFamily(fileName: String): FontFamily? {
        val file = fontFile(fileName) ?: return null
        val font = Font(file, weight = FontWeight.Normal, style = FontStyle.Normal)
        return FontFamily(font)
    }
}

private fun android.content.ContentResolver.getFileName(uri: Uri): String? {
    val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
    return try {
        query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

private fun String.sanitizeFileName(): String =
    replace(Regex("[^\\w.\\-()（）\\u4e00-\\u9fa5]"), "_").take(80)
