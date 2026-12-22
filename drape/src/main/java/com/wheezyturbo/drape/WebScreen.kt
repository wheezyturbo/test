package com.wheezyturbo.drape

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette

private class Source(val label: String, private val prefix: String) {
    fun url(words: String) = prefix + Uri.encode(words)
}

private val Sources = listOf(
    Source("Shopping", "https://www.google.com/search?udm=28&q="),
    Source("Pictures", "https://www.google.com/search?udm=2&q="),
    Source("Pinterest", "https://www.pinterest.com/search/pins/?q="),
    Source("Secondhand", "https://www.ebay.com/sch/i.html?_nkw="),
)

/** Live results from the site the person picks, inside the app. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(words: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var source by rememberSaveable { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    val web = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                // Pages may only move to other web pages, never into other apps.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                    request.url.scheme != "https" && request.url.scheme != "http"

                override fun onPageStarted(view: WebView, url: String?, icon: Bitmap?) {
                    loading = true
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    loading = false
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                    canGoBack = view.canGoBack()
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }
            }
        }
    }
    LaunchedEffect(source, words) {
        failed = false
        web.loadUrl(Sources[source].url(words))
    }
    DisposableEffect(Unit) { onDispose { web.destroy() } }
    BackHandler(canGoBack) { web.goBack() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to looks", onClick = onBack)
            T(words.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), weight = 700, maxLines = 2)
            RoundIcon(Icons.AutoMirrored.Rounded.OpenInNew, "Open in browser") {
                context.open(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: Sources[source].url(words))))
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { Sources.forEachIndexed { i, s -> Choice(s.label, i == source) { source = i } } }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(palette.surface)) {
            AndroidView({ web }, Modifier.fillMaxSize())
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent, trackColor = palette.raised)
            if (failed) {
                Box(Modifier.fillMaxSize().background(palette.surface), contentAlignment = Alignment.Center) {
                    Empty(Icons.Rounded.WifiOff, "Couldn't load the page", "Check your connection, or try another site above.") {
                        Pill("Try again") { failed = false; web.loadUrl(Sources[source].url(words)) }
                    }
                }
            }
        }
    }
}
