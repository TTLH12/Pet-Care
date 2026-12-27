package com.catpet.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Widget man hinh chinh hien thi tam trang, chi so cham soc va mo nhanh Pets-Care.
 */
class CatMoodWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            CatPrefs.decayStatsIfNeeded(context)
            val hunger = CatPrefs.getHunger(context)
            val happy = CatPrefs.getHappiness(context)
            val days = CatPrefs.getCareDays(context)
            val mood = when {
                hunger < 30 -> "Đói bụng rồi..."
                happy > 80 -> "Rất vui vẻ!"
                happy > 50 -> "Đang thư giãn"
                else -> "Muốn được vuốt ve"
            }
            val views = RemoteViews(context.packageName, R.layout.widget_cat_mood)
            views.setTextViewText(R.id.tvWidgetTitle, "Pets-Care • Ngày $days")
            views.setTextViewText(R.id.tvWidgetMood, mood)
            views.setTextViewText(R.id.tvWidgetStats, "No: $hunger%  •  Vui: $happy%")

            val openIntent = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val cn = android.content.ComponentName(context, CatMoodWidget::class.java)
            val ids = mgr.getAppWidgetIds(cn)
            for (id in ids) updateWidget(context, mgr, id)
        }
    }
}
