package ru.makson.schoolwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlin.math.max

/**
 * Единственная точка, которая работает с AlarmManager. Вызывается только при
 * реальном обновлении виджета — предпросмотр и смена темы не перезаказывают будильник.
 */
object AlarmScheduler {
    const val REQUEST_CODE = 101
    private const val WINDOW_MS = 600_000L

    fun schedule(context: Context, boundaryMs: Long?) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(context)

        // Отменяем прежний будильник, чтобы не копить точные wake-up'ы
        // и не будить устройство после очистки расписания.
        manager.cancel(pending)
        if (boundaryMs == null) return
        val triggerAt = max(boundaryMs + 1_000L, System.currentTimeMillis() + 1_000L)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
                // API 31+ всё равно растягивает окна короче 10 минут до 10 минут.
                manager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MS, pending)
            } else {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (e: SecurityException) {
            manager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MS, pending)
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        manager.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WidgetRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
