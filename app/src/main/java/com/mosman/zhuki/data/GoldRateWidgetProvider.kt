package com.mosman.zhuki.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mosman.zhuki.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

class GoldRateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val koin = GlobalContext.get()
        val repo = koin.get<GoldRateRepository>()
        val service = koin.get<CbrService>()

        CoroutineScope(Dispatchers.IO).launch {
            repo.refresh(service)
            render(context, appWidgetManager, appWidgetIds, repo)
        }
    }

    private fun render(
        context: Context,
        mgr: AppWidgetManager,
        ids: IntArray,
        repo: GoldRateRepository
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_gold_rate).apply {
            setTextViewText(R.id.widgetRate, String.format("%.0f", repo.currentRate()))
            setOnClickPendingIntent(
                R.id.widgetRoot,
                PendingIntent.getBroadcast(
                    context, 0,
                    Intent(context, GoldRateWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        ids.forEach { mgr.updateAppWidget(it, views) }
    }
}