package com.fakecall.phone

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast

/** Home-screen widget (1x1): one tap starts the call, the remaining time is shown on the widget. */
class CallWidget : AppWidgetProvider() {
    companion object {
        const val ACTION = "com.fakecall.phone.WIDGET_CALL"

        private fun views(c: Context): RemoteViews {
            val v = RemoteViews(c.packageName, R.layout.widget_call)
            val pi = PendingIntent.getBroadcast(
                c, 11, Intent(c, CallWidget::class.java).setAction(ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.wRoot, pi)
            return v
        }

        private fun ids(c: Context): IntArray =
            AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, CallWidget::class.java))

        /** Back to the plain "Call" look. */
        fun reset(c: Context) {
            try {
                val i = ids(c)
                if (i.isEmpty()) return
                AppWidgetManager.getInstance(c).updateAppWidget(i, views(c))
            } catch (e: Exception) { }
        }

        /** Shows the countdown on the widget. */
        fun countdown(c: Context, delayMs: Long) {
            try {
                val i = ids(c)
                if (i.isEmpty()) return
                val v = views(c)
                v.setViewVisibility(R.id.wLbl, View.GONE)
                v.setViewVisibility(R.id.wCd, View.VISIBLE)
                v.setChronometerCountDown(R.id.wCd, true)
                v.setChronometer(R.id.wCd, SystemClock.elapsedRealtime() + delayMs, null, true)
                AppWidgetManager.getInstance(c).updateAppWidget(i, v)
            } catch (e: Exception) { }
        }

        /** Used by the widget and the quick-settings tile. */
        fun start(c: Context) {
            val delay = c.getSharedPreferences("sc", Context.MODE_PRIVATE).getFloat("delay", 1f)
            val ms = (delay * 1000).toLong()
            val fa = CallData.lang(c) == "fa"
            Toast.makeText(c, if (fa) "تماس شروع شد" else "Call started", Toast.LENGTH_SHORT).show()
            if (ms > 0) countdown(c, ms)
            CallLauncher.schedule(c, ms)
        }
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, views(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION) start(context)
    }
}
