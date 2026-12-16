package com.example.omnimarket.domain.repository

import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.PaperExecutionResult
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperOrderRequest
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.PaperTradingDashboardState
import kotlinx.coroutines.flow.Flow

interface PaperTradingRepository {
    val dashboardState: Flow<PaperTradingDashboardState>

    suspend fun ensureInitialized()
    suspend fun placeDemoOrder(request: PaperOrderRequest): PaperExecutionResult
    suspend fun cancelPendingOrder(orderId: String): Boolean
    suspend fun evaluatePendingOrdersAgainstLiveMarket()
    suspend fun resetVirtualAccount(startingCashInr: Double = DEFAULT_VIRTUAL_CASH_INR)
    suspend fun updateSimulationConfig(feePercent: Double, spreadBps: Double, slippageBps: Double)
    suspend fun setLearningLanguage(language: PaperLanguage)
    suspend fun markLessonCompleted(lessonId: String)
    suspend fun markPracticeTaskCompleted(taskId: PaperPracticeTaskId)
}
