package com.currencyx.app.domain.repository

import com.currencyx.app.domain.model.ConversionResult
import java.math.BigDecimal

interface CurrencyRepository {
    suspend fun convert(amount: BigDecimal, from: String, to: String): Result<ConversionResult>
}
