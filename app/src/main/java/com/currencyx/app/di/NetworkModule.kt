package com.currencyx.app.di

import com.currencyx.app.data.remote.FrankfurterApi
import com.currencyx.app.data.repository.CurrencyRepositoryImpl
import com.currencyx.app.domain.repository.CurrencyRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @Provides @Singleton
    fun api(client: OkHttpClient): FrankfurterApi = Retrofit.Builder()
        .baseUrl(FrankfurterApi.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(FrankfurterApi::class.java)

    @Provides @Singleton
    fun currencyRepository(api: FrankfurterApi): CurrencyRepository = CurrencyRepositoryImpl(api)
}
