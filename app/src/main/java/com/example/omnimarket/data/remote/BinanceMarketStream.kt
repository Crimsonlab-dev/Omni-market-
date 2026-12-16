package com.example.omnimarket.data.remote

import com.example.omnimarket.core.network.HttpClientFactory
import com.example.omnimarket.data.model.BinanceTicker24hrDto
import com.example.omnimarket.data.model.BinanceWsMiniTickerDto
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.OhlcCandle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale

interface BinancePublicApiService {
    @GET("api/v3/klines")
    suspend fun getKlines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String = "1d",
        @Query("limit") limit: Int = 90
    ): JsonArray

    @GET("api/v3/ticker/24hr")
    suspend fun getTicker24hr(
        @Query("symbol") symbol: String
    ): BinanceTicker24hrDto
}

data class CryptoLiveTick(
    val pairSymbol: String,
    val lastPrice: Double,
    val openPrice: Double?,
    val high24h: Double?,
    val low24h: Double?,
    val volume: Double?,
    val changePercent: Double?,
    val eventTimeMs: Long
)

object BinanceKlinesParser {

    fun binanceSymbolFor(assetSymbol: String): String? {
        val clean = assetSymbol.trim().uppercase(Locale.US)
        if (clean.isBlank() || clean == "USDT" || clean == "USDC" || clean == "DAI") return null
        return "${clean}USDT"
    }

    fun toBinanceInterval(timeframe: ChartTimeframe): Pair<String, Int>? = when (timeframe) {
        ChartTimeframe.MIN1 -> "1m" to 90
        ChartTimeframe.MIN5 -> "5m" to 90
        ChartTimeframe.MIN15 -> "15m" to 90
        ChartTimeframe.MIN30 -> "30m" to 90
        ChartTimeframe.H1 -> "1h" to 90
        ChartTimeframe.H4 -> "4h" to 90
        ChartTimeframe.D1 -> "1d" to 90
        ChartTimeframe.W1 -> "1w" to 80
        ChartTimeframe.M1 -> "1M" to 60
        ChartTimeframe.Y1, ChartTimeframe.ALL -> null
    }

    fun parseKlines(array: JsonArray): List<OhlcCandle> {
        return array.mapNotNull { row ->
            val cols = runCatching { row.jsonArray }.getOrNull() ?: return@mapNotNull null
            if (cols.size < 6) return@mapNotNull null
            val ts = cols[0].jsonPrimitive.longOrNull ?: return@mapNotNull null
            val open = cols[1].jsonPrimitive.content.toDoubleOrNull() ?: return@mapNotNull null
            val high = cols[2].jsonPrimitive.content.toDoubleOrNull() ?: return@mapNotNull null
            val low = cols[3].jsonPrimitive.content.toDoubleOrNull() ?: return@mapNotNull null
            val close = cols[4].jsonPrimitive.content.toDoubleOrNull() ?: return@mapNotNull null
            val volume = cols[5].jsonPrimitive.content.toDoubleOrNull() ?: 0.0
            if (!open.isFinite() || !high.isFinite() || !low.isFinite() || !close.isFinite()) {
                return@mapNotNull null
            }
            OhlcCandle(
                timestampEpochMs = ts,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = volume
            )
        }
    }
}

class BinanceTickerWebSocketClient(
    private val okHttpClient: OkHttpClient
) {
    fun streamCryptoTicker(assetSymbol: String): Flow<CryptoLiveTick> = callbackFlow {
        val pair = BinanceKlinesParser.binanceSymbolFor(assetSymbol)
        if (pair == null) {
            close()
            return@callbackFlow
        }
        val streamName = "${pair.lowercase(Locale.US)}@ticker"
        val request = Request.Builder()
            .url("wss://stream.binance.com:9443/ws/$streamName")
            .build()

        val ws = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val dto = runCatching {
                        HttpClientFactory.json.decodeFromString<BinanceWsMiniTickerDto>(text)
                    }.getOrNull() ?: return
                    val price = dto.closePrice?.toDoubleOrNull() ?: return
                    if (!price.isFinite() || price <= 0.0) return
                    trySend(
                        CryptoLiveTick(
                            pairSymbol = dto.symbol.ifBlank { pair },
                            lastPrice = price,
                            openPrice = dto.openPrice?.toDoubleOrNull(),
                            high24h = dto.highPrice?.toDoubleOrNull(),
                            low24h = dto.lowPrice?.toDoubleOrNull(),
                            volume = dto.volume?.toDoubleOrNull(),
                            changePercent = dto.priceChangePercent?.toDoubleOrNull(),
                            eventTimeMs = dto.eventTimeMs ?: System.currentTimeMillis()
                        )
                    )
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    // Gracefully end WebSocket stream so UI continues with polling/cached telemetry
                    close()
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    close()
                }
            }
        )

        awaitClose {
            runCatching { ws.close(1000, "screen closed") }
        }
    }
}
