// ============================================================
// Uno — MarkdownImageTransformer.kt
// 给 mikepenz markdown 渲染器提供网络图片加载（Coil）。
// 库默认的 NoOpImageTransformer 直接返回 null，图片永远不显示；
// 这里用 rememberAsyncImagePainter 加载，全局 ImageLoader 已带云湖 CDN 的 Referer 防盗链头。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer

object CoilImageTransformer : ImageTransformer {

    @Composable
    override fun transform(link: String): ImageData {
        val painter = rememberAsyncImagePainter(model = link)
        return ImageData(
            painter = painter,
            modifier = Modifier.fillMaxWidth(),
            contentDescription = link,
            contentScale = ContentScale.FillWidth
        )
    }
}
