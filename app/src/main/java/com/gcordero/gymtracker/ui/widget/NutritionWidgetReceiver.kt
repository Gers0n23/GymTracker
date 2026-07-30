package com.gcordero.gymtracker.ui.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.gcordero.gymtracker.data.widget.NutritionWidgetSync

class NutritionWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = NutritionWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        NutritionWidgetSync.schedulePeriodic(context)
        NutritionWidgetSync.requestImmediate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        NutritionWidgetSync.cancelPeriodic(context)
    }
}
