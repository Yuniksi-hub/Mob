package com.mosman.zhuki.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class GoldRateWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {

    private val repo: GoldRateRepository by inject()
    private val service: CbrService by inject()

    override suspend fun doWork(): Result {
        return try {
            repo.refresh(service)
            val mgr = AppWidgetManager.getInstance(applicationContext)
            val ids = mgr.getAppWidgetIds(
                ComponentName(applicationContext, GoldRateWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                applicationContext.sendBroadcast(
                    Intent(applicationContext, GoldRateWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                )
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}