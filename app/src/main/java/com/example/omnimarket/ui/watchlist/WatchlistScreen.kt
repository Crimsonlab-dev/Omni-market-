package com.example.omnimarket.ui.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.omnimarket.ui.components.CircularGlassIconButton
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.WatchlistItem
import com.example.ui.theme.LocalOmniMarketPalette

@Composable
fun WatchlistScreen(
    uiState: WatchlistUiState,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onRemove: (String) -> Unit,
    onOpenAsset: (String) -> Unit,
    onBrowseMarkets: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("watchlist_screen")
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Watchlist",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.primaryText
                )
                Text(
                    text = "${uiState.items.size} pinned instruments (stored locally)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularGlassIconButton(
                    icon = Icons.Filled.Add,
                    contentDescription = "Browse assets to add",
                    tint = palette.primaryAccent,
                    onClick = onBrowseMarkets,
                    modifier = Modifier.testTag("watchlist_add_button")
                )
                if (uiState.isRefreshing) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.glassSurface)
                            .border(0.9.dp, palette.subtleBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.primaryAccent
                        )
                    }
                } else {
                    CircularGlassIconButton(
                        icon = OmniIcons.refresh(),
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = palette.primaryText,
                        onClick = onRefresh
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.items.isEmpty()) {
                item(key = "watchlist_empty", contentType = "empty") {
                    EmptyState(
                        icon = OmniIcons.watchlist(false),
                        title = "Your Watchlist is Empty",
                        subtitle = "Add stocks, forex pairs, cryptocurrencies, gold, or silver to track and reorder them here.",
                        actionLabel = "Explore Assets",
                        onAction = onBrowseMarkets
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.items,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "watchlist_item" }
                ) { index, asset ->
                    WatchlistItem(
                        asset = asset,
                        preferredCurrency = uiState.preferredCurrency,
                        fxRatesFromUsd = uiState.fxRatesFromUsd,
                        convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                        canMoveUp = index > 0,
                        canMoveDown = index < uiState.items.lastIndex,
                        onMoveUp = { onMoveUp(asset.id) },
                        onMoveDown = { onMoveDown(asset.id) },
                        onRemove = { onRemove(asset.id) },
                        onClick = { onOpenAsset(asset.id) }
                    )
                }
            }
        }
    }
}
