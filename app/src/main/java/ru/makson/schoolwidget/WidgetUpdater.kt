package ru.makson.schoolwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import kotlin.math.max

object WidgetUpdater {
    const val ACTION_REFRESH = "ru.makson.schoolwidget.REFRESH"
    private const val REQUEST_CODE = 42

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, SchoolWidgetProvider::class.java))
        update(context, manager, ids)
    }

    fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val state = ScheduleCalculator.compute(ScheduleStore.load(context))

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setTextViewText(R.id.widget_day, state.dayLabel)
            views.setTextViewText(R.id.widget_title, state.title)
            views.setTextViewText(R.id.widget_status, state.status)

            if (state.countdownLabel != null && state.countdownMillis > 0) {
                views.setViewVisibility(R.id.widget_timer, View.VISIBLE)
                // Chronometer.setCountDown is a @RemotableViewMethod (API 24+), so it
                // can be invoked from RemoteViews. System ticks it every second.
                views.setBoolean(R.id.widget_timer, "setCountDown", true)
                views.setChronometer(
                    R.id.widget_timer,
                    SystemClock.elapsedRealtime() + state.countdownMillis,
                    "${state.countdownLabel} %s",
                    true
                )
            } else {
                views.setViewVisibility(R.id.widget_timer, View.GONE)
            }

            if (state.next.isBlank()) {
                views.setViewVisibility(R.id.widget_next, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_next, View.VISIBLE)
                views.setTextViewText(R.id.widget_next, state.next)
            }

            val openApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openApp)
            manager.updateAppWidget(id, views)
        }

        scheduleNext(context, state.nextBoundary)
    }

    private fun scheduleNext(context: Context, boundaryMs: Long?) {
        if (boundaryMs == null) return
        val triggerAt = maxOf(boundaryMs + 1_000L, System.currentTimeMillis() + 1_000L)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, WidgetRefreshReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 60_000L, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 60_000L, pendingIntent)
        }
    }
}
