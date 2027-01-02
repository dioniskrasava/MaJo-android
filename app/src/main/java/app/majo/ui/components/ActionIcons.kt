package app.majo.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import app.majo.domain.model.action.Action

/**
 * Каталог иконок, которые можно выбрать у активности.
 *
 * Иконки — векторные иконки Google Material Design из подключённой библиотеки
 * `material-icons-extended` (не системные): они вшиты в APK и работают офлайн.
 *
 * Иконка хранится в базе **строкой** (имя из [vectors]), а не сам объект:
 * domain и Room не знают про Compose. Неизвестное имя (например, из старого
 * бэкапа) при чтении тихо откатывается к иконке по типу активности.
 */
object ActionIcons {

    /** Доступные для выбора иконки: имя → вектор. Порядок = порядок в форме. */
    val vectors: Map<String, ImageVector> = mapOf(
        // --- Движение и спорт ---
        "DirectionsRun" to Icons.Filled.DirectionsRun,
        "DirectionsWalk" to Icons.Filled.DirectionsWalk,
        "DirectionsBike" to Icons.Filled.DirectionsBike,
        "DirectionsCar" to Icons.Filled.DirectionsCar,
        "DirectionsBoat" to Icons.Filled.DirectionsBoat,
        "DirectionsSubway" to Icons.Filled.DirectionsSubway,
        "Hiking" to Icons.Filled.Hiking,
        "Pool" to Icons.Filled.Pool,
        "Rowing" to Icons.Filled.Rowing,
        "Skateboarding" to Icons.Filled.Skateboarding,
        "Snowboarding" to Icons.Filled.Snowboarding,
        "Surfing" to Icons.Filled.Surfing,
        "Sailing" to Icons.Filled.Sailing,
        "FitnessCenter" to Icons.Filled.FitnessCenter,
        "SportsSoccer" to Icons.Filled.SportsSoccer,
        "SportsBasketball" to Icons.Filled.SportsBasketball,
        "SportsTennis" to Icons.Filled.SportsTennis,
        "SportsGolf" to Icons.Filled.SportsGolf,
        "SportsBaseball" to Icons.Filled.SportsBaseball,
        "SportsHockey" to Icons.Filled.SportsHockey,
        "SportsVolleyball" to Icons.Filled.SportsVolleyball,
        "SportsHandball" to Icons.Filled.SportsHandball,
        "SportsCricket" to Icons.Filled.SportsCricket,
        "SportsMartialArts" to Icons.Filled.SportsMartialArts,
        "SportsGymnastics" to Icons.Filled.SportsGymnastics,
        "SportsMotorsports" to Icons.Filled.SportsMotorsports,

        // --- Время и распорядок ---
        "AccessTime" to Icons.Filled.AccessTime,
        "Alarm" to Icons.Filled.Alarm,
        "AlarmAdd" to Icons.Filled.AlarmAdd,
        "Bedtime" to Icons.Filled.Bedtime,
        "WbSunny" to Icons.Filled.WbSunny,
        "WbTwilight" to Icons.Filled.WbTwilight,
        "Timer" to Icons.Filled.Timer,
        "HourglassBottom" to Icons.Filled.HourglassBottom,
        "HourglassTop" to Icons.Filled.HourglassTop,
        "Update" to Icons.Filled.Update,
        "History" to Icons.Filled.History,
        "Event" to Icons.Filled.Event,
        "CalendarMonth" to Icons.Filled.CalendarMonth,
        "Schedule" to Icons.Filled.Schedule,

        // --- Еда и напитки ---
        "Restaurant" to Icons.Filled.Restaurant,
        "RestaurantMenu" to Icons.Filled.RestaurantMenu,
        "LocalCafe" to Icons.Filled.LocalCafe,
        "LocalBar" to Icons.Filled.LocalBar,
        "LocalPizza" to Icons.Filled.LocalPizza,
        "LunchDining" to Icons.Filled.LunchDining,
        "DinnerDining" to Icons.Filled.DinnerDining,
        "BreakfastDining" to Icons.Filled.BreakfastDining,
        "FreeBreakfast" to Icons.Filled.FreeBreakfast,
        "RamenDining" to Icons.Filled.RamenDining,
        "BakeryDining" to Icons.Filled.BakeryDining,
        "Cookie" to Icons.Filled.Cookie,
        "Icecream" to Icons.Filled.Icecream,
        "LocalDrink" to Icons.Filled.LocalDrink,
        "LocalGroceryStore" to Icons.Filled.LocalGroceryStore,
        "ShoppingBasket" to Icons.Filled.ShoppingBasket,

        // --- Работа и учёба ---
        "Work" to Icons.Filled.Work,
        "School" to Icons.Filled.School,
        "Book" to Icons.Filled.Book,
        "MenuBook" to Icons.Filled.MenuBook,
        "LibraryBooks" to Icons.Filled.LibraryBooks,
        "Computer" to Icons.Filled.Computer,
        "Code" to Icons.Filled.Code,
        "Email" to Icons.Filled.Email,
        "BusinessCenter" to Icons.Filled.BusinessCenter,
        "Psychology" to Icons.Filled.Psychology,
        "Lightbulb" to Icons.Filled.Lightbulb,
        "Assignment" to Icons.Filled.Assignment,
        "EditNote" to Icons.Filled.EditNote,
        "FactCheck" to Icons.Filled.FactCheck,
        "Quiz" to Icons.Filled.Quiz,

        // --- Дом и быт ---
        "Home" to Icons.Filled.Home,
        "CleaningServices" to Icons.Filled.CleaningServices,
        "LocalLaundryService" to Icons.Filled.LocalLaundryService,
        "Kitchen" to Icons.Filled.Kitchen,
        "Build" to Icons.Filled.Build,
        "HomeRepairService" to Icons.Filled.HomeRepairService,
        "Yard" to Icons.Filled.Yard,
        "Pets" to Icons.Filled.Pets,
        "ChildCare" to Icons.Filled.ChildCare,
        "Toys" to Icons.Filled.Toys,

        // --- Здоровье и привычки ---
        "SelfImprovement" to Icons.Filled.SelfImprovement,
        "Spa" to Icons.Filled.Spa,
        "Favorite" to Icons.Filled.Favorite,
        "FavoriteBorder" to Icons.Filled.FavoriteBorder,
        "HealthAndSafety" to Icons.Filled.HealthAndSafety,
        "MedicalServices" to Icons.Filled.MedicalServices,
        "Medication" to Icons.Filled.Medication,
        "Healing" to Icons.Filled.Healing,
        "WaterDrop" to Icons.Filled.WaterDrop,
        "SmokingRooms" to Icons.Filled.SmokingRooms,
        "SmokeFree" to Icons.Filled.SmokeFree,
        "Warning" to Icons.Filled.Warning,
        "Block" to Icons.Filled.Block,
        "DoNotDisturb" to Icons.Filled.DoNotDisturb,
        "MoneyOff" to Icons.Filled.MoneyOff,
        "Paid" to Icons.Filled.Paid,

        // --- Отдых и досуг ---
        "MusicNote" to Icons.Filled.MusicNote,
        "Headphones" to Icons.Filled.Headphones,
        "SportsEsports" to Icons.Filled.SportsEsports,
        "Movie" to Icons.Filled.Movie,
        "PhotoCamera" to Icons.Filled.PhotoCamera,
        "Videocam" to Icons.Filled.Videocam,
        "Games" to Icons.Filled.Games,

        // --- Природа ---
        "Park" to Icons.Filled.Park,
        "Forest" to Icons.Filled.Forest,
        "BeachAccess" to Icons.Filled.BeachAccess,
        "LocalFlorist" to Icons.Filled.LocalFlorist,
        "Eco" to Icons.Filled.Eco,
        "EnergySavingsLeaf" to Icons.Filled.EnergySavingsLeaf,

        // --- Разное ---
        "Star" to Icons.Filled.Star,
        "EmojiEvents" to Icons.Filled.EmojiEvents,
        "Bolt" to Icons.Filled.Bolt,
        "Whatshot" to Icons.Filled.Whatshot,
        "Check" to Icons.Filled.Check,
        "TaskAlt" to Icons.Filled.TaskAlt,
        "Checklist" to Icons.Filled.Checklist,
        "Flag" to Icons.Filled.Flag,
        "Place" to Icons.Filled.Place,
        "Phone" to Icons.Filled.Phone,
        "Security" to Icons.Filled.Security,
        "Key" to Icons.Filled.Key
    )

    /** Имена доступных иконок в порядке показа. */
    val available: List<String> = vectors.keys.toList()

    /** Вектор по имени или null, если имя неизвестно. */
    operator fun get(name: String): ImageVector? = vectors[name]
}

/**
 * Иконка для конкретной активности.
 *
 * Если иконка выбрана (`action.icon` есть в каталоге) — показываем её.
 * Иначе (не выбиралась / неизвестное имя) — прежнее поведение: иконка по типу.
 */
@androidx.compose.runtime.Composable
fun getActionIcon(action: Action): ImageVector =
    ActionIcons[action.icon] ?: getActionIcon(action.type)
