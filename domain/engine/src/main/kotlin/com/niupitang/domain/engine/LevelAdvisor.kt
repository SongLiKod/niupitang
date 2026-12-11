package com.niupitang.domain.engine

import com.niupitang.domain.model.StrengthLevel

object LevelAdvisor {

    enum class Consequence { NONE, FIXABLE, MISS_TODAY, IRREVERSIBLE }
    enum class Window { ANYTIME, TODAY, EXACT }

    data class Advice(val level: StrengthLevel, val reason: String)

    /** 取两问结果中较高的一档，并给出理由句。 */
    fun recommend(consequence: Consequence, window: Window): Advice {
        val byConsequence = when (consequence) {
            Consequence.NONE -> StrengthLevel.L1
            Consequence.FIXABLE -> StrengthLevel.L2
            Consequence.MISS_TODAY -> StrengthLevel.L3
            Consequence.IRREVERSIBLE -> StrengthLevel.L4
        }
        val byWindow = when (window) {
            Window.ANYTIME -> StrengthLevel.L1
            Window.TODAY -> StrengthLevel.L2
            Window.EXACT -> StrengthLevel.L3
        }
        val level = maxOf(byConsequence, byWindow)
        return Advice(level, reasonOf(level))
    }

    fun defaultWhenSkipped(): StrengthLevel = StrengthLevel.L2

    private fun reasonOf(level: StrengthLevel): String = when (level) {
        StrengthLevel.L1 -> "建议糖霜档——这件事错过了也没什么，留个痕就行"
        StrengthLevel.L2 -> "建议粘手档——今天补得回来，但别让它飘走"
        StrengthLevel.L3 -> "建议拉丝档——错过当天就补不回来了"
        StrengthLevel.L4 -> "建议糊住档——这件事不可挽回，值得被烦"
    }
}
