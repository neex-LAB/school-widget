package ru.makson.schoolwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** При повторном предоставлении разрешения системой снимаются точные будильники — перезакажем их. */
class AlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetUpdater.updateAll(context)
    }
}
