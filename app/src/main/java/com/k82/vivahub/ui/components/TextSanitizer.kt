package com.k82.vivahub.ui.components

object TextSanitizer {
    private val hexEntityRegex = Regex("""&#x([0-9a-fA-F]+);""")
    private val decEntityRegex = Regex("""&#([0-9]+);""")
    private val dollarLatexRegex = Regex("""\$([^$\n]{1,160})\$""")
    private val xrightarrowRegex = Regex("""\\xrightarrow\{([^}]*)\}""")
    private val textCmdRegex = Regex("""\\(?:text|mathrm|mathbf)\{([^}]*)\}""")
    private val supBracedRegex = Regex("""\^\{([^}]+)\}""")
    private val subBracedRegex = Regex("""_\{([^}]+)\}""")
    private val supSingleRegex = Regex("""\^([0-9+\-ni])""")
    private val subSingleRegex = Regex("""_([0-9a-zA-Z+\-])""")

    private val supMap = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ'
    )

    private val subMap = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'o' to 'ₒ', 'x' to 'ₓ', 'h' to 'ₕ',
        'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'p' to 'ₚ',
        's' to 'ₛ', 't' to 'ₜ'
    )

    fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var s = hexEntityRegex.replace(input) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null && cp in 1..0x10FFFF) String(Character.toChars(cp)) else m.value
        }
        s = decEntityRegex.replace(s) { m ->
            val cp = m.groupValues[1].toIntOrNull(10)
            if (cp != null && cp in 1..0x10FFFF) String(Character.toChars(cp)) else m.value
        }
        return s
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&times;", "×")
            .replace("&rarr;", "→")
            .replace("&larr;", "←")
            .replace("&harr;", "↔")
            .replace("&ge;", "≥")
            .replace("&le;", "≤")
            .replace("&plusmn;", "±")
            .replace("&deg;", "°")
            .replace("&alpha;", "α")
            .replace("&beta;", "β")
            .replace("&gamma;", "γ")
            .replace("&delta;", "δ")
            .replace("&mu;", "μ")
            .replace("&epsilon;", "ε")
            .replace("&approx;", "≈")
            .replace("&amp;", "&")
    }

    fun formatInlineLatex(input: String): String {
        if (!input.contains('$') && !input.contains('\\')) return input
        var out = dollarLatexRegex.replace(input) { m ->
            val inner = m.groupValues[1]
            if (inner.contains('\\') || inner.contains('^') || inner.contains('_')) {
                transformLatexBody(inner)
            } else {
                m.value
            }
        }
        if (out.contains('\\')) {
            out = transformLatexBody(out)
        }
        return out
    }

    private fun transformLatexBody(raw: String): String {
        var s = raw
        s = s.replace("\\^{\\circ}", "°")
            .replace("^\\circ", "°")
            .replace("\\circ", "°")
        s = xrightarrowRegex.replace(s) { m ->
            val lbl = m.groupValues[1].trim()
            if (lbl.isEmpty()) " → " else " —($lbl)→ "
        }
        for (pass in 0..2) {
            val next = textCmdRegex.replace(s) { it.groupValues[1] }
            if (next == s) break
            s = next
        }
        s = s
            .replace("\\rightleftharpoons", "⇌")
            .replace("\\leftrightarrow", "↔")
            .replace("\\rightarrow", "→")
            .replace("\\leftarrow", "←")
            .replace("\\implies", "⇒")
            .replace("\\times", "×")
            .replace("\\cdot", "·")
            .replace("\\approx", "≈")
            .replace("\\leq", "≤")
            .replace("\\geq", "≥")
            .replace("\\le", "≤")
            .replace("\\ge", "≥")
            .replace("\\pm", "±")
            .replace("\\epsilon", "ε")
            .replace("\\alpha", "α")
            .replace("\\beta", "β")
            .replace("\\gamma", "γ")
            .replace("\\delta", "δ")
            .replace("\\mu", "μ")
            .replace("\\log", "log")
            .replace("\\ln", "ln")

        s = supBracedRegex.replace(s) { m -> toUnicodeSup(m.groupValues[1]) }
        s = subBracedRegex.replace(s) { m -> toUnicodeSub(m.groupValues[1]) }
        s = supSingleRegex.replace(s) { m -> toUnicodeSup(m.groupValues[1]) }
        s = subSingleRegex.replace(s) { m -> toUnicodeSub(m.groupValues[1]) }
        return s
    }

    private fun toUnicodeSup(raw: String): String {
        val mapped = raw.map { supMap[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") { it.toString() } else "^($raw)"
    }

    private fun toUnicodeSub(raw: String): String {
        val mapped = raw.map { subMap[it] }
        return if (mapped.all { it != null }) mapped.joinToString("") { it.toString() } else raw
    }

    fun sanitizePlainText(input: String): String {
        if (input.isEmpty()) return input
        return formatInlineLatex(decodeHtmlEntities(input))
    }
}
