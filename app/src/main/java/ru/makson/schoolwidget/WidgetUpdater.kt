package ru.makson.schoolwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.ViewGroup

object WidgetUpdater {
    private const val REQUEST_OPEN_APP = 100

    fun updateAll(context: Context, reschedule: Boolean = true) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, SchoolWidgetProvider::class.java))
        if (ids.isEmpty()) {
            if (reschedule) AlarmScheduler.cancel(context)
            return
        }
        // Одно состояние на обновление: рендер и будильник не должны расходиться.
        val state = ScheduleCalculator.compute(ScheduleStore.load(context))
        update(context, manager, ids, state)
        if (reschedule) AlarmScheduler.schedule(context, state.nextBoundary)
    }

    fun update(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        state: WidgetState = ScheduleCalculator.compute(ScheduleStore.load(context))
    ) {
        if (ids.isEmpty()) return
        val theme = ThemeStore.load(context)

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            val compact = minHeight < 140
            val wide = minWidth >= 400

            val views = WidgetRenderer.buildViews(context, state, theme, compact, wide)
            val target = if (state.phase == WidgetPhase.EMPTY) {
                ScheduleEditorActivity::class.java
            } else {
                MainActivity::class.java
            }
            val openApp = PendingIntent.getActivity(
                context,
                REQUEST_OPEN_APP,
                Intent(context, target),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openApp)
            manager.updateAppWidget(id, views)
        }
    }

    /** Живой предпросмотр: тот же RemoteViews, что уходит на главный экран. */
    fun renderPreview(context: Context, container: ViewGroup) {
        val state = ScheduleCalculator.compute(ScheduleStore.load(context))
        val views = WidgetRenderer.buildViews(
            context,
            state,
            ThemeStore.load(context),
            compact = false,
            wide = false
        )
        container.removeAllViews()
        container.addView(views.apply(context, container))
    }
}
