// Based on frameworks/base/core/java/android/text/Html.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Color
import android.graphics.Typeface
import android.text.style.*
import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLTemplateElement
import org.w3c.dom.Node

/** HtmlToSpannedConverter with the browser's inert HTML parser in place of TagSoup. */
object Html {
    const val FROM_HTML_MODE_LEGACY = 0
    const val FROM_HTML_SEPARATOR_LINE_BREAK_PARAGRAPH = 1
    const val FROM_HTML_SEPARATOR_LINE_BREAK_HEADING = 2
    const val FROM_HTML_SEPARATOR_LINE_BREAK_LIST_ITEM = 4
    const val FROM_HTML_SEPARATOR_LINE_BREAK_LIST = 8
    const val FROM_HTML_SEPARATOR_LINE_BREAK_DIV = 16
    const val FROM_HTML_SEPARATOR_LINE_BREAK_BLOCKQUOTE = 32
    const val FROM_HTML_MODE_COMPACT = 63
    const val FROM_HTML_OPTION_USE_CSS_COLORS = 256

    private val headings = floatArrayOf(1.5f, 1.4f, 1.3f, 1.2f, 1.1f, 1f)
    private val cssColors = mapOf(
        "darkgray" to 0xA9A9A9, "darkgrey" to 0xA9A9A9, "gray" to 0x808080, "grey" to 0x808080,
        "lightgray" to 0xD3D3D3, "lightgrey" to 0xD3D3D3, "green" to 0x008000,
    )

    fun fromHtml(source: String, flags: Int = FROM_HTML_MODE_LEGACY): Spanned {
        val template = document.createElement("template") as HTMLTemplateElement
        template.innerHTML = source
        val text = SpannableStringBuilder()
        fun margin(count: Int) {
            if (text.isEmpty()) return
            var n = 0
            while (n < text.length && text[text.lastIndex - n] == '\n') n++
            repeat((count - n).coerceAtLeast(0)) { text.append('\n') }
        }
        fun color(value: String?): Int? {
            if (value.isNullOrBlank()) return null
            val css = if (flags and FROM_HTML_OPTION_USE_CSS_COLORS != 0) cssColors[value.lowercase()] else null
            val rgb = css ?: runCatching { Color.parseColor(value) }.getOrNull() ?: return null
            return rgb or 0xff000000.toInt()
        }
        fun visit(node: Node) {
            if (node.nodeType == Node.TEXT_NODE) {
                for (c in node.textContent.orEmpty()) {
                    if (c != ' ' && c != '\n') text.append(c)
                    else if (text.isNotEmpty() && text.last() != ' ' && text.last() != '\n') text.append(' ')
                }
                return
            }
            val element = node as? Element
            val tag = element?.tagName?.lowercase()
            val separator = when (tag) {
                "br" -> { text.append('\n'); return }
                "img" -> { text.append('\uFFFC'); return }
                "script", "style", "iframe" -> return
                "p" -> FROM_HTML_SEPARATOR_LINE_BREAK_PARAGRAPH
                "h1", "h2", "h3", "h4", "h5", "h6" -> FROM_HTML_SEPARATOR_LINE_BREAK_HEADING
                "li" -> FROM_HTML_SEPARATOR_LINE_BREAK_LIST_ITEM
                "ul" -> FROM_HTML_SEPARATOR_LINE_BREAK_LIST
                "div" -> FROM_HTML_SEPARATOR_LINE_BREAK_DIV
                "blockquote" -> FROM_HTML_SEPARATOR_LINE_BREAK_BLOCKQUOTE
                else -> 0
            }
            val spacing = if (separator and flags == 0) 2 else 1
            if (separator != 0) margin(spacing)
            val start = text.length
            var child = node.firstChild
            while (child != null) {
                visit(child)
                child = child.nextSibling
            }
            if (element == null || text.length == start) return
            fun span(style: Any) = text.setSpan(style, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val style = element.getAttribute("style").orEmpty().split(';').associate {
                it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim()
            }
            when (tag) {
                "b", "strong" -> span(StyleSpan(Typeface.BOLD))
                "em", "cite", "dfn", "i" -> span(StyleSpan(Typeface.ITALIC))
                "big" -> span(RelativeSizeSpan(1.25f))
                "small" -> span(RelativeSizeSpan(0.8f))
                "tt" -> span(TypefaceSpan("monospace"))
                "u" -> span(UnderlineSpan())
                "s", "strike", "del" -> span(StrikethroughSpan())
                "sup" -> span(SuperscriptSpan())
                "sub" -> span(SubscriptSpan())
                "a" -> element.getAttribute("href")?.let { span(URLSpan(it)) }
                "font" -> {
                    element.getAttribute("face")?.let { span(TypefaceSpan(it)) }
                    color(element.getAttribute("color"))?.let { span(ForegroundColorSpan(it)) }
                }
                "span", "p", "li" -> {
                    if (style["text-decoration"].equals("line-through", true)) span(StrikethroughSpan())
                    color(style["background-color"] ?: style["background"])?.let { span(BackgroundColorSpan(it)) }
                    color(style["color"])?.let { span(ForegroundColorSpan(it)) }
                }
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    span(RelativeSizeSpan(headings[tag[1] - '1']))
                    span(StyleSpan(Typeface.BOLD))
                }
            }
            if (separator != 0) {
                margin(spacing)
                val end = if (text.endsWith("\n\n")) text.length - 1 else text.length
                fun paragraph(style: ParagraphStyle) = text.setSpan(style, start, end, Spanned.SPAN_PARAGRAPH)
                when (tag) {
                    "li" -> paragraph(BulletSpan())
                    "blockquote" -> paragraph(QuoteSpan())
                }
                when (style["text-align"]?.lowercase()) {
                    "start" -> paragraph(AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL))
                    "end" -> paragraph(AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE))
                    "center" -> paragraph(AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER))
                }
            }
        }
        visit(template.content)
        return text
    }
}
