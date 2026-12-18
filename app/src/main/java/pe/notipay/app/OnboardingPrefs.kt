package pe.notipay.app

import android.content.Context

/** Recuerda si ya se mostró la bienvenida (onboarding) la primera vez que se abre la app. */
class OnboardingPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun isFirstTime(): Boolean = prefs.getBoolean(KEY_IS_FIRST_TIME, true)

    fun setNotFirstTime() {
        prefs.edit().putBoolean(KEY_IS_FIRST_TIME, false).apply()
    }

    private companion object {
        const val KEY_IS_FIRST_TIME = "is_first_time"
    }
}
