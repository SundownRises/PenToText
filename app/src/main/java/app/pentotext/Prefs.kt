package app.pentotext

import android.content.Context
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("pentotext", Context.MODE_PRIVATE)

    var keepLineBreaks: Boolean
        get() = sp.getBoolean("keepLineBreaks", true)
        set(v) = sp.edit { putBoolean("keepLineBreaks", v) }

    var panelX: Int
        get() = sp.getInt("panelX", 80)
        set(v) = sp.edit { putInt("panelX", v) }

    var panelY: Int
        get() = sp.getInt("panelY", 120)
        set(v) = sp.edit { putInt("panelY", v) }

    var padWidthDp: Int
        get() = sp.getInt("padWidthDp", 640)
        set(v) = sp.edit { putInt("padWidthDp", v) }

    var bandCount: Int
        get() = sp.getInt("bandCount", 3)
        set(v) = sp.edit { putInt("bandCount", v) }
}
