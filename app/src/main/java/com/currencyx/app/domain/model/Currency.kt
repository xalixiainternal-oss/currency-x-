package com.currencyx.app.domain.model

import java.math.BigDecimal

/** Currencies offered by the converter. Add a line here to support another ECB currency. */
enum class Currency(val code: String) {
    USD("USD"), IDR("IDR"), EUR("EUR"), JPY("JPY"), GBP("GBP"), SGD("SGD"), MYR("MYR");

    companion object {
        val codes: Array<String> = values().map { it.code }.toTypedArray()
    }
}

data class ConversionResult(
    val amount: BigDecimal,
    val from: String,
    val to: String,
    val rate: BigDecimal,
    val converted: BigDecimal,
    val date: String
)
