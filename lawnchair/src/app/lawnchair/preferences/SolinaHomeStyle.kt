package app.lawnchair.preferences

import android.content.Context

/**
 * The one place that answers "should the home screen behave like Solina 1.5.5?".
 * Every newer home screen behaviour checks this, so both styles share one layout database.
 */
object SolinaHomeStyle {
    @JvmStatic
    fun isClassic(context: Context): Boolean = PreferenceManager.getInstance(context).homeClassic.get()
}
