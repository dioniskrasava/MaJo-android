package app.majo.data.local

import androidx.room.Embedded

/**
 * Проекция «список + число заметок в нём».
 *
 * Число нужно для подтверждения удаления списка: непустой список удаляется
 * только с двойным подтверждением, а заметки переносятся во «Входящий».
 */
data class NoteListWithCount(
    @Embedded val list: NoteListEntity,
    val noteCount: Int
)
