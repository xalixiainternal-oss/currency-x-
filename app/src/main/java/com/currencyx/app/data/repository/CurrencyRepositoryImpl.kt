package com.currencyx.app.data.repository

import com.currencyx.app.data.remote.FrankfurterApi
import com.currencyx.app.domain.model.ConversionResult
import com.currencyx.app.domain.repository.CurrencyRepository
import kotlinx.coroutines.CancellationException
import java.math.BigDecimal
import javax.inject.Inject

class CurrencyRepositoryImpl @Inject constructor(private val api: FrankfurterApi) : CurrencyRepository {

    override suspend fun convert(amount: BigDecimal, from: String, to: String): Result<ConversionResult> =
        try {
            // Fetch the unit rate once, multiply locally with BigDecimal (no float drift).
            val response = api.latest(from, to)
            val rate = BigDecimal.valueOf(response.rates[to] ?: error("Rate unavailable"))
            Result.success(ConversionResult(amount, from, to, rate, amount.multiply(rate), response.date))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
}
