// ============================================================
// Uno — MarkdownImageTransformer.kt
// 给 mikepenz markdown 渲染器提供网络图片加载（Coil）。
// 库默认的 NoOpImageTransformer 直接返回 null，图片永远不显示；
// 这里用 rememberAsyncImagePainter 加载，全局 ImageLoader 已带云湖 CDN 的 Referer 防盗链头。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.uno.yhchat.ui.theme.resolveBackgroundUrl

object CoilImageTransformer : ImageTransformer {

    @Composable
    override fun transform(link: String): ImageData {
        val painter = rememberAsyncImagePainter(model = resolveBackgroundUrl(link))
        return ImageData(
            painter = painter,
            modifier = Modifier.fillMaxWidth(),
            contentDescription = link,
            contentScale = ContentScale.FillWidth
        )
    }
}

/** 评论区图片：限高 + 圆角，避免长图把评论列表撑得过长 */
object CommentImageTransformer : ImageTransformer {

    @Composable
    override fun transform(link: String): ImageData {
        val painter = rememberAsyncImagePainter(model = resolveBackgroundUrl(link))
        return ImageData(
            painter = painter,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentDescription = link,
            contentScale = ContentScale.FillWidth
        )
    }
}
