package com.example.omnimarket.ui.news

import android.annotation.SuppressLint
import android.content.Intent
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.ui.components.CircularGlassIconButton
import com.example.omnimarket.ui.components.ErrorState
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.LoadingState
import com.example.omnimarket.ui.components.SmallMetaPill
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniMarketPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NewsReaderUiState(
    val isLoading: Boolean = true,
    val article: NewsArticle? = null
)

class NewsReaderViewModel(
    private val articleId: String,
    private val repository: MarketDataRepository
) : ViewModel() {

    private val loadedFallback = MutableStateFlow<NewsArticle?>(null)
    private val lookupDone = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            loadedFallback.value = repository.getNewsArticleById(articleId)
            lookupDone.value = true
        }
    }

    val uiState: StateFlow<NewsReaderUiState> = combine(
        repository.newsFeedState,
        loadedFallback,
        lookupDone
    ) { feed, cached, done ->
        val article = feed.articles.firstOrNull { it.id == articleId } ?: cached
        NewsReaderUiState(
            isLoading = !done && article == null,
            article = article
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NewsReaderUiState()
    )

    fun toggleBookmark() {
        val current = uiState.value.article ?: return
        viewModelScope.launch {
            repository.toggleNewsBookmark(current.id)
            loadedFallback.value = current.copy(isBookmarked = !current.isBookmarked)
        }
    }

    class Factory(
        private val articleId: String,
        private val repository: MarketDataRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NewsReaderViewModel(articleId, repository) as T
        }
    }
}

private enum class ReaderTabMode(val label: String) {
    VIDEO("Watch Video"),
    SUMMARY("Reader Summary"),
    LIVE_WEB("Live Web")
}

object YouTubeEmbedHelper {
    const val OMNI_PLAYER_ORIGIN = "https://www.omnimarket.app"

    private val embedPathRegex = Regex("/embed/([A-Za-z0-9_-]{6,20})")
    private val watchParamRegex = Regex("[?&]v=([A-Za-z0-9_-]{6,20})")
    private val shortLinkRegex = Regex("youtu\\.be/([A-Za-z0-9_-]{6,20})")
    private val shortsOrLiveRegex = Regex("/(?:shorts|live)/([A-Za-z0-9_-]{6,20})")
    private val validIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")

    fun extractVideoId(videoEmbedUrl: String?, articleUrl: String?): String? {
        val candidates = listOfNotNull(videoEmbedUrl, articleUrl)
        for (raw in candidates) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val match = embedPathRegex.find(trimmed)
                ?: watchParamRegex.find(trimmed)
                ?: shortLinkRegex.find(trimmed)
                ?: shortsOrLiveRegex.find(trimmed)
            val id = match?.groupValues?.getOrNull(1)
            if (id != null && validIdRegex.matches(id)) {
                return id
            }
        }
        return null
    }

    fun buildThumbnailUrl(videoId: String?, fallbackImageUrl: String?): String? {
        val cleanFallback = fallbackImageUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanFallback != null) return cleanFallback
        return videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }

    fun buildIFrameHtml(videoId: String, originUrl: String = OMNI_PLAYER_ORIGIN): String {
        val safeId = if (validIdRegex.matches(videoId)) videoId else ""
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
                #player { width: 100%; height: 100%; }
              </style>
            </head>
            <body>
              <div id="player"></div>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var ytPlayer = null;
                function onYouTubeIframeAPIReady() {
                  ytPlayer = new YT.Player('player', {
                    width: '100%',
                    height: '100%',
                    videoId: '$safeId',
                    playerVars: {
                      playsinline: 1,
                      rel: 0,
                      modestbranding: 1,
                      fs: 1,
                      enablejsapi: 1,
                      origin: '$originUrl'
                    },
                    events: {
                      onReady: function() {
                        if (window.OmniYtBridge && window.OmniYtBridge.onPlayerReady) {
                          window.OmniYtBridge.onPlayerReady();
                        }
                      },
                      onError: function(event) {
                        var code = (event && typeof event.data === 'number') ? event.data : 153;
                        if (window.OmniYtBridge && window.OmniYtBridge.onPlayerError) {
                          window.OmniYtBridge.onPlayerError(code);
                        }
                      }
                    }
                  });
                }
                window.onerror = function() {
                  if (window.OmniYtBridge && window.OmniYtBridge.onPlayerError) {
                    window.OmniYtBridge.onPlayerError(153);
                  }
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun playerErrorDescription(errorCode: Int?): String = when (errorCode) {
        153 -> "YouTube Error 153: The embedded player request or channel embed policy restricted playback inside the app."
        101, 150 -> "The channel owner disabled embedded playback outside YouTube."
        100 -> "This video is private or no longer available."
        2, 5 -> "The HTML5 video player could not initialize on this connection."
        else -> "In-app playback is unavailable for this briefing."
    }
}

private fun isSafeVideoEmbedUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return url.startsWith("https://www.youtube-nocookie.com/embed/", ignoreCase = true) ||
        url.startsWith("https://www.youtube.com/embed/", ignoreCase = true) ||
        url.contains("youtube.com/watch", ignoreCase = true) ||
        url.contains("youtu.be/", ignoreCase = true)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NewsReaderScreen(
    uiState: NewsReaderUiState,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val article = uiState.article
    val resolvedVideoId = remember(article?.videoEmbedUrl, article?.articleUrl) {
        YouTubeEmbedHelper.extractVideoId(article?.videoEmbedUrl, article?.articleUrl)
    }
    val hasValidVideo = article?.isVideo == true &&
        (resolvedVideoId != null || isSafeVideoEmbedUrl(article.videoEmbedUrl))
    var tabMode by remember(article?.id, hasValidVideo) {
        mutableStateOf(if (hasValidVideo) ReaderTabMode.VIDEO else ReaderTabMode.SUMMARY)
    }
    var webProgress by remember(article?.id) { mutableIntStateOf(0) }
    var webLoadFailed by remember(article?.id) { mutableStateOf(false) }
    var videoPlayerErrorCode by remember(article?.id) { mutableStateOf<Int?>(null) }
    var playerRetryNonce by remember(article?.id) { mutableIntStateOf(0) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    BackHandler(onBack = onBack)

    fun openExternal(url: String) {
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            runCatching { uriHandler.openUri(url) }
        }
    }

    fun shareArticle(item: NewsArticle) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, "${item.title}\n\n${item.articleUrl}")
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Article"))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("news_reader_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.primaryText,
                onClick = onBack,
                modifier = Modifier.testTag("news_reader_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article?.sourceName ?: "News Reader",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (article != null) {
                    Text(
                        text = "${article.category.label} • ${MarketFormatters.formatRelativeTime(article.publishedAtEpochMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText,
                        maxLines = 1
                    )
                }
            }
            if (article != null) {
                CircularGlassIconButton(
                    icon = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (article.isBookmarked) "Remove saved article" else "Save article",
                    tint = if (article.isBookmarked) AccentGold else palette.secondaryText,
                    highlighted = article.isBookmarked,
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("news_reader_bookmark_button")
                )
                CircularGlassIconButton(
                    icon = Icons.Filled.Share,
                    contentDescription = "Share article",
                    tint = palette.primaryText,
                    onClick = { shareArticle(article) },
                    modifier = Modifier.testTag("news_reader_share_button")
                )
                CircularGlassIconButton(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_article),
                    tint = palette.primaryAccent,
                    onClick = { openExternal(article.articleUrl) },
                    modifier = Modifier.testTag("news_reader_browser_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            uiState.isLoading -> {
                LoadingState("Loading article...")
            }
            article == null -> {
                ErrorState(
                    message = "Article could not be loaded from cache.",
                    onRetry = onBack
                )
            }
            else -> {
                val availableTabs = if (hasValidVideo) {
                    listOf(ReaderTabMode.VIDEO, ReaderTabMode.SUMMARY, ReaderTabMode.LIVE_WEB)
                } else {
                    listOf(ReaderTabMode.SUMMARY, ReaderTabMode.LIVE_WEB)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableTabs.forEach { mode ->
                        val selected = tabMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (mode == ReaderTabMode.LIVE_WEB || mode == ReaderTabMode.VIDEO) {
                                        webLoadFailed = false
                                    }
                                    tabMode = mode
                                }
                                .testTag("reader_mode_${mode.name.lowercase()}"),
                            color = if (selected) palette.primaryAccent.copy(alpha = 0.2f) else palette.glassSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) palette.primaryAccent else palette.subtleBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) palette.primaryText else palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (tabMode == ReaderTabMode.VIDEO && hasValidVideo) {
                    val thumbUrl = remember(resolvedVideoId, article.imageUrl) {
                        YouTubeEmbedHelper.buildThumbnailUrl(resolvedVideoId, article.imageUrl)
                    }
                    val playerBlocked = webLoadFailed || videoPlayerErrorCode != null || resolvedVideoId == null
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (webProgress in 1..99 && !playerBlocked) {
                            LinearProgressIndicator(
                                progress = { webProgress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = palette.primaryAccent
                            )
                        }
                        if (playerBlocked) {
                            GlassCard(
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.testTag("news_reader_video_fallback")
                            ) {
                                if (!thumbUrl.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.glassSurfaceElevated)
                                    ) {
                                        AsyncImage(
                                            model = thumbUrl,
                                            contentDescription = article.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color.Black.copy(alpha = 0.15f),
                                                            Color.Black.copy(alpha = 0.72f)
                                                        )
                                                    )
                                                )
                                        )
                                        SmallMetaPill(
                                            label = article.sourceName,
                                            color = palette.violetAccent
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.PlayCircleOutline,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier
                                                .size(52.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                Text(
                                    text = "Watch Directly on YouTube",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.warning
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = YouTubeEmbedHelper.playerErrorDescription(videoPlayerErrorCode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            webLoadFailed = false
                                            videoPlayerErrorCode = null
                                            webProgress = 0
                                            playerRetryNonce++
                                        },
                                        border = BorderStroke(1.dp, palette.subtleBorder),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = palette.primaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry", color = palette.primaryText)
                                    }
                                    Button(
                                        onClick = { openExternal(article.articleUrl) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.primaryAccent,
                                            contentColor = Color(0xFF080D19)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .testTag("news_reader_watch_youtube_fallback")
                                    ) {
                                        Text("Watch on YouTube", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black)
                                    .testTag("news_reader_video_player")
                            ) {
                                val videoIdNonNull = resolvedVideoId
                                androidx.compose.runtime.key(article.id, playerRetryNonce) {
                                    AndroidView(
                                        factory = { ctx ->
                                            WebView(ctx).apply {
                                                setBackgroundColor(android.graphics.Color.BLACK)
                                                settings.javaScriptEnabled = true
                                                settings.domStorageEnabled = true
                                                settings.mediaPlaybackRequiresUserGesture = false
                                                settings.useWideViewPort = true
                                                settings.loadWithOverviewMode = true
                                                addJavascriptInterface(
                                                    object {
                                                        @JavascriptInterface
                                                        fun onPlayerReady() {
                                                            post { webProgress = 100 }
                                                        }

                                                        @JavascriptInterface
                                                        fun onPlayerError(code: Int) {
                                                            post { videoPlayerErrorCode = code }
                                                        }
                                                    },
                                                    "OmniYtBridge"
                                                )
                                                webChromeClient = object : WebChromeClient() {
                                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                        webProgress = newProgress
                                                    }

                                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                                        if (view == null) {
                                                            callback?.onCustomViewHidden()
                                                            return
                                                        }
                                                        customFullscreenCallback?.onCustomViewHidden()
                                                        customFullscreenView = view
                                                        customFullscreenCallback = callback
                                                    }

                                                    override fun onHideCustomView() {
                                                        customFullscreenCallback?.onCustomViewHidden()
                                                        customFullscreenCallback = null
                                                        customFullscreenView = null
                                                    }
                                                }
                                                webViewClient = object : WebViewClient() {
                                                    override fun shouldOverrideUrlLoading(
                                                        view: WebView?,
                                                        request: WebResourceRequest?
                                                    ): Boolean {
                                                        val url = request?.url?.toString().orEmpty()
                                                        val scheme = request?.url?.scheme?.lowercase()
                                                        if (scheme != "https" && scheme != "http") return true
                                                        if (url.contains("youtube.com/watch", ignoreCase = true) ||
                                                            url.contains("youtu.be/", ignoreCase = true)
                                                        ) {
                                                            openExternal(url)
                                                            return true
                                                        }
                                                        return false
                                                    }

                                                    override fun onReceivedError(
                                                        view: WebView?,
                                                        request: WebResourceRequest?,
                                                        error: WebResourceError?
                                                    ) {
                                                        if (request?.isForMainFrame == true) {
                                                            webLoadFailed = true
                                                        }
                                                    }

                                                    override fun onReceivedSslError(
                                                        view: WebView?,
                                                        handler: SslErrorHandler?,
                                                        error: SslError?
                                                    ) {
                                                        handler?.cancel()
                                                        webLoadFailed = true
                                                    }
                                                }
                                                loadDataWithBaseURL(
                                                    YouTubeEmbedHelper.OMNI_PLAYER_ORIGIN,
                                                    YouTubeEmbedHelper.buildIFrameHtml(videoIdNonNull),
                                                    "text/html",
                                                    "UTF-8",
                                                    null
                                                )
                                            }
                                        },
                                        onRelease = { webView ->
                                            webView.stopLoading()
                                            webView.loadUrl("about:blank")
                                            webView.destroy()
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallMetaPill(label = "VIDEO", color = palette.violetAccent)
                            SmallMetaPill(label = article.category.label, color = palette.primaryAccent)
                            if (!article.relatedTicker.isNullOrBlank()) {
                                SmallMetaPill(label = article.relatedTicker, color = palette.positive)
                            }
                        }

                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.primaryText
                        )

                        Text(
                            text = "${article.sourceName} • Published ${MarketFormatters.formatTimestamp(article.publishedAtEpochMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondaryText
                        )

                        GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = article.summary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.primaryText
                            )
                        }

                        Button(
                            onClick = { openExternal(article.articleUrl) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = Color(0xFF080D19)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("news_reader_open_video_source")
                        ) {
                            Text("Watch on YouTube / Original Source", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                } else if (tabMode == ReaderTabMode.SUMMARY) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (article.isBreaking) {
                                SmallMetaPill(label = "BREAKING", color = palette.negative)
                            }
                            SmallMetaPill(label = article.category.label, color = palette.primaryAccent)
                            if (!article.relatedTicker.isNullOrBlank()) {
                                SmallMetaPill(label = article.relatedTicker, color = palette.positive)
                            }
                        }

                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.primaryText
                        )

                        Text(
                            text = "${article.sourceName} • Published ${MarketFormatters.formatTimestamp(article.publishedAtEpochMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondaryText
                        )

                        if (!article.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = article.imageUrl,
                                contentDescription = article.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.glassSurfaceElevated)
                            )
                        }

                        GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = article.summary.ifBlank { "Full publisher summary is available via Live Web view below." },
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.primaryText
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    webLoadFailed = false
                                    tabMode = ReaderTabMode.LIVE_WEB
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = Color(0xFF080D19)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Open Live Web View", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { openExternal(article.articleUrl) },
                                border = BorderStroke(1.dp, palette.subtleBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("External Browser", color = palette.primaryText)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                } else {
                    val safeUrl = article.articleUrl.takeIf {
                        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                    }

                    if (safeUrl == null || webLoadFailed) {
                        GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "Publisher Page Unavailable Embedded",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.warning
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Some financial publishers restrict embedded mobile webviews or require your external browser session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { tabMode = ReaderTabMode.SUMMARY },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = Color(0xFF080D19)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reader Summary")
                                }
                                if (safeUrl != null) {
                                    OutlinedButton(
                                        onClick = { openExternal(safeUrl) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Open Browser", color = palette.primaryText)
                                    }
                                }
                            }
                        }
                    } else {
                        if (webProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { webProgress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = palette.primaryAccent
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.setSupportZoom(true)
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                webProgress = newProgress
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val scheme = request?.url?.scheme?.lowercase()
                                                return scheme != "https" && scheme != "http"
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?
                                            ) {
                                                if (request?.isForMainFrame == true) {
                                                    webLoadFailed = true
                                                }
                                            }

                                            override fun onReceivedSslError(
                                                view: WebView?,
                                                handler: SslErrorHandler?,
                                                error: SslError?
                                            ) {
                                                handler?.cancel()
                                                webLoadFailed = true
                                            }
                                        }
                                        loadUrl(safeUrl)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    val fsView = customFullscreenView
    if (fsView != null) {
        Dialog(
            onDismissRequest = {
                customFullscreenCallback?.onCustomViewHidden()
                customFullscreenCallback = null
                customFullscreenView = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        fsView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
