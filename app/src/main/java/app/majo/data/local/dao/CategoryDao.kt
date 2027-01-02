package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.majo.data.local.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO таблицы категорий (`categories`).
 *
 * Считает активности по имени категории: правило «удалять только пустые»
 * (решение №36) проверяется по `actions.category`, в котором лежит имя.
 */
@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY id")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories WHERE name = :name")
    suspend fun countByName(name: String): Int

    /** Сколько активностей используют категорию: такое удаление запрещено (№36). */
    @Query("SELECT COUNT(*) FROM actions WHERE category = :name")
    suspend fun countActions(name: String): Int

    @Insert
    suspend fun insert(category: CategoryEntity)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    /**
     * Переводит активности со старого имени категории на новое.
     * Вызывается в одной транзакции с обновлением строки категории.
     */
    @Query("UPDATE actions SET category = :newName WHERE category = :oldName")
    suspend fun renameActions(oldName: String, newName: String)
}
