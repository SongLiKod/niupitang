package com.niupitang.core.common

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 可配置唤醒词的匹配纯逻辑。
 *
 * 只在句首（允许「嗯 / 那个 / 你好」等口头填充）匹配唤醒词，并且允许唤醒词
 * 中间有空格、逗号或系统识别加上的标点。默认使用叠词「小唐小唐」，
 * 避免用户正常聊天时误唤醒。
 *
 * 默认词额外兼容常见同音识别结果（小糖 / 小汤 / 小堂 / 小棠 / 小塘），
 * 因为「小唐」不是高频词，系统语音识别很容易写成「小糖」。
 */
object VoiceWakePhrase {

    const val MIN_PHRASE_LENGTH = 2
    const val MAX_PHRASE_LENGTH = 12

    private val leadingFillers = listOf(
        "那个", "你好", "请问", "嗯", "呃", "啊", "哦", "喂", "哎", "诶", "嘿",
        "我说", "麻烦", "请",
    )

    private val wakeOnlySuffixes = setOf(
        "在吗", "在不在", "你好", "嗨", "醒醒", "出来", "呀", "啊", "哦", "呢", "嗯",
    )

    private val defaultNameHalves = listOf("小唐", "小糖", "小汤", "小堂", "小棠", "小塘")

    /** 默认词的常见同音/漏字变体；只在用户使用默认词组时启用。 */
    private val defaultAliases: List<String> = buildList {
        for (first in defaultNameHalves) {
            for (second in defaultNameHalves) add(first + second)
        }
        // 系统偶尔会把叠词压成「小糖糖」这类三字结果。
        for (name in defaultNameHalves) add(name + name.removePrefix("小"))
    }

    private val defaultAliasSet = defaultAliases.toSet()

    private val regexCache = ConcurrentHashMap<String, Regex>()

    /** 设置页保存前使用：去掉空格和标点，只保留可识别的字/数字。 */
    fun normalizePhrase(raw: String): String = raw
        .filter { it.isLetterOrDigit() }
        .lowercase(Locale.ROOT)

    fun isValidPhrase(raw: String): Boolean {
        val normalized = normalizePhrase(raw)
        return normalized.length in MIN_PHRASE_LENGTH..MAX_PHRASE_LENGTH
    }

    /** 建议用户输入叠词；只用于设置页提示，不阻止保存。 */
    fun looksRepeated(phrase: String): Boolean {
        val normalized = normalizePhrase(phrase)
        if (normalized.length < 2 || normalized.length % 2 != 0) return false
        val half = normalized.length / 2
        return normalized.take(half) == normalized.drop(half)
    }

    fun containsWakeWord(
        text: String,
        phrase: String = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
    ): Boolean = aliasesFor(phrase).any { matchWakeWord(text, it) != null }

    /** 返回唤醒词后面的任务文本；只说唤醒词或「在吗」时返回空串。 */
    fun commandAfterWakeWord(
        text: String,
        phrase: String = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
    ): String = aliasesFor(phrase)
        .mapNotNull { commandFor(text, it) }
        .maxByOrNull { it.length }
        ?: ""

    private fun aliasesFor(phrase: String): List<String> {
        val normalized = normalizePhrase(phrase)
        if (normalized in defaultAliasSet) return defaultAliases
        return listOf(normalized)
    }

    private fun commandFor(text: String, phrase: String): String? {
        val wake = matchWakeWord(text, phrase) ?: return null
        var command = wake.text.substring(wake.match.range.last + 1).trimEdges()
        command = command.trimStart('呀', '啊', '哦', '呢', '吧').trimEdges()
        command = command.trimEnd('呀', '啊', '哦', '呢', '吧').trimEdges()
        return if (command in wakeOnlySuffixes) "" else command
    }

    private fun matchWakeWord(text: String, phrase: String): WakeMatch? {
        val normalizedPhrase = normalizePhrase(phrase)
        if (normalizedPhrase.length !in MIN_PHRASE_LENGTH..MAX_PHRASE_LENGTH) return null
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val regex = regexFor(normalizedPhrase) ?: return null
        // 先按原句匹配；用户自定义的唤醒词本身可能以「你好」等填充词开头。
        // 原句不匹配时，再尝试去掉句首口头填充词。
        val candidates = buildList {
            add(raw)
            val stripped = stripLeadingFillers(raw)
            if (stripped.isNotEmpty() && stripped != raw) add(stripped)
        }
        for (candidate in candidates) {
            val match = regex.find(candidate) ?: continue
            return WakeMatch(candidate, match)
        }
        return null
    }

    private fun regexFor(normalizedPhrase: String): Regex? {
        regexCache[normalizedPhrase]?.let { return it }
        val pattern = buildString {
            append('^')
            normalizedPhrase.forEachIndexed { index, char ->
                if (index > 0) append("[\\s\\p{P}]*")
                append(Regex.escape(char.toString()))
            }
            // 唤醒词末尾可能跟着逗号、句号或空格，一并吃掉。
            append("[\\s\\p{P}]*")
        }
        val compiled = runCatching {
            Regex(pattern, RegexOption.IGNORE_CASE)
        }.getOrNull() ?: return null
        regexCache[normalizedPhrase] = compiled
        return compiled
    }

    private data class WakeMatch(val text: String, val match: MatchResult)

    private fun stripLeadingFillers(text: String): String {
        var cleaned = text.trimEdges()
        var changed = true
        while (changed && cleaned.isNotEmpty()) {
            changed = false
            for (filler in leadingFillers) {
                if (cleaned.startsWith(filler, ignoreCase = true) &&
                    cleaned.length > filler.length
                ) {
                    cleaned = cleaned.removePrefixIgnoreCase(filler).trimEdges()
                    changed = true
                    break
                }
            }
        }
        return cleaned
    }

    private fun String.removePrefixIgnoreCase(prefix: String): String =
        if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else this

    private fun String.trimEdges(): String = trim { it.isWhitespace() || it.isEdgePunctuation() }

    private fun Char.isEdgePunctuation(): Boolean = when (category) {
        CharCategory.CONNECTOR_PUNCTUATION,
        CharCategory.DASH_PUNCTUATION,
        CharCategory.START_PUNCTUATION,
        CharCategory.END_PUNCTUATION,
        CharCategory.INITIAL_QUOTE_PUNCTUATION,
        CharCategory.FINAL_QUOTE_PUNCTUATION,
        CharCategory.OTHER_PUNCTUATION,
        -> true

        else -> false
    }
}
