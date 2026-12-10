/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.net.URI
import java.net.URLDecoder

sealed interface HtmlSegment {
    data class TextBlock(val text: String, val links: List<LinkSpan>) : HtmlSegment
    data class ImageBlock(val src: String) : HtmlSegment
}

data class LinkSpan(
    val start: Int,
    val end: Int,
    val url: String,
)

object HtmlUtils {
    private val URL_LINK_REGEX = Regex("(https?://\\S+)")

    fun getHostnameFromLink(link: String): String? {
        if (link.contains("://")) {
            try {
                val maybeUri = URI.create(link)
                val host = maybeUri.host
                if (!host.isNullOrEmpty()) {
                    return host
                }
            } catch (_: IllegalArgumentException) {
                // Invalid URI
            }
        }
        return null
    }

    fun markupOutgoingMessage(message: String): String {
        return URL_LINK_REGEX.replace(message) { match ->
            val url = match.value
            "<a href=\"$url\">$url</a>"
        }.replace("\n", "<br>")
    }

    fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        return Jsoup.parseBodyFragment(html).text()
    }

    fun formatTtsText(html: String, shortLinks: Boolean, shortLinkFormatter: (String) -> String): String {
        val doc = Jsoup.parseBodyFragment(html)
        if (shortLinks) {
            for (anchor in doc.getElementsByTag("a")) {
                val href = anchor.attr("href")
                if (href.isNotEmpty() && href == anchor.text()) {
                    val host = getHostnameFromLink(href)
                    if (host != null) {
                        anchor.text(shortLinkFormatter(host))
                    }
                }
            }
        }
        return doc.text()
    }

    fun parseRichSegments(html: String): List<HtmlSegment> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parseBodyFragment(html)
        val segments = mutableListOf<HtmlSegment>()
        val textBuilder = StringBuilder()
        val links = mutableListOf<LinkSpan>()

        fun flushText() {
            val raw = textBuilder.toString().trim('\n')
            if (raw.isNotEmpty()) {
                // Adjust offsets if leading newlines were trimmed
                val leadingTrim = textBuilder.indexOf(raw)
                val adjustedLinks = links.mapNotNull { span ->
                    val s = (span.start - leadingTrim).coerceAtLeast(0)
                    val e = (span.end - leadingTrim).coerceAtMost(raw.length)
                    if (s < e) LinkSpan(s, e, span.url) else null
                }
                segments += HtmlSegment.TextBlock(raw, adjustedLinks)
            }
            textBuilder.clear()
            links.clear()
        }

        fun walk(node: Node) {
            when (node) {
                is TextNode -> {
                    textBuilder.append(node.text())
                }
                is Element -> {
                    when (node.tagName().lowercase()) {
                        "br" -> textBuilder.append('\n')
                        "p", "div", "li" -> {
                            if (textBuilder.isNotEmpty() && !textBuilder.endsWith('\n')) {
                                textBuilder.append('\n')
                            }
                            if (node.tagName().lowercase() == "li") {
                                textBuilder.append("• ")
                            }
                            node.childNodes().forEach(::walk)
                            if (textBuilder.isNotEmpty() && !textBuilder.endsWith('\n')) {
                                textBuilder.append('\n')
                            }
                        }
                        "a" -> {
                            val href = node.attr("href").trim()
                            val start = textBuilder.length
                            node.childNodes().forEach(::walk)
                            val end = textBuilder.length
                            if (href.isNotEmpty() && start < end) {
                                links += LinkSpan(start, end, href)
                            }
                        }
                        "img" -> {
                            val src = node.attr("src").trim()
                            if (src.isNotEmpty()) {
                                flushText()
                                segments += HtmlSegment.ImageBlock(src)
                            }
                        }
                        else -> node.childNodes().forEach(::walk)
                    }
                }
            }
        }

        doc.body().childNodes().forEach(::walk)
        flushText()
        return segments
    }

    fun decodeBase64Image(src: String): Bitmap? {
        return runCatching {
            val decoded = URLDecoder.decode(src, "UTF-8")
            if (!decoded.startsWith("data:image")) return null
            val commaIndex = decoded.indexOf(',')
            if (commaIndex < 0) return null
            val payload = decoded.substring(commaIndex + 1)
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
