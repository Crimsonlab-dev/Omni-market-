package com.example.omnimarket.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Clean, native Material Symbols/Icons system for OmniMarket.
 * Uses Rounded variants when active/selected and Outlined variants when unselected
 * for crisp 24dp rendering and authentic Android polish.
 */
object OmniIcons {

    fun home(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Home else Icons.Outlined.Home

    fun markets(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.CandlestickChart else Icons.Outlined.CandlestickChart

    fun watchlist(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder

    fun discover(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore

    fun news(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Newspaper else Icons.Outlined.Newspaper

    fun omniAi(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome

    fun currencyConverter(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.CurrencyExchange else Icons.Outlined.CurrencyExchange

    fun settings(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings

    fun search(): ImageVector = Icons.Rounded.Search

    fun refresh(): ImageVector = Icons.Rounded.Refresh

    fun stocks(selected: Boolean = false): ImageVector =
        if (selected) Icons.AutoMirrored.Rounded.ShowChart else Icons.AutoMirrored.Outlined.ShowChart

    fun forex(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Language else Icons.Outlined.Language

    fun crypto(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.CurrencyBitcoin else Icons.Outlined.CurrencyBitcoin

    fun gold(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.WorkspacePremium else Icons.Outlined.WorkspacePremium

    fun silver(selected: Boolean = false): ImageVector =
        if (selected) Icons.Rounded.Diamond else Icons.Outlined.Diamond
}
