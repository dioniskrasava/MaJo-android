package app.majo.ui.screens.matrix

import app.majo.domain.model.record.ActionRecord
import app.majo.ui.util.atStartOfDay

/**
 * Содержимое одной ячейки матрицы: **все** записи активности за день, а не только первая.
 *
 * Раньше матрица хранила `Pair<id первой записи, сумма очков>` и по клику открывала
 * ровно одну запись — остальные записи дня были недоступны (баг B8). Теперь ячейка
 * держит список, а экран показывает его в диалоге «Записи за день» (решение №26).
 *
 * Список отсортирован **по времени записи**, а не по `id`: в диалоге записи должны
 * идти в том порядке, в каком они происходили. Сумма очков считается по снимкам
 * `totalPoints` и нужна только для цвета ячейки — историю она не пересчитывает.
 *
 * @property records Записи активности за день, по возрастанию времени.
 * @property totalPoints Сумма очков этих записей; отрицательная — у вредного.
 */
data class MatrixCell(
    val records: List<ActionRecord>,
    val totalPoints: Double
) {
    /** Есть ли за день хотя бы одна запись (цвет ячейки: серая/зелёная/красная). */
    val isEmpty: Boolean get() = records.isEmpty()

    /**
     * Несколько записей за день.
     *
     * Ячейка показывает их количество: иначе пользователь не догадается, что за
     * клеткой скрыто больше одной записи, и «сумма не сходится с одной записью».
     */
    val hasMany: Boolean get() = records.size > 1

    /** Id первой по времени записи; `null`, если записей нет. */
    val firstRecordId: Long? get() = records.firstOrNull()?.id
}

/**
 * Группирует записи периода в ячейки матрицы: ключ — `(activityId, начало дня)`.
 *
 * Функция чистая и живёт рядом с экраном (как `filterLogList` у логов), чтобы
 * правило «что попадает в ячейку» можно было покрыть обычным JVM-тестом:
 * `MatrixViewModel` только подписывается на Room и делегирует сюда.
 *
 * @param records Записи за период, в любом порядке (Room отдаёт по убыванию времени).
 * @return Карта ячеек; записи внутри каждой ячейки отсортированы по времени.
 */
fun groupRecordsByDay(records: List<ActionRecord>): Map<Pair<Long, Long>, MatrixCell> {
    return records
        .groupBy { record -> record.activityId to record.timestamp.atStartOfDay() }
        .mapValues { (_, dayRecords) ->
            val ordered = dayRecords.sortedWith(compareBy({ it.timestamp }, { it.id }))
            MatrixCell(
                records = ordered,
                totalPoints = ordered.sumOf { it.totalPoints }
            )
        }
}
