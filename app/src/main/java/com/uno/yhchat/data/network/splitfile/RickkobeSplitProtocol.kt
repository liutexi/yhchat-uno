// ============================================================
// Uno — RickkobeSplitProtocol.kt
// 云湖 `yh-laoda` 分块消息协议（兼容 yunhu-richkobe split-files.ts）。
// 清单 / 索引 / 分块通过聊天消息传递；索引从 0 开始，文件名序号从 1 开始。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import com.uno.yhchat.data.model.ChatMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object RickkobeSplitProtocol {
    const val PROTOCOL = "yh-laoda"
    const val MAX_PARTS = 16384
    private const val MIB = 1024L * 1024
    private val idPattern = Regex("[a-f0-9]{32}")
    private val shaPattern = Regex("[a-f0-9]{64}")
    private val keyPattern = Regex("[a-zA-Z0-9_.-]{1,240}")
    private val partPattern = Regex("yh-split-([a-f0-9]{32})-(\\d{5})-([a-f0-9]{64})\\.part")

    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    data class Manifest(
        val id: String, val name: String, val size: Long, val mime: String,
        val chunkSize: Long, val count: Int, val sha256: String, val md5: String
    ) {
        fun partSize(index: Int): Long = minOf(chunkSize, size - index * chunkSize)
    }
    data class Part(val index: Int, val size: Long, val sha256: String, val key: String, val messageId: String)
    data class Envelope(val manifest: Manifest, val event: String, val parts: List<Part> = emptyList())

    private fun integer(value: JsonObject, key: String): Long {
        val raw = value[key]?.jsonPrimitive?.content
            ?: throw IllegalArgumentException("缺少字段 $key")
        return raw.toDouble().let { d ->
            require(d.isFinite() && d == d.toLong().toDouble()) { "字段 $key 非整数" }
            d.toLong()
        }
    }

    private fun str(value: JsonObject, key: String): String =
        value[key]?.jsonPrimitive?.content ?: throw IllegalArgumentException("缺少字段 $key")

    private fun manifest(value: JsonObject, compact: Boolean): Manifest {
        if (!compact) {
            require(str(value, "type") == "split_files" && str(value, "protocol") == PROTOCOL &&
                integer(value, "version") == 1L && str(value, "event") == "manifest")
        }
        val size = integer(value, "size")
        val chunk = integer(value, if (compact) "chunk" else "chunkSize")
        require(size in 1..MAX_PARTS * 32 * MIB && chunk in MIB..32 * MIB)
        val count = ((size + chunk - 1) / chunk).toInt()
        require(count in 1..MAX_PARTS)
        if (!compact) require(integer(value, "count") == count.toLong())
        val id = str(value, "id")
        val name = str(value, "name")
        val sha = str(value, "sha256")
        val md5 = str(value, "md5")
        val mime = if (compact && !value.containsKey("mime")) "application/octet-stream" else str(value, "mime")
        require(idPattern.matches(id) && safeName(name) && shaPattern.matches(sha) && idPattern.matches(md5))
        require(mime.length <= 160 && mime.none { it == '\r' || it == '\n' || it == '\u0000' })
        return Manifest(id, name, size, mime, chunk, count, sha, md5)
    }

    private fun part(value: JsonObject, manifest: Manifest): Part {
        val index = integer(value, "index")
        require(index >= 0 && index < manifest.count)
        val size = integer(value, "size")
        val sha = str(value, "sha256")
        val key = str(value, "key")
        val messageId = str(value, "messageId")
        require(size == manifest.partSize(index.toInt()) && shaPattern.matches(sha) &&
            keyPattern.matches(key) && idPattern.matches(messageId))
        return Part(index.toInt(), size, sha, key, messageId)
    }

    /** 解析文本消息里的分块 JSON；非分块消息返回 null，不抛异常 */
    fun parse(text: String?): Envelope? = runCatching {
        if (text == null || text.length > 12000 || !text.trimStart().startsWith('{') || !text.contains("split_files")) return null
        val value = json.parseToJsonElement(text) as? JsonObject ?: return null
        if (str(value, "type") != "split_files") return null
        if (value.containsKey("v")) {
            require(integer(value, "v") == 2L)
            return Envelope(manifest(value, true), "manifest")
        }
        require(str(value, "protocol") == PROTOCOL && integer(value, "version") == 1L)
        val event = str(value, "event")
        val m = manifest(if (event == "manifest") value else value["manifest"]?.jsonObject ?: return null, false)
        require(str(value, "id") == m.id)
        when (event) {
            "manifest", "complete" -> Envelope(m, event)
            "index" -> {
                val page = integer(value, "page")
                val pages = integer(value, "pages")
                require(pages == (m.count + 11L) / 12 && page >= 0 && page < pages)
                val entries = value["parts"]?.jsonArray ?: return null
                require(entries.size == minOf(12L, m.count - page * 12).toInt())
                val parts = entries.mapIndexed { n, el ->
                    part(el.jsonObject, m).also { require(it.index.toLong() == page * 12 + n) }
                }
                Envelope(m, event, parts)
            }
            else -> null
        }
    }.getOrNull()

    /** 从 contentType=4 的 `.part` 文件消息兜底还原一个 Part */
    fun fromMessage(message: ChatMessage, manifest: Manifest): Part? = runCatching {
        if (message.isRecalled || message.contentType != 4) return null
        val match = partPattern.matchEntire(message.content.fileName) ?: return null
        if (match.groupValues[1] != manifest.id) return null
        val index = match.groupValues[2].toInt() - 1
        val obj = JsonObject(
            mapOf(
                "index" to JsonPrimitive(index.toString()),
                "size" to JsonPrimitive(message.content.fileSize.toString()),
                "sha256" to JsonPrimitive(match.groupValues[3]),
                "key" to JsonPrimitive(message.content.fileUrl.substringAfterLast('/')),
                "messageId" to JsonPrimitive(message.msgId)
            )
        )
        part(obj, manifest)
    }.getOrNull()

    fun partName(id: String, index: Int, sha256: String) =
        "yh-split-$id-${(index + 1).toString().padStart(5, '0')}-$sha256.part"

    fun safeName(name: String): Boolean = name.isNotBlank() && name.length <= 240 &&
        name !in setOf(".", "..") && !name.endsWith('.') && !name.endsWith(' ') &&
        name.none { it.code < 32 || it.code == 127 || it in "/\\:<>\"|?*" } &&
        !Regex("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?").matches(name)

    fun serialize(manifest: Manifest): String = buildString {
        append('{')
        append("\"type\":\"split_files\",\"v\":2,")
        append("\"id\":\"").append(manifest.id).append('"')
        append(",\"name\":\"").append(manifest.name.replace("\"", "\\\"")).append('"')
        append(",\"size\":").append(manifest.size)
        append(",\"chunk\":").append(manifest.chunkSize)
        append(",\"sha256\":\"").append(manifest.sha256).append('"')
        append(",\"md5\":\"").append(manifest.md5).append('"')
        if (manifest.mime != "application/octet-stream") {
            append(",\"mime\":\"").append(manifest.mime).append('"')
        }
        append('}')
    }
}
