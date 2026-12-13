package ru.makson.schoolwidget

import android.content.Context

/**
 * Внешний вид виджета. Тема — это не доменные данные, поэтому она хранится
 * отдельно от расписания и не попадает в WidgetState.
 */
enum class WidgetTheme(
    val labelRes: Int,
    val backgroundRes: Int,
    val swatchColor: Int
) {
    MIDNIGHT(R.string.theme_midnight, R.drawable.bg_midnight, 0xFF5EEAD4.toInt()),
    GRAPHITE(R.string.theme_graphite, R.drawable.bg_graphite, 0xFFB8C0CC.toInt()),
    LAVENDER(R.string.theme_lavender, R.drawable.bg_lavender, 0xFFC4B5FD.toInt()),
    MINT(R.string.theme_mint, R.drawable.bg_mint, 0xFF6EE7B7.toInt())
}

object ThemeStore {
    private const val PREFS_NAME = "school_widget_theme"
    private const val KEY_THEME = "theme_id"

    fun load(context: Context): WidgetTheme {
        val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME, WidgetTheme.MIDNIGHT.name)
        return runCatching { WidgetTheme.valueOf(name ?: WidgetTheme.MIDNIGHT.name) }
            .getOrDefault(WidgetTheme.MIDNIGHT)
    }

    fun save(context: Context, theme: WidgetTheme) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, theme.name)
            .commit()
    }
}
