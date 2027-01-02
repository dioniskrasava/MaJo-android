package app.majo.domain.model.action

import kotlinx.serialization.Serializable

/**
 * Модель отслеживаемой активности.
 *
 * Это **доменная модель** (Domain Model) — центральное понятие в слое бизнес-логики.
 * Она содержит все атрибуты, необходимые для работы с активностью
 * в коде приложения (ViewModel, Use Cases), и полностью независима
 * от формата хранения данных (ActionEntity).
 *
 * Примеры:
 * - Бег
 * - Медитация
 * - Программирование
 * - Тренировка
 *
 * Каждая активность определяет:
 * - в каких единицах измеряется выполнение
 * - сколько очков начисляется за единицу
 *
 * @property id Уникальный идентификатор активности (Primary Key).
 * @property name Название активности, отображаемое пользователю.
 * @property type Тип активности, используется для классификации и логики (например, [ActionType.TIME]).
 * @property unit Единица измерения, в которой ведется трекинг (например, [UnitType.MINUTE], [UnitType.KM]).
 * @property pointsPerUnit Количество очков, которое пользователь получает за каждую единицу [unit].
 * @property category Название категории — имя строки из таблицы `categories`
 * (решение №33). Пустая строка означает «категория не выбрана» и встречается
 * только у очень старых данных; форма всегда подставляет существующую.
 * @property isActive Живёт ли активность сейчас (true — не в архиве). Значение не хранится
 * как «истина»: при чтении из базы оно вычисляется по наличию **открытого периода жизни**
 * (`action_periods.to IS NULL`). Ушла в архив — false, вернулась — снова true (решение №20).
 * @property createdAt Временная метка создания активности в миллисекундах. Значение по умолчанию: текущее время.
 * @property nature Природа активности: полезная, нейтральная или вредная. Значение по умолчанию: [ActionNature.NEUTRAL].
 * @property sortOrder Порядок в ручной сортировке. Меньше — выше в списке. Значение по умолчанию: 0.
 * @property isDaily Признак «ежедневная активность»: участвует в блоке «обязательное на сегодня».
 * @property dailyMinValue Минимальное значение для ежедневной активности; при записи меньше него
 * состояние считается «частично». Для [ActionType.BINARY] не используется (null).
 */
@Serializable
data class Action(
    val id: Long,
    val name: String,
    val type: ActionType,
    val unit: UnitType,
    val pointsPerUnit: Double,
    val category: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val color: String = "Purple",
    val ticker: String = "",
    val nature: ActionNature = ActionNature.NEUTRAL,
    val sortOrder: Int = 0,
    val isDaily: Boolean = false,
    val dailyMinValue: Double? = null,
    /**
     * Иконка активности: имя из каталога иконок (`ui/components/ActionIcons.kt`).
     * Пустая строка — иконка не выбиралась, UI показывает иконку по [type]
     * (поведение до появления поля). Хранится строкой, чтобы не тащить
     * Compose в domain.
     */
    val icon: String = ""
)