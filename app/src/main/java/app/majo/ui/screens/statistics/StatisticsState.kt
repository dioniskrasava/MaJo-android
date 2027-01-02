package app.majo.ui.screens.statistics

import app.majo.domain.model.action.Action

data class StatisticsState(
    val isLoading: Boolean = true,
    val totalPointsAllTime: Double = 0.0,
    val totalPointsThisMonth: Double = 0.0,
    val totalPointsThisWeek: Double = 0.0,
    val totalRecords: Int = 0,
    val topActions: List<TopAction> = emptyList(),
    /** Очки по категориям: название категории → сумма (категории редактируемые, №33). */
    val pointsByCategory: Map<String, Double> = emptyMap(),
    /**
     * Очки по дням текущего месяца (решение №31): день месяца (1..31) → сумма.
     * Дни без записей отсутствуют; для графика экран подставляет нули
     * по [daysInMonth].
     */
    val pointsByDay: Map<Int, Double> = emptyMap(),
    /** Сколько дней в текущем месяце — чтобы график рисовал все столбики. */
    val daysInMonth: Int = 0
)

data class TopAction(
    val action: Action,
    val totalPoints: Double
)