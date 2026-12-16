package com.example.omnimarket.data.repository

import com.example.omnimarket.data.local.PaperAccountEntity
import com.example.omnimarket.data.local.PaperLessonProgressEntity
import com.example.omnimarket.data.local.PaperOrderEntity
import com.example.omnimarket.data.local.PaperPositionEntity
import com.example.omnimarket.data.local.PaperPracticeProgressEntity
import com.example.omnimarket.data.local.PaperTradeEntity
import com.example.omnimarket.data.local.PaperTradingDao
import com.example.omnimarket.domain.model.DEFAULT_PAPER_FEE_PERCENT
import com.example.omnimarket.domain.model.DEFAULT_PAPER_SLIPPAGE_BPS
import com.example.omnimarket.domain.model.DEFAULT_PAPER_SPREAD_BPS
import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.PaperAccount
import com.example.omnimarket.domain.model.PaperExecutionResult
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperOrder
import com.example.omnimarket.domain.model.PaperOrderRequest
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderStatus
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPosition
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.PaperTradeRecord
import com.example.omnimarket.domain.model.PaperTradingDashboardState
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.PaperTradingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PaperTradingRepositoryImpl(
    private val dao: PaperTradingDao,
    private val marketRepository: MarketDataRepository
) : PaperTradingRepository {

    private val mutex = Mutex()

    private val accountAndPortfolioFlow = combine(
        dao.observeAccount(),
        dao.observePositions(),
        dao.observeOrders(),
        dao.observeTrades()
    ) { acct, pos, ord, trd ->
        Tuple4(acct, pos, ord, trd)
    }

    private val learningProgressFlow = combine(
        dao.observeCompletedLessons(),
        dao.observeCompletedPractice()
    ) { lessons, practice ->
        lessons.map { it.lessonId }.toSet() to practice.associate { it.taskId to it.completedAtEpochMs }
    }

    override val dashboardState: Flow<PaperTradingDashboardState> = combine(
        accountAndPortfolioFlow,
        learningProgressFlow,
        marketRepository.marketSnapshot
    ) { portfolioTuple, learningTuple, snapshot ->
        val (accountEntity, positionEntities, orderEntities, tradeEntities) = portfolioTuple
        val (completedLessonIds, completedPracticeMap) = learningTuple
        val account = accountEntity?.toDomain() ?: PaperAccount()
        val positions = positionEntities.map { it.toDomain() }
        val orders = orderEntities.map { it.toDomain() }
        val trades = tradeEntities.map { it.toDomain() }
        val assetsById = snapshot.assets.associateBy { it.id }

        PaperTradingEngine.buildDashboardState(
            account = account,
            positions = positions,
            orders = orders,
            trades = trades,
            completedLessonIds = completedLessonIds,
            completedPracticeMap = completedPracticeMap,
            assetsById = assetsById,
            fxRatesFromUsd = snapshot.fxRatesFromUsd
        )
    }

    override suspend fun ensureInitialized() {
        mutex.withLock {
            if (dao.getAccountOnce() == null) {
                dao.upsertAccount(PaperAccount().toEntity())
            }
        }
    }

    override suspend fun placeDemoOrder(request: PaperOrderRequest): PaperExecutionResult = mutex.withLock {
        val accountEntity = dao.getAccountOnce() ?: PaperAccount().toEntity().also { dao.upsertAccount(it) }
        val account = accountEntity.toDomain()
        val positions = dao.getPositionsOnce().associate { it.assetId to it.toDomain() }
        val snapshot = marketRepository.marketSnapshot.first()
        val asset = snapshot.assets.firstOrNull { it.id == request.assetId }
            ?: marketRepository.getAssetById(request.assetId)

        val transition = PaperTradingEngine.placeOrder(
            request = request,
            asset = asset,
            account = account,
            positions = positions,
            fxRatesFromUsd = snapshot.fxRatesFromUsd
        )
        applyTransition(transition)
        transition.result
    }

    override suspend fun cancelPendingOrder(orderId: String): Boolean = mutex.withLock {
        val existing = dao.getOrderById(orderId) ?: return false
        if (existing.statusName != PaperOrderStatus.PENDING.name) return false
        val now = System.currentTimeMillis()
        dao.upsertOrders(
            listOf(
                existing.copy(
                    statusName = PaperOrderStatus.CANCELLED.name,
                    note = "Cancelled in DEMO mode.",
                    updatedAtEpochMs = now
                )
            )
        )
        true
    }

    override suspend fun evaluatePendingOrdersAgainstLiveMarket() {
        mutex.withLock {
            val pending = dao.getPendingOrdersOnce().map { it.toDomain() }
            if (pending.isEmpty()) return
            val account = (dao.getAccountOnce() ?: return).toDomain()
            val positions = dao.getPositionsOnce().associate { it.assetId to it.toDomain() }
            val snapshot = marketRepository.marketSnapshot.first()
            val assetsById = snapshot.assets.associateBy { it.id }

            val transitions = PaperTradingEngine.evaluatePendingOrders(
                pendingOrders = pending,
                assetsById = assetsById,
                account = account,
                positions = positions,
                fxRatesFromUsd = snapshot.fxRatesFromUsd
            )
            transitions.forEach { applyTransition(it) }
        }
    }

    override suspend fun resetVirtualAccount(startingCashInr: Double) {
        mutex.withLock {
            val cleanCash = startingCashInr.takeIf { it.isFinite() && it >= 1_000.0 } ?: DEFAULT_VIRTUAL_CASH_INR
            val current = dao.getAccountOnce()?.toDomain() ?: PaperAccount()
            val now = System.currentTimeMillis()
            dao.clearPositions()
            dao.clearOrders()
            dao.clearTrades()
            dao.upsertAccount(
                current.copy(
                    virtualCashInr = cleanCash,
                    initialCashInr = cleanCash,
                    realizedPnlInr = 0.0,
                    resetCount = current.resetCount + 1,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    override suspend fun updateSimulationConfig(feePercent: Double, spreadBps: Double, slippageBps: Double) {
        mutex.withLock {
            val current = (dao.getAccountOnce() ?: PaperAccount().toEntity()).toDomain()
            val updated = current.copy(
                feePercent = feePercent.coerceIn(0.0, 5.0),
                spreadBps = spreadBps.coerceIn(0.0, 200.0),
                slippageBps = slippageBps.coerceIn(0.0, 200.0),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.upsertAccount(updated.toEntity())
        }
    }

    override suspend fun setLearningLanguage(language: PaperLanguage) {
        mutex.withLock {
            val current = (dao.getAccountOnce() ?: PaperAccount().toEntity()).toDomain()
            dao.upsertAccount(
                current.copy(
                    preferredLanguage = language,
                    updatedAtEpochMs = System.currentTimeMillis()
                ).toEntity()
            )
        }
    }

    override suspend fun markLessonCompleted(lessonId: String) {
        if (lessonId.isBlank()) return
        dao.markLessonCompleted(
            PaperLessonProgressEntity(
                lessonId = lessonId,
                completedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun markPracticeTaskCompleted(taskId: PaperPracticeTaskId) {
        dao.markPracticeCompleted(
            PaperPracticeProgressEntity(
                taskId = taskId.name,
                completedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun applyTransition(transition: PaperTradingEngine.EngineTransition) {
        transition.updatedAccount?.let { dao.upsertAccount(it.toEntity()) }
        transition.removedPositionAssetId?.let { dao.deletePosition(it) }
        transition.upsertedPositions.forEach { dao.upsertPosition(it.toEntity()) }
        if (transition.createdOrders.isNotEmpty()) {
            dao.upsertOrders(transition.createdOrders.map { it.toEntity() })
        }
        if (transition.createdTrades.isNotEmpty()) {
            dao.insertTrades(transition.createdTrades.map { it.toEntity() })
        }
        val now = System.currentTimeMillis()
        transition.unlockedPracticeTasks.forEach { taskId ->
            dao.markPracticeCompleted(PaperPracticeProgressEntity(taskId.name, now))
        }
    }

    private fun PaperAccountEntity.toDomain(): PaperAccount = PaperAccount(
        virtualCashInr = virtualCashInr,
        initialCashInr = initialCashInr,
        realizedPnlInr = realizedPnlInr,
        feePercent = feePercent.takeIf { it.isFinite() } ?: DEFAULT_PAPER_FEE_PERCENT,
        spreadBps = spreadBps.takeIf { it.isFinite() } ?: DEFAULT_PAPER_SPREAD_BPS,
        slippageBps = slippageBps.takeIf { it.isFinite() } ?: DEFAULT_PAPER_SLIPPAGE_BPS,
        preferredLanguage = runCatching { PaperLanguage.valueOf(preferredLanguageName) }.getOrDefault(PaperLanguage.ENGLISH),
        resetCount = resetCount,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperAccount.toEntity(): PaperAccountEntity = PaperAccountEntity(
        id = 1,
        virtualCashInr = virtualCashInr,
        initialCashInr = initialCashInr,
        realizedPnlInr = realizedPnlInr,
        feePercent = feePercent,
        spreadBps = spreadBps,
        slippageBps = slippageBps,
        preferredLanguageName = preferredLanguage.name,
        resetCount = resetCount,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperPositionEntity.toDomain(): PaperPosition = PaperPosition(
        assetId = assetId,
        symbol = symbol,
        name = name,
        category = runCatching { MarketCategory.valueOf(categoryName) }.getOrDefault(MarketCategory.STOCKS),
        currencyCode = currencyCode,
        quantity = quantity,
        avgEntryNative = avgEntryNative,
        avgEntryInr = avgEntryInr,
        stopLossNative = stopLossNative,
        takeProfitNative = takeProfitNative,
        currentPriceNative = avgEntryNative,
        currentPriceInr = avgEntryInr,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperPosition.toEntity(): PaperPositionEntity = PaperPositionEntity(
        assetId = assetId,
        symbol = symbol,
        name = name,
        categoryName = category.name,
        currencyCode = currencyCode,
        quantity = quantity,
        avgEntryNative = avgEntryNative,
        avgEntryInr = avgEntryInr,
        stopLossNative = stopLossNative,
        takeProfitNative = takeProfitNative,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperOrderEntity.toDomain(): PaperOrder = PaperOrder(
        id = id,
        assetId = assetId,
        symbol = symbol,
        name = name,
        currencyCode = currencyCode,
        side = runCatching { PaperOrderSide.valueOf(sideName) }.getOrDefault(PaperOrderSide.BUY),
        orderType = runCatching { PaperOrderType.valueOf(orderTypeName) }.getOrDefault(PaperOrderType.MARKET),
        status = runCatching { PaperOrderStatus.valueOf(statusName) }.getOrDefault(PaperOrderStatus.PENDING),
        quantity = quantity,
        limitOrStopPriceNative = limitOrStopPriceNative,
        stopLossNative = stopLossNative,
        takeProfitNative = takeProfitNative,
        executedPriceNative = executedPriceNative,
        executedPriceInr = executedPriceInr,
        feeInr = feeInr,
        totalInr = totalInr,
        note = note,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperOrder.toEntity(): PaperOrderEntity = PaperOrderEntity(
        id = id,
        assetId = assetId,
        symbol = symbol,
        name = name,
        currencyCode = currencyCode,
        sideName = side.name,
        orderTypeName = orderType.name,
        statusName = status.name,
        quantity = quantity,
        limitOrStopPriceNative = limitOrStopPriceNative,
        stopLossNative = stopLossNative,
        takeProfitNative = takeProfitNative,
        executedPriceNative = executedPriceNative,
        executedPriceInr = executedPriceInr,
        feeInr = feeInr,
        totalInr = totalInr,
        note = note,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PaperTradeEntity.toDomain(): PaperTradeRecord = PaperTradeRecord(
        id = id,
        orderId = orderId,
        assetId = assetId,
        symbol = symbol,
        name = name,
        currencyCode = currencyCode,
        side = runCatching { PaperOrderSide.valueOf(sideName) }.getOrDefault(PaperOrderSide.BUY),
        orderType = runCatching { PaperOrderType.valueOf(orderTypeName) }.getOrDefault(PaperOrderType.MARKET),
        quantity = quantity,
        executionPriceNative = executionPriceNative,
        executionPriceInr = executionPriceInr,
        fxToInr = fxToInr,
        feeInr = feeInr,
        grossInr = grossInr,
        netInr = netInr,
        realizedPnlInr = realizedPnlInr,
        isLosingTrade = isLosingTrade,
        executedAtEpochMs = executedAtEpochMs
    )

    private fun PaperTradeRecord.toEntity(): PaperTradeEntity = PaperTradeEntity(
        id = id,
        orderId = orderId,
        assetId = assetId,
        symbol = symbol,
        name = name,
        currencyCode = currencyCode,
        sideName = side.name,
        orderTypeName = orderType.name,
        quantity = quantity,
        executionPriceNative = executionPriceNative,
        executionPriceInr = executionPriceInr,
        fxToInr = fxToInr,
        feeInr = feeInr,
        grossInr = grossInr,
        netInr = netInr,
        realizedPnlInr = realizedPnlInr,
        isLosingTrade = isLosingTrade,
        executedAtEpochMs = executedAtEpochMs
    )

    private data class Tuple4<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
