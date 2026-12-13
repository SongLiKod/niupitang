package com.niupitang.core.common

/**
 * 唤醒词匹配纯逻辑。
 *
 * 只在句首（允许「嗯 / 那个 / 你好」等口头填充）匹配唤醒词，避免用户
 * 正常聊天说「我想买牛皮糖」时误唤醒。匹配前会去掉空白和首尾标点。
 */
object VoiceWakePhrase {

    private val whitespace = Regex("""\s+""")
    private val edgePunctuation = "，,。.!！?？、：:；;~～"

    private val leadingFillers = listOf(
        "那个", "你好", "嗯", "呃", "啊", "哦", "喂", "请",
    )

    private val wakeOnlySuffixes = setOf(
        "在吗", "在不在", "你好", "嗨", "醒醒", "出来", "呀", "啊", "哦", "呢", "嗯",
    )

    fun containsWakeWord(text: String): Boolean = wakeWordIn(text) != null

    /** 返回唤醒词后面的任务文本；只说唤醒词或「在吗」时返回空串。 */
    fun commandAfterWakeWord(text: String): String {
        val cleaned = cleanedForMatch(text)
        val wakeWord = VoiceWakeContract.WAKE_WORDS.firstOrNull { cleaned.startsWith(it) }
            ?: return ""
        var command = cleaned.removePrefix(wakeWord).trimEdges()
        command = command.trimEnd('呀', '啊', '哦', '呢', '吧').trimEdges()
        return if (command in wakeOnlySuffixes) "" else command
    }

    private fun wakeWordIn(text: String): String? {
        val cleaned = cleanedForMatch(text)
        return VoiceWakeContract.WAKE_WORDS.firstOrNull { cleaned.startsWith(it) }
    }

    private fun cleanedForMatch(text: String): String {
        var cleaned = text.replace(whitespace, "").trimEdges()
        var changed = true
        while (changed && cleaned.isNotEmpty()) {
            changed = false
            for (filler in leadingFillers) {
                if (cleaned.startsWith(filler) && cleaned.length > filler.length) {
                    cleaned = cleaned.removePrefix(filler).trimEdges()
                    changed = true
                    break
                }
            }
        }
        return cleaned
    }

    private fun String.trimEdges(): String = trim { it.isWhitespace() || it in edgePunctuation }
}
