package com.example.omnimarket.domain.paper

import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.EducationalMutualFund
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.PaperAccount
import com.example.omnimarket.domain.model.PaperEquityPoint
import com.example.omnimarket.domain.model.PaperExecutionResult
import com.example.omnimarket.domain.model.PaperLearningCatalog
import com.example.omnimarket.domain.model.PaperOrder
import com.example.omnimarket.domain.model.PaperOrderRequest
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderStatus
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPosition
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.PaperTradeRecord
import com.example.omnimarket.domain.model.PaperTradingDashboardState
import com.example.omnimarket.domain.model.SipSimulationResult
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow

object PaperTradingEngine {

    /**
     * Converts 1 unit of [currencyCode] into Indian Rupees (INR) using live USD-base rates.
     */
    fun fxToInr(currencyCode: String, fxRatesFromUsd: Map<String, Double>): Double {
        val trimmed = currencyCode.trim()
        if (trimmed.equals("INR", ignoreCase = true)) return 1.0
        val usdToInr = fxRatesFromUsd["INR"]?.takeIf { it.isFinite() && it > 0.0 } ?: 86.5
        if (trimmed.equals("USD", ignoreCase = true)) return usdToInr
        // UK pence (GBp / GBX) represents 1/100th of GBP
        if (trimmed == "GBp" || trimmed.equals("GBX", ignoreCase = true)) {
            val gbpPerUsd = fxRatesFromUsd["GBP"]?.takeIf { it.isFinite() && it > 0.0 } ?: 0.79
            return (usdToInr / gbpPerUsd) / 100.0
        }
        val upper = trimmed.uppercase(Locale.US)
        val perUsd = fxRatesFromUsd[upper]?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        return usdToInr / perUsd
    }

    fun computeExecutionPriceNative(
        quotedPriceNative: Double,
        side: PaperOrderSide,
        spreadBps: Double,
        slippageBps: Double
    ): Double {
        val safeSpread = spreadBps.coerceIn(0.0, 200.0)
        val safeSlip = slippageBps.coerceIn(0.0, 200.0)
        val factor = ((safeSpread * 0.5) + safeSlip) / 10_000.0
        return when (side) {
            PaperOrderSide.BUY -> quotedPriceNative * (1.0 + factor)
            PaperOrderSide.SELL -> (quotedPriceNative * (1.0 - factor)).coerceAtLeast(quotedPriceNative * 0.001)
        }
    }

    data class EngineTransition(
        val result: PaperExecutionResult,
        val updatedAccount: PaperAccount? = null,
        val upsertedPositions: List<PaperPosition> = emptyList(),
        val removedPositionAssetId: String? = null,
        val createdOrders: List<PaperOrder> = emptyList(),
        val createdTrades: List<PaperTradeRecord> = emptyList(),
        val unlockedPracticeTasks: Set<PaperPracticeTaskId> = emptySet()
    )

    fun placeOrder(
        request: PaperOrderRequest,
        asset: MarketAsset?,
        account: PaperAccount,
        positions: Map<String, PaperPosition>,
        fxRatesFromUsd: Map<String, Double>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): EngineTransition {
        if (asset == null) {
            return EngineTransition(
                result = PaperExecutionResult(false, "Select a valid market instrument first.")
            )
        }
        if (asset.dataStatus == MarketDataStatus.UNAVAILABLE || !asset.currentPrice.isFinite() || asset.currentPrice <= 0.0) {
            return EngineTransition(
                result = PaperExecutionResult(
                    accepted = false,
                    message = "Live/cached quote is currently unavailable for ${asset.symbol}. Refresh data before placing a demo order."
                )
            )
        }
        if (!request.quantity.isFinite() || request.quantity <= 0.0) {
            return EngineTransition(
                result = PaperExecutionResult(false, "Quantity must be greater than zero.")
            )
        }

        val fx = fxToInr(asset.currencyCode, fxRatesFromUsd)
        if (!fx.isFinite() || fx <= 0.0) {
            return EngineTransition(
                result = PaperExecutionResult(false, "Currency rate unavailable for ${asset.currencyCode}.")
            )
        }

        val existingPos = positions[asset.id]
        val targetPrice = request.targetPriceNative
        if (request.orderType != PaperOrderType.MARKET) {
            if (targetPrice == null || !targetPrice.isFinite() || targetPrice <= 0.0) {
                return EngineTransition(
                    result = PaperExecutionResult(false, "Enter a valid ${request.orderType.label} price above zero.")
                )
            }
        }

        val sl = request.stopLossNative?.takeIf { it.isFinite() && it > 0.0 }
        val tp = request.takeProfitNative?.takeIf { it.isFinite() && it > 0.0 }
        if (request.stopLossNative != null && sl == null) {
            return EngineTransition(
                result = PaperExecutionResult(false, "Stop-Loss price must be greater than zero.")
            )
        }
        if (request.takeProfitNative != null && tp == null) {
            return EngineTransition(
                result = PaperExecutionResult(false, "Take-Profit price must be greater than zero.")
            )
        }

        val referencePrice = targetPrice ?: asset.currentPrice
        if (request.side == PaperOrderSide.BUY) {
            if (sl != null && sl >= referencePrice) {
                return EngineTransition(
                    result = PaperExecutionResult(false, "For a Buy order, Stop-Loss must be below the entry price.")
                )
            }
            if (tp != null && tp <= referencePrice) {
                return EngineTransition(
                    result = PaperExecutionResult(false, "For a Buy order, Take-Profit must be above the entry price.")
                )
            }
        } else {
            if (existingPos == null || existingPos.quantity + 1e-6 < request.quantity) {
                val heldQty = existingPos?.quantity ?: 0.0
                return EngineTransition(
                    result = PaperExecutionResult(
                        accepted = false,
                        message = "Insufficient demo shares/units of ${asset.symbol}. Held: ${formatQty(heldQty)}."
                    )
                )
            }
        }

        val shouldFillImmediately = when (request.orderType) {
            PaperOrderType.MARKET -> true
            PaperOrderType.LIMIT -> {
                val lim = targetPrice!!
                if (request.side == PaperOrderSide.BUY) asset.currentPrice <= lim else asset.currentPrice >= lim
            }
            PaperOrderType.STOP_LOSS -> {
                val stop = targetPrice!!
                if (request.side == PaperOrderSide.SELL) asset.currentPrice <= stop else asset.currentPrice >= stop
            }
            PaperOrderType.TAKE_PROFIT -> {
                val tpTarget = targetPrice!!
                if (request.side == PaperOrderSide.SELL) asset.currentPrice >= tpTarget else asset.currentPrice <= tpTarget
            }
        }

        if (!shouldFillImmediately) {
            val estimatedInr = request.quantity * (targetPrice ?: asset.currentPrice) * fx
            val estimatedFee = estimatedInr * (account.feePercent.coerceAtLeast(0.0) / 100.0)
            if (request.side == PaperOrderSide.BUY && estimatedInr + estimatedFee > account.virtualCashInr + 1e-6) {
                return EngineTransition(
                    result = PaperExecutionResult(
                        accepted = false,
                        message = "Insufficient virtual cash for pending Buy order (needed ₹${String.format(Locale.US, "%,.2f", estimatedInr + estimatedFee)})."
                    )
                )
            }
            val pendingId = "ord_${UUID.randomUUID().toString().take(12)}"
            val pendingOrder = PaperOrder(
                id = pendingId,
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                currencyCode = asset.currencyCode,
                side = request.side,
                orderType = request.orderType,
                status = PaperOrderStatus.PENDING,
                quantity = request.quantity,
                limitOrStopPriceNative = targetPrice,
                stopLossNative = sl,
                takeProfitNative = tp,
                feeInr = estimatedFee,
                totalInr = estimatedInr + estimatedFee,
                note = "DEMO pending ${request.orderType.label} order waiting for ${asset.symbol} quote trigger.",
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            val unlocked = mutableSetOf<PaperPracticeTaskId>()
            if (request.orderType == PaperOrderType.STOP_LOSS || sl != null) {
                unlocked += PaperPracticeTaskId.SET_STOP_LOSS
            }
            val updatedPosition = if (existingPos != null && (sl != null || tp != null)) {
                existingPos.copy(
                    stopLossNative = sl ?: existingPos.stopLossNative,
                    takeProfitNative = tp ?: existingPos.takeProfitNative,
                    updatedAtEpochMs = nowEpochMs
                )
            } else {
                null
            }
            return EngineTransition(
                result = PaperExecutionResult(
                    accepted = true,
                    message = "DEMO ${request.orderType.label} ${request.side.label} order placed for ${asset.symbol} (Pending).",
                    order = pendingOrder
                ),
                upsertedPositions = listOfNotNull(updatedPosition),
                createdOrders = listOf(pendingOrder),
                unlockedPracticeTasks = unlocked
            )
        }

        // Immediate execution path
        return executeFill(
            orderId = "ord_${UUID.randomUUID().toString().take(12)}",
            side = request.side,
            orderType = request.orderType,
            quantity = request.quantity,
            limitOrStopPriceNative = targetPrice,
            stopLossNative = sl,
            takeProfitNative = tp,
            asset = asset,
            account = account,
            existingPos = existingPos,
            allPositions = positions,
            fx = fx,
            nowEpochMs = nowEpochMs
        )
    }

    fun evaluatePendingOrders(
        pendingOrders: List<PaperOrder>,
        assetsById: Map<String, MarketAsset>,
        account: PaperAccount,
        positions: Map<String, PaperPosition>,
        fxRatesFromUsd: Map<String, Double>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<EngineTransition> {
        if (pendingOrders.isEmpty()) return emptyList()
        val transitions = mutableListOf<EngineTransition>()
        var runningAccount = account
        val runningPositions = positions.toMutableMap()

        for (order in pendingOrders) {
            if (order.status != PaperOrderStatus.PENDING) continue
            val asset = assetsById[order.assetId] ?: continue
            if (asset.dataStatus == MarketDataStatus.UNAVAILABLE || !asset.currentPrice.isFinite() || asset.currentPrice <= 0.0) {
                continue
            }
            val target = order.limitOrStopPriceNative ?: continue
            val triggered = when (order.orderType) {
                PaperOrderType.LIMIT -> {
                    if (order.side == PaperOrderSide.BUY) asset.currentPrice <= target else asset.currentPrice >= target
                }
                PaperOrderType.STOP_LOSS -> {
                    if (order.side == PaperOrderSide.SELL) asset.currentPrice <= target else asset.currentPrice >= target
                }
                PaperOrderType.TAKE_PROFIT -> {
                    if (order.side == PaperOrderSide.SELL) asset.currentPrice >= target else asset.currentPrice <= target
                }
                PaperOrderType.MARKET -> true
            }
            if (!triggered) continue

            val fx = fxToInr(asset.currencyCode, fxRatesFromUsd)
            val fillTransition = executeFill(
                orderId = order.id,
                side = order.side,
                orderType = order.orderType,
                quantity = order.quantity,
                limitOrStopPriceNative = order.limitOrStopPriceNative,
                stopLossNative = order.stopLossNative,
                takeProfitNative = order.takeProfitNative,
                asset = asset,
                account = runningAccount,
                existingPos = runningPositions[asset.id],
                allPositions = runningPositions,
                fx = fx,
                nowEpochMs = nowEpochMs,
                createdAtOverrideMs = order.createdAtEpochMs
            )
            if (fillTransition.result.accepted) {
                fillTransition.updatedAccount?.let { runningAccount = it }
                fillTransition.removedPositionAssetId?.let { runningPositions.remove(it) }
                fillTransition.upsertedPositions.forEach { runningPositions[it.assetId] = it }
                transitions += fillTransition
            } else {
                val rejectedOrder = order.copy(
                    status = PaperOrderStatus.REJECTED,
                    note = fillTransition.result.message,
                    updatedAtEpochMs = nowEpochMs
                )
                transitions += EngineTransition(
                    result = PaperExecutionResult(false, fillTransition.result.message, order = rejectedOrder),
                    createdOrders = listOf(rejectedOrder)
                )
            }
        }
        return transitions
    }

    private fun executeFill(
        orderId: String,
        side: PaperOrderSide,
        orderType: PaperOrderType,
        quantity: Double,
        limitOrStopPriceNative: Double?,
        stopLossNative: Double?,
        takeProfitNative: Double?,
        asset: MarketAsset,
        account: PaperAccount,
        existingPos: PaperPosition?,
        allPositions: Map<String, PaperPosition>,
        fx: Double,
        nowEpochMs: Long,
        createdAtOverrideMs: Long = nowEpochMs
    ): EngineTransition {
        val execNative = computeExecutionPriceNative(
            quotedPriceNative = asset.currentPrice,
            side = side,
            spreadBps = account.spreadBps,
            slippageBps = account.slippageBps
        )
        val execInr = execNative * fx
        val grossInr = execInr * quantity
        val feeInr = grossInr * (account.feePercent.coerceAtLeast(0.0) / 100.0)

        return if (side == PaperOrderSide.BUY) {
            val totalCostInr = grossInr + feeInr
            if (totalCostInr > account.virtualCashInr + 1e-6) {
                return EngineTransition(
                    result = PaperExecutionResult(
                        accepted = false,
                        message = "Insufficient virtual cash. Needed ₹${String.format(Locale.US, "%,.2f", totalCostInr)}, available ₹${String.format(Locale.US, "%,.2f", account.virtualCashInr)}."
                    )
                )
            }

            val newQty = (existingPos?.quantity ?: 0.0) + quantity
            val prevCostInr = (existingPos?.avgEntryInr ?: 0.0) * (existingPos?.quantity ?: 0.0)
            val prevCostNative = (existingPos?.avgEntryNative ?: 0.0) * (existingPos?.quantity ?: 0.0)
            val avgInr = (prevCostInr + grossInr) / newQty
            val avgNative = (prevCostNative + execNative * quantity) / newQty
            val finalSl = stopLossNative ?: existingPos?.stopLossNative
            val finalTp = takeProfitNative ?: existingPos?.takeProfitNative

            val updatedPos = PaperPosition(
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                category = asset.category,
                currencyCode = asset.currencyCode,
                quantity = newQty,
                avgEntryNative = avgNative,
                avgEntryInr = avgInr,
                stopLossNative = finalSl,
                takeProfitNative = finalTp,
                currentPriceNative = asset.currentPrice,
                currentPriceInr = asset.currentPrice * fx,
                marketValueInr = asset.currentPrice * fx * newQty,
                unrealizedPnlInr = (asset.currentPrice * fx - avgInr) * newQty,
                unrealizedPnlPercent = if (avgInr > 0.0) ((asset.currentPrice * fx - avgInr) / avgInr) * 100.0 else 0.0,
                updatedAtEpochMs = nowEpochMs
            )

            val newCash = (account.virtualCashInr - totalCostInr).coerceAtLeast(0.0)
            val updatedAccount = account.copy(
                virtualCashInr = newCash,
                updatedAtEpochMs = nowEpochMs
            )
            val filledOrder = PaperOrder(
                id = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                currencyCode = asset.currencyCode,
                side = side,
                orderType = orderType,
                status = PaperOrderStatus.FILLED,
                quantity = quantity,
                limitOrStopPriceNative = limitOrStopPriceNative,
                stopLossNative = stopLossNative,
                takeProfitNative = takeProfitNative,
                executedPriceNative = execNative,
                executedPriceInr = execInr,
                feeInr = feeInr,
                totalInr = totalCostInr,
                note = "DEMO filled via simulated ${orderType.label} order.",
                createdAtEpochMs = createdAtOverrideMs,
                updatedAtEpochMs = nowEpochMs
            )
            val trade = PaperTradeRecord(
                id = "trd_${UUID.randomUUID().toString().take(12)}",
                orderId = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                currencyCode = asset.currencyCode,
                side = side,
                orderType = orderType,
                quantity = quantity,
                executionPriceNative = execNative,
                executionPriceInr = execInr,
                fxToInr = fx,
                feeInr = feeInr,
                grossInr = grossInr,
                netInr = totalCostInr,
                realizedPnlInr = null,
                isLosingTrade = false,
                executedAtEpochMs = nowEpochMs
            )

            val extraOrders = mutableListOf<PaperOrder>()
            if (stopLossNative != null) {
                extraOrders += PaperOrder(
                    id = "ord_${UUID.randomUUID().toString().take(12)}",
                    assetId = asset.id,
                    symbol = asset.symbol,
                    name = asset.name,
                    currencyCode = asset.currencyCode,
                    side = PaperOrderSide.SELL,
                    orderType = PaperOrderType.STOP_LOSS,
                    status = PaperOrderStatus.PENDING,
                    quantity = quantity,
                    limitOrStopPriceNative = stopLossNative,
                    note = "Auto-attached DEMO Stop-Loss protection.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                )
            }
            if (takeProfitNative != null) {
                extraOrders += PaperOrder(
                    id = "ord_${UUID.randomUUID().toString().take(12)}",
                    assetId = asset.id,
                    symbol = asset.symbol,
                    name = asset.name,
                    currencyCode = asset.currencyCode,
                    side = PaperOrderSide.SELL,
                    orderType = PaperOrderType.TAKE_PROFIT,
                    status = PaperOrderStatus.PENDING,
                    quantity = quantity,
                    limitOrStopPriceNative = takeProfitNative,
                    note = "Auto-attached DEMO Take-Profit target.",
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                )
            }

            val unlocked = mutableSetOf(
                PaperPracticeTaskId.FIRST_BUY,
                PaperPracticeTaskId.UNDERSTAND_FEES
            )
            if (finalSl != null) unlocked += PaperPracticeTaskId.SET_STOP_LOSS
            val totalHoldingsInr = allPositions.values
                .filter { it.assetId != asset.id }
                .sumOf { it.marketValueInr } + updatedPos.marketValueInr
            val totalEq = newCash + totalHoldingsInr
            if ((finalSl != null || finalTp != null) && totalEq > 0.0 && (newCash / totalEq) >= 0.30) {
                unlocked += PaperPracticeTaskId.MANAGE_RISK
            }

            EngineTransition(
                result = PaperExecutionResult(
                    accepted = true,
                    message = "DEMO Buy filled: ${formatQty(quantity)} ${asset.symbol} (Virtual Money Only).",
                    order = filledOrder,
                    trade = trade
                ),
                updatedAccount = updatedAccount,
                upsertedPositions = listOf(updatedPos),
                createdOrders = listOf(filledOrder) + extraOrders,
                createdTrades = listOf(trade),
                unlockedPracticeTasks = unlocked
            )
        } else {
            if (existingPos == null || existingPos.quantity + 1e-6 < quantity) {
                return EngineTransition(
                    result = PaperExecutionResult(
                        accepted = false,
                        message = "Insufficient position quantity to sell ${asset.symbol}."
                    )
                )
            }
            val sellQty = minOf(quantity, existingPos.quantity)
            val sellGrossInr = execInr * sellQty
            val sellFeeInr = sellGrossInr * (account.feePercent.coerceAtLeast(0.0) / 100.0)
            val netProceedsInr = (sellGrossInr - sellFeeInr).coerceAtLeast(0.0)
            val realizedPnl = (execInr - existingPos.avgEntryInr) * sellQty - sellFeeInr
            val remainingQty = existingPos.quantity - sellQty

            val updatedAccount = account.copy(
                virtualCashInr = account.virtualCashInr + netProceedsInr,
                realizedPnlInr = account.realizedPnlInr + realizedPnl,
                updatedAtEpochMs = nowEpochMs
            )

            val remainingPos = if (remainingQty > 1e-5) {
                existingPos.copy(
                    quantity = remainingQty,
                    marketValueInr = asset.currentPrice * fx * remainingQty,
                    unrealizedPnlInr = (asset.currentPrice * fx - existingPos.avgEntryInr) * remainingQty,
                    updatedAtEpochMs = nowEpochMs
                )
            } else {
                null
            }

            val filledOrder = PaperOrder(
                id = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                currencyCode = asset.currencyCode,
                side = side,
                orderType = orderType,
                status = PaperOrderStatus.FILLED,
                quantity = sellQty,
                limitOrStopPriceNative = limitOrStopPriceNative,
                executedPriceNative = execNative,
                executedPriceInr = execInr,
                feeInr = sellFeeInr,
                totalInr = netProceedsInr,
                note = "DEMO Sell filled (${if (realizedPnl >= 0) "+" else ""}₹${String.format(Locale.US, "%,.2f", realizedPnl)} realized).",
                createdAtEpochMs = createdAtOverrideMs,
                updatedAtEpochMs = nowEpochMs
            )
            val isLoss = realizedPnl < -0.01
            val trade = PaperTradeRecord(
                id = "trd_${UUID.randomUUID().toString().take(12)}",
                orderId = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                currencyCode = asset.currencyCode,
                side = side,
                orderType = orderType,
                quantity = sellQty,
                executionPriceNative = execNative,
                executionPriceInr = execInr,
                fxToInr = fx,
                feeInr = sellFeeInr,
                grossInr = sellGrossInr,
                netInr = netProceedsInr,
                realizedPnlInr = realizedPnl,
                isLosingTrade = isLoss,
                executedAtEpochMs = nowEpochMs
            )

            val unlocked = mutableSetOf(
                PaperPracticeTaskId.FIRST_SELL,
                PaperPracticeTaskId.UNDERSTAND_FEES
            )
            if (orderType == PaperOrderType.STOP_LOSS) unlocked += PaperPracticeTaskId.SET_STOP_LOSS
            if (isLoss) unlocked += PaperPracticeTaskId.REVIEW_LOSS

            EngineTransition(
                result = PaperExecutionResult(
                    accepted = true,
                    message = "DEMO Sell filled: ${formatQty(sellQty)} ${asset.symbol} (Virtual Money Only).",
                    order = filledOrder,
                    trade = trade
                ),
                updatedAccount = updatedAccount,
                upsertedPositions = listOfNotNull(remainingPos),
                removedPositionAssetId = if (remainingPos == null) asset.id else null,
                createdOrders = listOf(filledOrder),
                createdTrades = listOf(trade),
                unlockedPracticeTasks = unlocked
            )
        }
    }

    fun buildDashboardState(
        account: PaperAccount,
        positions: List<PaperPosition>,
        orders: List<PaperOrder>,
        trades: List<PaperTradeRecord>,
        completedLessonIds: Set<String>,
        completedPracticeMap: Map<String, Long>,
        assetsById: Map<String, MarketAsset>,
        fxRatesFromUsd: Map<String, Double>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): PaperTradingDashboardState {
        val enrichedPositions = positions.map { pos ->
            val liveAsset = assetsById[pos.assetId]
            val priceNative = liveAsset?.currentPrice?.takeIf { it.isFinite() && it > 0.0 } ?: pos.currentPriceNative
            val fx = fxToInr(pos.currencyCode, fxRatesFromUsd)
            val priceInr = priceNative * fx
            val valueInr = priceInr * pos.quantity
            val costBasisInr = pos.avgEntryInr * pos.quantity
            val unrealInr = valueInr - costBasisInr
            val unrealPct = if (costBasisInr > 0.0) (unrealInr / costBasisInr) * 100.0 else 0.0
            val prevCloseNative = liveAsset?.previousClose?.takeIf { it.isFinite() && it > 0.0 }
            val posTodayPnlInr = if (prevCloseNative != null) {
                (priceNative - prevCloseNative) * fx * pos.quantity
            } else {
                0.0
            }
            pos.copy(
                currentPriceNative = priceNative,
                currentPriceInr = priceInr,
                marketValueInr = valueInr,
                unrealizedPnlInr = unrealInr,
                unrealizedPnlPercent = unrealPct,
                todayPnlInr = posTodayPnlInr
            )
        }
        val marketValue = enrichedPositions.sumOf { it.marketValueInr }
        val unrealized = enrichedPositions.sumOf { it.unrealizedPnlInr }
        val totalEquity = account.virtualCashInr + marketValue
        val totalPnl = totalEquity - account.initialCashInr
        val totalPnlPct = if (account.initialCashInr > 0.0) (totalPnl / account.initialCashInr) * 100.0 else 0.0

        val dayStartEpochMs = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayRealizedPnl = trades
            .filter { it.executedAtEpochMs >= dayStartEpochMs }
            .sumOf { it.realizedPnlInr ?: 0.0 }
        val openPositionsTodayPnl = enrichedPositions.sumOf { it.todayPnlInr }
        val todayPnl = openPositionsTodayPnl + todayRealizedPnl
        val yesterdayEquityBase = (totalEquity - todayPnl).takeIf { it > 0.0 } ?: account.initialCashInr
        val todayPnlPct = if (yesterdayEquityBase > 0.0) (todayPnl / yesterdayEquityBase) * 100.0 else 0.0

        val curve = buildEquityCurve(
            account = account,
            trades = trades,
            currentEquityInr = totalEquity,
            nowEpochMs = nowEpochMs
        )

        return PaperTradingDashboardState(
            account = account,
            positions = enrichedPositions,
            orders = orders.sortedByDescending { it.createdAtEpochMs },
            trades = trades.sortedByDescending { it.executedAtEpochMs },
            equityCurve = curve,
            lessons = PaperLearningCatalog.lessons(completedLessonIds),
            practiceTasks = PaperLearningCatalog.practiceTasks(completedPracticeMap),
            portfolioMarketValueInr = marketValue,
            totalEquityInr = totalEquity,
            unrealizedPnlInr = unrealized,
            totalPnlInr = totalPnl,
            totalPnlPercent = totalPnlPct,
            todayPnlInr = todayPnl,
            todayPnlPercent = todayPnlPct
        )
    }

    private fun buildEquityCurve(
        account: PaperAccount,
        trades: List<PaperTradeRecord>,
        currentEquityInr: Double,
        nowEpochMs: Long
    ): List<PaperEquityPoint> {
        val sortedTrades = trades.sortedBy { it.executedAtEpochMs }
        val startTime = sortedTrades.firstOrNull()?.executedAtEpochMs?.minus(60_000L)
            ?: (nowEpochMs - 3_600_000L)
        val pts = mutableListOf(
            PaperEquityPoint(
                timestampEpochMs = startTime,
                equityInr = account.initialCashInr,
                cashInr = account.initialCashInr,
                label = "Start"
            )
        )
        var runningCash = account.initialCashInr
        var runningRealizedEq = account.initialCashInr
        sortedTrades.forEachIndexed { idx, trade ->
            if (trade.side == PaperOrderSide.BUY) {
                runningCash -= trade.netInr
                runningRealizedEq -= trade.feeInr
            } else {
                runningCash += trade.netInr
                runningRealizedEq += (trade.realizedPnlInr ?: 0.0)
            }
            pts += PaperEquityPoint(
                timestampEpochMs = trade.executedAtEpochMs,
                equityInr = runningRealizedEq.coerceAtLeast(0.0),
                cashInr = runningCash.coerceAtLeast(0.0),
                label = "#${idx + 1} ${trade.symbol}"
            )
        }
        pts += PaperEquityPoint(
            timestampEpochMs = nowEpochMs,
            equityInr = currentEquityInr.coerceAtLeast(0.0),
            cashInr = account.virtualCashInr,
            label = "Now"
        )
        return pts
    }

    val educationalMutualFundsCatalog: List<EducationalMutualFund> = listOf(
        EducationalMutualFund(
            id = "mf_demo_nifty50",
            nameEn = "Nifty 50 Index Demo Fund",
            nameHi = "निफ्टी 50 इंडेक्स डेमो फंड",
            categoryEn = "Index Fund (Large Cap)",
            categoryHi = "इंडेक्स फंड (लार्ज कैप)",
            riskEn = "Moderate-High",
            riskHi = "मध्यम-उच्च जोखिम",
            navInr = 184.50,
            illustrativeAnnualReturnPct = 11.5,
            summaryEn = "Illustrative broad-market index fund mirroring India's top 50 companies.",
            summaryHi = "भारत की शीर्ष 50 कंपनियों के इंडेक्स की नकल करने वाला शैक्षिक डेमो फंड।"
        ),
        EducationalMutualFund(
            id = "mf_demo_flexicap",
            nameEn = "Global Flexi-Cap Equity Demo",
            nameHi = "ग्लोबल फ्लेक्सी-कैप इक्विटी डेमो",
            categoryEn = "Equity Diversified",
            categoryHi = "डाइवर्सिफाइड इक्विटी",
            riskEn = "High",
            riskHi = "उच्च जोखिम",
            navInr = 96.20,
            illustrativeAnnualReturnPct = 13.0,
            summaryEn = "Educational growth basket spanning large, mid, and global tech leaders.",
            summaryHi = "लार्ज और मिड-कैप कंपनियों के साथ दीर्घकालिक विकास का उदाहरण।"
        ),
        EducationalMutualFund(
            id = "mf_demo_debt",
            nameEn = "Short-Term Debt Safety Demo",
            nameHi = "शॉर्ट-टर्म डेट सेफ्टी डेमो",
            categoryEn = "Debt / Liquid",
            categoryHi = "डेट / लिक्विड फंड",
            riskEn = "Low-Moderate",
            riskHi = "कम-मध्यम जोखिम",
            navInr = 42.85,
            illustrativeAnnualReturnPct = 6.8,
            summaryEn = "Illustrative fixed-income bond & treasury simulation for steady stability.",
            summaryHi = "स्थिरता और कम उतार-चढ़ाव के लिए बॉन्ड आधारित शैक्षिक फंड।"
        ),
        EducationalMutualFund(
            id = "mf_demo_hybrid",
            nameEn = "Balanced Hybrid Advantage Demo",
            nameHi = "बैलेंस्ड हाइब्रिड एडवांटेज डेमो",
            categoryEn = "Hybrid (Equity + Debt)",
            categoryHi = "हाइब्रिड (इक्विटी + डेट)",
            riskEn = "Moderate",
            riskHi = "मध्यम जोखिम",
            navInr = 68.40,
            illustrativeAnnualReturnPct = 9.8,
            summaryEn = "Educational 65% equity & 35% bond mix balancing growth with cushion.",
            summaryHi = "65% इक्विटी और 35% बॉन्ड संतुलन वाला डेमो फंड।"
        ),
        EducationalMutualFund(
            id = "mf_demo_elss",
            nameEn = "ELSS Tax-Saver Concept Demo",
            nameHi = "ELSS टैक्स-सेवर कॉन्सेप्ट डेमो",
            categoryEn = "ELSS Equity",
            categoryHi = "ELSS इक्विटी",
            riskEn = "High",
            riskHi = "उच्च जोखिम",
            navInr = 112.10,
            illustrativeAnnualReturnPct = 12.2,
            summaryEn = "Demonstrates 3-year lock-in disciplined long-term equity compounding.",
            summaryHi = "3 साल के लॉक-इन और दीर्घकालिक कंपाउंडिंग को समझने का डेमो फंड।"
        )
    )

    fun simulateSip(
        monthlyInvestmentInr: Double,
        annualReturnPercent: Double,
        years: Int
    ): SipSimulationResult {
        val safeMonthly = monthlyInvestmentInr.coerceIn(100.0, 500_000.0)
        val safeYears = years.coerceIn(1, 40)
        val safeRate = annualReturnPercent.coerceIn(0.0, 35.0)
        val months = safeYears * 12
        val totalInvested = safeMonthly * months
        val monthlyRate = (safeRate / 100.0) / 12.0
        val maturity = if (monthlyRate <= 0.0) {
            totalInvested
        } else {
            safeMonthly * (((1.0 + monthlyRate).pow(months) - 1.0) / monthlyRate) * (1.0 + monthlyRate)
        }
        return SipSimulationResult(
            monthlyInvestmentInr = safeMonthly,
            years = safeYears,
            annualReturnPercent = safeRate,
            totalInvestedInr = totalInvested,
            illustrativeMaturityInr = maturity,
            illustrativeGainInr = (maturity - totalInvested).coerceAtLeast(0.0)
        )
    }

    private fun formatQty(q: Double): String {
        return if (abs(q - q.toLong()) < 1e-4) {
            q.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", q).trimEnd('0').trimEnd('.')
        }
    }
}
