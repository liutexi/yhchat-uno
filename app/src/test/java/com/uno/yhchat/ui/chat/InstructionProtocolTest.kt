package com.uno.yhchat.ui.chat

import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.MsgSendRequest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InstructionProtocolTest {

    @Test
    fun parseInstructionFormAndBuildSubmitJson() {
        val form = """
            [
              {"id":"a1","type":"input","title":"关键词","propsValue":{"label":"关键词","placeholder":"请输入"}},
              {"id":"a2","type":"select","title":"模式","propsValue":{"label":"模式","options":"快速#精准"}},
              {"id":"a3","type":"switch","title":"开启","propsValue":{"label":"开启","defaultValue":"1"}}
            ]
        """.trimIndent()
        val fields = parseInstructionForm(form)
        assertEquals(3, fields.size)
        assertEquals("关键词", fields[0].label)
        assertEquals(listOf("快速", "精准"), fields[1].options)
        assertEquals("1", fields[2].defaultValue)

        val json = buildInstructionFormJson(
            listOf(
                InstructionFormFieldValue("a1", "input", "关键词", "云湖"),
                InstructionFormFieldValue("a2", "select", "模式", "精准", 1, "精准"),
                InstructionFormFieldValue("a3", "switch", "开启", "true")
            )
        )
        val root = JSONObject(json)
        assertEquals("云湖", root.getJSONObject("a1").getString("value"))
        assertEquals(1, root.getJSONObject("a2").getInt("selectIndex"))
        assertEquals("精准", root.getJSONObject("a2").getString("selectValue"))
        assertTrue(root.getJSONObject("a3").getBoolean("value"))
    }

    @Test
    fun msgSendRequestCarriesInstructionIdAndFormJson() {
        val request = MsgSendRequest.newBuilder()
            .setMsgId("msg_1")
            .setChatId("group_1")
            .setChatTypeValue(2)
            .setContentTypeValue(5)
            .setContent(Content.newBuilder().setFormJson("{\"a1\":{}}").build())
            .setInstructionId(123456L)
            .build()
        val decoded = MsgSendRequest.parseFrom(request.toByteArray())
        assertEquals(123456L, decoded.instructionId)
        assertEquals("{\"a1\":{}}", decoded.content.formJson)
        assertEquals(5, decoded.contentTypeValue)
    }
}
