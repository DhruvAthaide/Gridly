package com.dhruvathaide.gridly.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dhruvathaide.gridly.data.news.NEWS_SOURCES
import com.dhruvathaide.gridly.data.news.NewsArticle
import com.dhruvathaide.gridly.data.news.NewsDigest
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ageLabel
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.FreshnessNotice
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.time.Instant

fun LazyListScope.newsItems(
    news: LoadState<NewsDigest>,
    mutedFeeds: Set<String>,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit
) {
    when (news) {
        LoadState.Loading -> items(3, key = { "news-loading-$it" }) { Skeleton(96.dp, Modifier.fillMaxWidth()) }
        is LoadState.Failed -> item(key = "news-failed") { ErrorPanel(news.message, onRetry, Modifier.fillMaxWidth()) }
        is LoadState.Ready -> {
            // Only when there is something to say: an empty item would still take a gap.
            if (news.isRefreshing || news.refreshError != null) {
                item(key = "news-status") { FreshnessNotice(news.asOf, news.isRefreshing, news.refreshError, onRetry) }
            }
            if (news.data.articles.isEmpty()) {
                item(key = "news-empty") {
                    val message: String =
                        if (NEWS_SOURCES.all { it.name in mutedFeeds }) "Every source is switched off. Use the filter to turn one on."
                        else "The feeds returned no stories."
                    EmptyPanel("No headlines", message, Modifier.fillMaxWidth())
                }
            }
            // Titles are unique in a digest. Links aren't guaranteed to be.
            items(news.data.articles, key = { it.title }) { article -> NewsRow(article, onOpen) }
        }
    }
}

@Composable
private fun NewsRow(article: NewsArticle, onOpen: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().cardSurface().clickable(role = Role.Button) { onOpen(article.link) }.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (article.imageUrl != null) {
            AsyncImage(
                model = article.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 92.dp, height = 72.dp).clip(CardShape)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(article.source, article.publishedAt?.let { ageLabel(it, Instant.now()) })
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsSourcesSheet(mutedFeeds: Set<String>, onChange: (String, Boolean) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.statusBarsPadding(), containerColor = CarbonFiber) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text("NEWS SOURCES", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text("Switched-off sources are hidden from Home.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            NEWS_SOURCES.forEach { source ->
                val shown: Boolean = source.name !in mutedFeeds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = shown, role = Role.Switch) { onChange(source.name, !it) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(source.name, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = shown, onCheckedChange = null)
                }
            }
        }
    }
}
