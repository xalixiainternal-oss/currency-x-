package com.currencyx.app.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

/** https://frankfurter.app - free, no API key. Change BASE_URL here if the host ever moves. */
interface FrankfurterApi {
    @GET("latest")
    suspend fun latest(@Query("from") from: String, @Query("to") to: String): FrankfurterResponse

    companion object {
        const val BASE_URL = "https://api.frankfurter.app/"
    }
}

data class FrankfurterResponse(
    val amount: Double,
    val base: String,
    val date: String,
    val rates: Map<String, Double>
)
