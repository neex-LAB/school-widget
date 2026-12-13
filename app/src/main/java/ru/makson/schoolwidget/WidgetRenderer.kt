package ru.makson.schoolwidget

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews

/**
 * Единственный источник правды для внешнего вида виджета. Используется и для
 * реального виджета, и для живого предпросмотра через RemoteViews.apply().
 */
object WidgetRenderer {

    fun buildViews(
        context: Context,
        state: WidgetState,
        theme: WidgetTheme,
        compact: Boolean,
        wide: Boolean
    ): RemoteViews {
        val views = RemoteViews(
            context.packageName,
            if (wide) R.layout.widget_layout_wide else R.layout.widget_layout
        )

        views.setImageViewResource(R.id.widget_bg, theme.backgroundRes)
        val accent = accentFor(state.phase)
        views.setImageViewResource(R.id.widget_accent, accent.bar)
        views.setImageViewResource(R.id.widget_phase_dot, accent.dot)

        views.setTextViewText(R.id.widget_day, state.dayLabel)
        views.setTextViewText(R.id.widget_phase, context.getString(accent.labelRes))
        views.setTextViewText(R.id.widget_title, state.title)
        views.setTextViewText(R.id.widget_status, state.status)
        views.setViewVisibility(
            R.id.widget_status,
            if (compact) android.view.View.GONE else android.view.View.VISIBLE
        )
        val action = if (state.phase == WidgetPhase.EMPTY) {
            "Открыть редактор расписания"
        } else {
            "Открыть расписание"
        }
        views.setContentDescription(
            R.id.widget_root,
            "${state.title}. ${state.status}. ${state.next}. $action"
        )

        if (state.countdownLabel != null && state.countdownMillis > 0) {
            views.setViewVisibility(R.id.widget_timer_box, View.VISIBLE)
            views.setTextViewText(R.id.widget_timer_label, state.countdownLabel!!)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setChronometerCountDown(R.id.widget_timer, true)
            } else {
                views.setBoolean(R.id.widget_timer, "setCountDown", true)
            }
            views.setChronometer(
                R.id.widget_timer,
                SystemClock.elapsedRealtime() + state.countdownMillis,
                "%s",
                true
            )
        } else {
            views.setViewVisibility(R.id.widget_timer_box, View.GONE)
        }

        val showProgress = !compact &&
            (state.phase == WidgetPhase.LESSON || state.phase == WidgetPhase.BREAK)
        if (showProgress) {
            views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
            views.setProgressBar(R.id.widget_progress, 100, state.progress, false)
        } else {
            views.setViewVisibility(R.id.widget_progress, View.GONE)
        }

        if (compact || state.next.isBlank()) {
            views.setViewVisibility(R.id.widget_next_row, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_next_row, View.VISIBLE)
            views.setTextViewText(R.id.widget_next, state.next)
        }

        return views
    }

    private fun accentFor(phase: WidgetPhase): Accent = when (phase) {
        WidgetPhase.LESSON -> Accent(
            R.drawable.accent_lesson,
            R.drawable.dot_lesson,
            R.string.phase_lesson
        )
        WidgetPhase.BREAK -> Accent(
            R.drawable.accent_break,
            R.drawable.dot_break,
            R.string.phase_break
        )
        WidgetPhase.BEFORE -> Accent(
            R.drawable.accent_before,
            R.drawable.dot_before,
            R.string.phase_before
        )
        WidgetPhase.DONE -> Accent(
            R.drawable.accent_done,
            R.drawable.dot_done,
            R.string.phase_done
        )
        WidgetPhase.WEEKEND -> Accent(
            R.drawable.accent_weekend,
            R.drawable.dot_weekend,
            R.string.phase_weekend
        )
        WidgetPhase.EMPTY -> Accent(
            R.drawable.accent_empty,
            R.drawable.dot_empty,
            R.string.phase_empty
        )
    }

    private data class Accent(val bar: Int, val dot: Int, val labelRes: Int)
}
