package com.mosman.zhuki.di

import com.mosman.zhuki.GameViewModel
import com.mosman.zhuki.data.CbrService
import com.mosman.zhuki.data.GoldRateRepository
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit

val appModule = module {
    single {
        Retrofit.Builder()
            .baseUrl("https://www.cbr.ru/scripts/")
            .build()
            .create(CbrService::class.java)
    }
    single { GoldRateRepository(androidContext()) }
    viewModel { GameViewModel(get()) }
}