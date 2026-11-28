package com.currencyx.app.domain.usecase

import com.currencyx.app.domain.model.ConversionResult
import com.currencyx.app.domain.repository.CurrencyRepository
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

class ConvertCurrencyUseCase @Inject constructor(private val repository: CurrencyRepository) {
    suspend operator fun invoke(amount: BigDecimal, from: String, to: String): Result<ConversionResult> {
        // The API rejects from == to, so answer locally.
        if (from == to) {
            return Result.success(ConversionResult(amount, from, to, BigDecimal.ONE, amount, LocalDate.now().toString()))
        }
        return repository.convert(amount, from, to)
    }
}
