package androidx.compose.ui.text

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLTemplateElement
import org.w3c.dom.Node

fun AnnotatedString.Companion.fromHtml(
    htmlString: String,
    linkStyles: TextLinkStyles? = null,
    linkInteractionListener: LinkInteractionListener? = null,
    styleForElement: ((Element) -> SpanStyle?)? = null,
): AnnotatedString {
    val template = (document.createElement("template") as HTMLTemplateElement).apply { innerHTML = htmlString }
    val result = AnnotatedString.Builder()
    var last: Char? = null
    fun append(text: String) {
        if (text.isEmpty()) return
        result.append(text)
        last = text.last()
    }
    fun lineBreak() {
        if (last != null && last != '\n') append("\n")
    }
    fun visit(node: Node) {
        if (node.nodeType == Node.TEXT_NODE) {
            val text = node.textContent.orEmpty().replace(htmlWhitespace, " ")
            append(if (last == null || last == ' ' || last == '\n') text.trimStart(' ') else text)
            return
        }
        val element = node as? Element
        val tag = element?.tagName?.lowercase()
        if (tag in setOf("script", "style", "iframe")) return
        if (tag == "br") {
            append("\n")
            return
        }
        val block = tag in htmlBlocks
        if (block) lineBreak()
        val start = result.length
        var child = node.firstChild
        while (child != null) {
            visit(child)
            child = child.nextSibling
        }
        val end = result.length
        if (start < end) {
            val style = when (tag) {
                "b", "strong" -> SpanStyle(fontWeight = FontWeight.Bold)
                "i", "em", "cite", "dfn" -> SpanStyle(fontStyle = FontStyle.Italic)
                "u" -> SpanStyle(textDecoration = TextDecoration.Underline)
                "s", "strike", "del" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                "tt", "code" -> SpanStyle(fontFamily = FontFamily.Monospace)
                "sub" -> SpanStyle(baselineShift = BaselineShift.Subscript)
                "sup" -> SpanStyle(baselineShift = BaselineShift.Superscript)
                "big" -> SpanStyle(fontSize = 1.25.em)
                "small" -> SpanStyle(fontSize = 0.8.em)
                else -> null
            }
            if (style != null) result.addStyle(style, start, end)
            element?.let { styleForElement?.invoke(it) }?.let { result.addStyle(it, start, end) }
            if (tag == "a") {
                val url = (node as Element).getAttribute("href").orEmpty().trim()
                val scheme = url.substringBefore(':', "").lowercase()
                if (url.isNotEmpty() && scheme !in setOf("javascript", "vbscript", "data")) {
                    result.addLink(LinkAnnotation.Url(url, linkStyles, linkInteractionListener), start, end)
                }
            }
        }
        if (block) lineBreak()
    }
    visit(template.content)
    return result.toAnnotatedString()
}

private val htmlWhitespace = Regex("[ \\t\\r\\n\\u000c]+")
private val htmlBlocks = setOf("p", "div", "blockquote", "li", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6")
