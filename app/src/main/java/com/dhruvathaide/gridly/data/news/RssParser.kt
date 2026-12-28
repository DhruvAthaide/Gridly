package com.dhruvathaide.gridly.data.news

import android.text.Html
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

data class NewsArticle(
    val title: String,
    val link: String,
    val source: String,
    val publishedAt: Instant?,
    val summary: String,
    val imageUrl: String?
)

private const val MAX_SUMMARY_LENGTH = 220

private data class ItemDraft(
    var title: String,
    var link: String,
    var pubDate: String,
    var description: String,
    var imageUrl: String?
)

/** Parses an RSS 2.0 document. Throws [IOException] for anything that isn't a feed with items. */
fun parseRss(xml: String, source: String): List<NewsArticle> {
    val articles: MutableList<NewsArticle> = mutableListOf()
    try {
        val factory: XmlPullParserFactory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser: XmlPullParser = factory.newPullParser()
        // Some feeds carry a DOCTYPE the pull parser rejects.
        parser.setInput(StringReader(xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t').replace(Regex("<!DOCTYPE[^>]*>"), "")))

        var draft: ItemDraft? = null
        var event: Int = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val name: String = parser.name?.lowercase(Locale.ROOT).orEmpty()
            val current: ItemDraft? = draft
            if (event == XmlPullParser.START_TAG && name == "item") {
                draft = ItemDraft("", "", "", "", null)
            } else if (event == XmlPullParser.START_TAG && current != null) {
                when (name) {
                    "title" -> current.title = readText(parser)
                    "link" -> current.link = readText(parser)
                    "pubdate" -> current.pubDate = readText(parser)
                    "description" -> current.description = readText(parser)
                    "enclosure", "media:content", "media:thumbnail" -> {
                        val url: String? = parser.getAttributeValue(null, "url")
                        val type: String = parser.getAttributeValue(null, "type").orEmpty()
                        if (current.imageUrl == null && url != null && (type.isEmpty() || type.startsWith("image"))) {
                            current.imageUrl = url
                        }
                    }
                }
            } else if (event == XmlPullParser.END_TAG && name == "item" && current != null) {
                toArticle(current, source)?.let { articles.add(it) }
                draft = null
            }
            event = parser.next()
        }
    } catch (e: XmlPullParserException) {
        // Items before a syntax error are still good; with none, the feed is unreadable.
        if (articles.isEmpty()) throw IOException("$source did not return a readable feed: ${e.message}", e)
    }
    if (articles.isEmpty()) throw IOException("$source returned no articles")
    return articles
}

/** Reads the text of the current element, including CDATA and nested markup. */
private fun readText(parser: XmlPullParser): String {
    val text = StringBuilder()
    var depth = 1
    while (depth > 0) {
        when (parser.next()) {
            XmlPullParser.START_TAG -> depth++
            XmlPullParser.END_TAG -> depth--
            XmlPullParser.TEXT -> text.append(parser.text)
            XmlPullParser.END_DOCUMENT -> return text.toString().trim()
        }
    }
    return text.toString().trim()
}

private fun toArticle(draft: ItemDraft, source: String): NewsArticle? {
    if (draft.title.isBlank() || !draft.link.startsWith("http")) return null
    return NewsArticle(
        title = plainText(draft.title),
        link = draft.link,
        source = source,
        publishedAt = parseRssDate(draft.pubDate),
        summary = plainText(draft.description).take(MAX_SUMMARY_LENGTH),
        imageUrl = draft.imageUrl?.takeIf { it.startsWith("https") }
    )
}

private fun plainText(html: String): String =
    Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
        .toString()
        .replace('\uFFFC', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()

/** Returns null for a date the app can't read; the article is still shown, without an age. */
private fun parseRssDate(value: String): Instant? {
    val formats: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH)
    )
    return formats.firstNotNullOfOrNull { format ->
        try {
            ZonedDateTime.parse(value, format).toInstant()
        } catch (e: DateTimeParseException) {
            null
        }
    }
}
