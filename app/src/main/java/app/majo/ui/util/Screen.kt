package app.majo.ui.util

import androidx.annotation.StringRes
import app.majo.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, @StringRes val titleRes: Int, val icon: ImageVector) {
    // Новый главный экран
    data object Records : Screen("records", R.string.records_title, Icons.Filled.List)
    data object Activities : Screen("activities", R.string.activities_title, Icons.Filled.Star)
    data object Notes : Screen("notes", R.string.notes_title, Icons.Filled.StickyNote2)
    data object AddRecord : Screen("addRecord", R.string.add_record_title, Icons.Filled.List)
    data object AddActivity : Screen("addActivity", R.string.add_activity_title, Icons.Filled.Star)
    data object Settings : Screen("settings", R.string.settings_title, Icons.Filled.Settings)
    data object Logs : Screen("logs", R.string.logs_title, Icons.Filled.List)
    data object Statistics : Screen("statistics", R.string.statistics_title, Icons.Filled.BarChart)
    // Управление категориями (решение №33, шаг 10): не вкладка, а подэкран
    // из меню «трёх точек» Трекера.
    data object Categories : Screen("categories", R.string.categories_title, Icons.Filled.Star)

    // Маршрут для редактирования (с аргументом)
    fun withArgs(vararg args: String): String = buildString {
        append(route)
        args.forEach { append("/$it") }
    }
}
