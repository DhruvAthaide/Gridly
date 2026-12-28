package com.dhruvathaide.gridly.ui.news

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.theme.DarkAsphalt
import com.dhruvathaide.gridly.ui.theme.TextPrimary

private const val TAG = "Article"
private val APP_LINK_SCHEMES: Set<String> = setOf("mailto", "tel", "market")

/** A story inside the app, with a way out to the browser. */
@Composable
fun NewsDetailScreen(url: String, online: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var progress: Int by remember(url) { mutableIntStateOf(0) }
    var failure: String? by remember(url) { mutableStateOf(null) }
    var page: WebView? by remember(url) { mutableStateOf(null) }
    var canGoBack: Boolean by remember(url) { mutableStateOf(false) }
    // Bumped to build a fresh WebView: retrying, or after the old one's renderer died.
    var attempt: Int by remember(url) { mutableIntStateOf(0) }

    BackHandler(enabled = canGoBack && failure == null) { page?.goBack() }

    fun retry() {
        failure = null
        progress = 0
        attempt++
    }

    // A page that failed for lack of a connection loads by itself once there is one again.
    LaunchedEffect(online) {
        if (online && failure != null) retry()
    }

    Column(Modifier.fillMaxSize().background(DarkAsphalt)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text(
                text = Uri.parse(url).host.orEmpty().removePrefix("www."),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { openOutside(context, Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
                Text("BROWSER")
            }
            IconButton(onClick = { openOutside(context, shareIntent(url)) }) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = TextPrimary)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress < 100 && failure == null) {
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxSize())
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val message: String? = failure
            if (message != null) {
                ErrorPanel(message, ::retry, Modifier.fillMaxWidth().padding(16.dp))
            } else {
                key(attempt) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            createWebView(
                                viewContext,
                                onProgress = { progress = it },
                                onFailure = { failure = it },
                                onHistory = { canGoBack = it }
                            ).also {
                                page = it
                                it.loadUrl(url)
                            }
                        },
                        onRelease = { view ->
                            view.stopLoading()
                            view.destroy()
                            if (page === view) page = null
                        }
                    )
                }
            }
        }
    }
}

// News sites render their stories with scripts. No app objects are exposed to them.
@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(
    context: Context,
    onProgress: (Int) -> Unit,
    onFailure: (String) -> Unit,
    onHistory: (Boolean) -> Unit
): WebView = WebView(context).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    setBackgroundColor(DarkAsphalt.toArgb())
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.loadWithOverviewMode = true
    settings.useWideViewPort = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            onProgress(newProgress)
        }
    }
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme: String? = request.url.scheme
            if (scheme == "https" || scheme == "http") return false
            // Only known kinds of link reach other apps, and only after a tap.
            if (scheme in APP_LINK_SCHEMES && request.hasGesture()) {
                openOutside(view.context, Intent(Intent.ACTION_VIEW, request.url))
            }
            return true
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) {
                Log.w(TAG, "page_failed code=${error.errorCode} url=${request.url}")
                onFailure("The page didn't load. Check your connection and try again.")
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            onHistory(view.canGoBack())
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // Handled here, or the system would take the whole app down with the page.
            Log.w(TAG, "page_renderer_gone crashed=${detail.didCrash()}")
            onFailure("The page stopped responding.")
            return true
        }
    }
}

private fun shareIntent(url: String): Intent = Intent.createChooser(
    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
    null
)

private fun openOutside(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "no_app_for_link data=${intent.data}", e)
    }
}
