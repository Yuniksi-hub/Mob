package com.mosman.zhuki

import android.app.Application
import com.mosman.zhuki.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ZhukiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ZhukiApp)
            modules(appModule)
        }
    }
}