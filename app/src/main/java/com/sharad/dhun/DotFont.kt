package com.sharad.dhun

import java.text.Normalizer

/* A 5 by 7 dot-matrix alphabet, like the ones on old displays. Pure logic, so it can be unit tested. */

const val DOT_ROWS = 7

/** Five columns for each character from space to tilde. The lowest bit is the top dot. */
private const val GLYPHS =
    "0000000000" + "00005F0000" + "0007000700" + "147F147F14" + "242A7F2A12" + "2313086462" + "3649562050" + "0000070000" +
    "001C224100" + "0041221C00" + "2A1C7F1C2A" + "08083E0808" + "0050300000" + "0808080808" + "0060600000" + "2010080402" +
    "3E5149453E" + "00427F4000" + "4261514946" + "2141454B31" + "1814127F10" + "2745454539" + "3C4A494930" + "0171090503" +
    "3649494936" + "064949291E" + "0036360000" + "0056360000" + "0814224100" + "1414141414" + "4122140800" + "0201510906" +
    "324979413E" + "7E1111117E" + "7F49494936" + "3E41414122" + "7F4141221C" + "7F49494941" + "7F09090901" + "3E4149497A" +
    "7F0808087F" + "00417F4100" + "2040413F01" + "7F08142241" + "7F40404040" + "7F020C027F" + "7F0408107F" + "3E4141413E" +
    "7F09090906" + "3E4151215E" + "7F09192946" + "4649494931" + "01017F0101" + "3F4040403F" + "1F2040201F" + "3F4038403F" +
    "6314081463" + "0708700807" + "6151494543" + "007F414100" + "0204081020" + "0041417F00" + "0402010204" + "4040404040" +
    "0001020400" + "2054545478" + "7F48444438" + "3844444420" + "384444487F" + "3854545418" + "087E090102" + "0C5252523E" +
    "7F08040478" + "00447D4000" + "2040443D00" + "7F10284400" + "00417F4000" + "7C04180478" + "7C08040478" + "3844444438" +
    "7C14141408" + "081414187C" + "7C08040408" + "4854545420" + "043F444020" + "3C4040207C" + "1C2040201C" + "3C4030403C" +
    "4428102844" + "0C5050503C" + "4464544C44" + "0008364100" + "00007F0000" + "0041360800" + "1008081008"

/** The text in plain letters, or null if it needs another script. Accents are dropped, because seven dots leave no room for them. */
fun plainLetters(s: String): String? {
    val t = Normalizer.normalize(s, Normalizer.Form.NFKD).replace(Regex("[\\u0300-\\u036f]"), "")
        .replace(Regex("[\\u2018\\u2019\\u02bc]"), "'").replace(Regex("[\\u201c\\u201d]"), "\"").replace(Regex("[\\u2010-\\u2015]"), "-").replace('\u2022', '*')
        .replace("\u00df", "ss").replace('\u00f8', 'o').replace('\u00d8', 'O').replace("\u00e6", "ae").replace("\u00c6", "AE").replace('\u0142', 'l').replace(Regex("\\s"), " ")
    return if (t.all { it in ' '..'~' }) t else null
}

/** One number for each column of dots, or null if the text isn't in plain letters. Narrow letters take less room. */
fun dotColumns(s: String): IntArray? {
    val t = plainLetters(s) ?: return null
    val out = ArrayList<Int>()
    for (c in t) {
        val i = (c - ' ') * 10
        val five = List(5) { GLYPHS.substring(i + it * 2, i + it * 2 + 2).toInt(16) }
        if (out.isNotEmpty()) out += 0
        if (c == ' ') { out += 0; out += 0 } else out += five.dropWhile { it == 0 }.dropLastWhile { it == 0 }
    }
    return out.toIntArray()
}
