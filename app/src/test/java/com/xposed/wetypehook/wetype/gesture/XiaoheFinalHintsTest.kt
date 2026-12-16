package com.xposed.wetypehook.wetype.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 钉住小鹤双拼的键位与「二选一」的读写口径。
 *
 * 这张表一旦错一个键，键盘上就会一直印着错的韵母，而且看起来跟对的没区别 —— 只有真正
 * 按韵母打字的人才会发现。所以这里逐键核对，而不是抽查几个。
 */
class XiaoheFinalHintsTest {

    @Test
    fun everyLetterKeyCarriesItsFinal() {
        val expected = mapOf(
            'q' to "iu", 'w' to "ei", 'e' to "e", 'r' to "uan", 't' to "ue",
            'y' to "un", 'u' to "u", 'i' to "i", 'o' to "uo", 'p' to "ie",
            'a' to "a", 's' to "ong", 'd' to "ai", 'f' to "en", 'g' to "eng",
            'h' to "ang", 'j' to "an", 'k' to "ing", 'l' to "iang",
            'z' to "ou", 'x' to "ua", 'c' to "ao", 'v' to "ui", 'b' to "in",
            'n' to "iao", 'm' to "ian"
        )
        expected.forEach { (key, final) ->
            assertEquals("$key 键的缺省韵母", final, XiaoheFinalHints.hintFor(key))
        }
        assertEquals(26, XiaoheFinalHints.keys.size)
        assertEquals(expected.keys.toList(), XiaoheFinalHints.keys)
    }

    @Test
    fun onlySixKeysCarryTwoFinals() {
        assertEquals(
            listOf('o', 's', 'k', 'l', 'x', 'v'),
            XiaoheFinalHints.dualKeys
        )
        // 双韵母键的第二个写法，是二选一开关真正要切换的那一档。
        assertEquals("o", XiaoheFinalHints.hintOf('o')?.secondary)
        assertEquals("iong", XiaoheFinalHints.hintOf('s')?.secondary)
        assertEquals("uai", XiaoheFinalHints.hintOf('k')?.secondary)
        assertEquals("uang", XiaoheFinalHints.hintOf('l')?.secondary)
        assertEquals("ia", XiaoheFinalHints.hintOf('x')?.secondary)
        assertEquals("ü", XiaoheFinalHints.hintOf('v')?.secondary)
        // umlaut 只是同一韵母的省写，不占二选一。
        assertFalse(XiaoheFinalHints.hintOf('t')!!.isDual)
        assertFalse(XiaoheFinalHints.hintOf('r')!!.isDual)
        assertFalse(XiaoheFinalHints.hintOf('y')!!.isDual)
    }

    @Test
    fun nonLetterKeysHaveNoHint() {
        assertNull(XiaoheFinalHints.hintFor('1'))
        assertNull(XiaoheFinalHints.hintFor(' '))
        assertNull(XiaoheFinalHints.hintFor('\u0000'))
        assertFalse(XiaoheFinalHints.hasHint(','))
        assertTrue(XiaoheFinalHints.hasHint('Q'))
    }

    @Test
    fun choicesSwitchWhichFinalIsDrawn() {
        assertEquals("uo", XiaoheFinalHints.hintFor('o'))
        assertEquals("o", XiaoheFinalHints.hintFor('o', mapOf('o' to 1)))
        assertEquals("uo", XiaoheFinalHints.hintFor('o', mapOf('o' to 0)))
        // 越界与垃圾值一律回到第一个写法，不画空格子。
        assertEquals("uo", XiaoheFinalHints.hintFor('o', mapOf('o' to 7)))
        // 单韵母键不受二选一影响。
        assertEquals("iu", XiaoheFinalHints.hintFor('q', mapOf('q' to 1)))
        // 大写键也认。
        assertEquals("o", XiaoheFinalHints.hintFor('O', mapOf('o' to 1)))
    }

    @Test
    fun emptyChoicesKeepEveryKeyOnItsPrimaryFinal() {
        assertEquals("", XiaoheFinalHints.serializeChoices(emptyMap()))
        assertTrue(XiaoheFinalHints.parseChoices(null).isEmpty())
        assertTrue(XiaoheFinalHints.parseChoices("").isEmpty())
        // 全是第一个写法：不写任何键。
        assertEquals(
            "",
            XiaoheFinalHints.serializeChoices(mapOf('o' to 0, 'k' to 0))
        )
    }

    @Test
    fun choicesSurviveARoundTrip() {
        val original = mapOf('o' to 1, 'k' to 1, 'v' to 1)
        val json = XiaoheFinalHints.serializeChoices(original)
        assertEquals(original, XiaoheFinalHints.parseChoices(json))
    }

    @Test
    fun junkConfigIsIgnoredInsteadOfBreakingTheKeyboard() {
        // 非双韵母键、未知键、坏 JSON：全部丢掉，不抛。
        assertEquals(emptyMap<Char, Int>(), XiaoheFinalHints.parseChoices("{o"))
        assertEquals(emptyMap<Char, Int>(), XiaoheFinalHints.parseChoices(""))
        assertEquals(
            mapOf('o' to 1),
            XiaoheFinalHints.parseChoices("""{"o":1,"q":1,"zz":1,"k":0}""")
        )
    }

    @Test
    fun serializationNeverWritesAnythingButTheSecondFinal() {
        // 传进来的值不是 0/1 的一律不写，避免把脏值带进偏好文件。
        val json = XiaoheFinalHints.serializeChoices(mapOf('o' to 1, 's' to 5, 'q' to 1))
        assertEquals(mapOf('o' to 1), XiaoheFinalHints.parseChoices(json))
    }
}
