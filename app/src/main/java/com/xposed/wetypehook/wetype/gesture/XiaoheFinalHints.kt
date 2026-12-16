package com.xposed.wetypehook.wetype.gesture

import org.json.JSONObject

/**
 * 小鹤双拼 26 键韵母表，以及「一键一韵母」到「一键两韵母」的取舍。
 *
 * ## 为什么要有这张表
 *
 * 双拼把韵母压进第二键，初学时唯一的障碍就是「这个键到底管哪个韵母」。把韵母直接印在
 * 键帽下半部分，等于给键盘贴了一张随身的键位图 —— 这正是本模块手势角标空出来的位置，
 * 所以提示是**替换**下滑手势的动作名，而不是另起一行。
 *
 * ## 表的口径
 *
 * 与通行的小鹤双拼键位图逐键一致（zh→V、ch→I、sh→U 只影响音节首键，韵母键位不受影响）：
 *
 * ```
 * q(iu) w(ei) e(e)  r(uan)   t(ue)  y(un)  u(u) i(i) o(uo)  p(ie)
 * a(a)  s(ong) d(ai) f(en)  g(eng)  h(ang) j(an) k(ing) l(iang)
 * z(ou) x(ua)  c(ao) v(ui)  b(in)   n(iao) m(ian)
 * ```
 *
 * `üe / üan / ün` 与 `ue / uan / un` 是同一个韵母的两种写法（j、q、x、y 后省两点），
 * 所以 T/R/Y 三键只给一个写法 `ue / uan / un`，不占二选一。
 *
 * ## 二选一
 *
 * 真正一号键管两个不同韵母的是六个键：`o(uo/o) s(ong/iong) k(ing/uai) l(iang/uang)
 * x(ua/ia) v(ui/ü)`。按键位置决定含义本来无歧义，但**提示只有一行**，用户需要看到自己
 * 最常打的那个，于是每个键给一个二选一，缺省显示第一个（图上排在前面的那个）。
 *
 * 纯 Kotlin + org.json，不碰 Android 运行时，单测直接喂值。
 */
internal object XiaoheFinalHints {

    /** 一个键上的韵母：一定有 [primary]，部分键还有 [secondary]。 */
    data class Hint(val primary: String, val secondary: String? = null) {

        val isDual: Boolean get() = secondary != null

        /** 取第 [index] 个写法；越界一律回到 [primary]，坏配置不会画出空格子。 */
        fun display(index: Int): String =
            if (index == 1) secondary ?: primary else primary
    }

    /**
     * 26 键韵母表，顺序即键盘布局顺序（便于 UI 与测试逐行核对）。
     *
     * 用 `linkedMapOf` 而不是 `mapOf`：迭代顺序是这张表对外的第二份语义，界面上「二选一」
     * 那一组按键就按这个顺序排，不另外维护一份键位次序。
     */
    private val TABLE: Map<Char, Hint> = linkedMapOf(
        'q' to Hint("iu"),
        'w' to Hint("ei"),
        'e' to Hint("e"),
        'r' to Hint("uan"),
        't' to Hint("ue"),
        'y' to Hint("un"),
        'u' to Hint("u"),
        'i' to Hint("i"),
        'o' to Hint("uo", "o"),
        'p' to Hint("ie"),
        'a' to Hint("a"),
        's' to Hint("ong", "iong"),
        'd' to Hint("ai"),
        'f' to Hint("en"),
        'g' to Hint("eng"),
        'h' to Hint("ang"),
        'j' to Hint("an"),
        'k' to Hint("ing", "uai"),
        'l' to Hint("iang", "uang"),
        'z' to Hint("ou"),
        'x' to Hint("ua", "ia"),
        'c' to Hint("ao"),
        'v' to Hint("ui", "ü"),
        'b' to Hint("in"),
        'n' to Hint("iao"),
        'm' to Hint("ian")
    )

    /** 全部韵母键，按键盘布局顺序。 */
    val keys: List<Char> get() = TABLE.keys.toList()

    /** 一键两韵母、需要二选一的键，顺序同上。 */
    val dualKeys: List<Char> get() = TABLE.filterValues { it.isDual }.keys.toList()

    fun hintOf(key: Char): Hint? = TABLE[key.lowercaseChar()]

    /** 该键是否有韵母提示（26 个字母键都有，非字母键没有）。 */
    fun hasHint(key: Char): Boolean = TABLE.containsKey(key.lowercaseChar())

    /**
     * 键上应当画的韵母；非字母键返回 null。
     *
     * [choices] 是落盘的二选一结果（键 → 0/1），缺省与越界都落在第一个写法上。
     */
    fun hintFor(key: Char, choices: Map<Char, Int> = emptyMap()): String? {
        val hint = hintOf(key) ?: return null
        if (!hint.isDual) return hint.primary
        return hint.display(choices[key.lowercaseChar()] ?: 0)
    }

    /**
     * 解析二选一配置。
     *
     * 只收「表里真有的双韵母键」与 0/1 两种取值：坏键、坏值、坏 JSON 一律忽略 —— 配置是
     * 随备份/WebDAV 走的，旧设备写进来的东西不能把键盘画崩。
     */
    fun parseChoices(json: String?): Map<Char, Int> {
        if (json.isNullOrEmpty()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = mutableMapOf<Char, Int>()
            obj.keys().forEach { key ->
                if (key.length != 1) return@forEach
                val char = key[0].lowercaseChar()
                val hint = TABLE[char] ?: return@forEach
                if (!hint.isDual) return@forEach
                val index = obj.optInt(key, 0)
                if (index == 1) result[char] = 1
            }
            result
        }.getOrDefault(emptyMap())
    }

    /** 序列化二选一配置：只写非默认（第二个写法）的键，空配置就是空串。 */
    fun serializeChoices(choices: Map<Char, Int>): String {
        val obj = JSONObject()
        choices.forEach { (char, index) ->
            val hint = TABLE[char.lowercaseChar()] ?: return@forEach
            if (!hint.isDual || index != 1) return@forEach
            obj.put(char.lowercaseChar().toString(), 1)
        }
        return if (obj.length() == 0) "" else obj.toString()
    }
}
