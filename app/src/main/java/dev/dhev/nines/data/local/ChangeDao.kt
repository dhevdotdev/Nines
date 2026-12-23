package dev.dhev.nines.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.dhev.nines.data.local.entity.ChangeEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface ChangeDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(change: ChangeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(changes: List<ChangeEntity>)

    @Query("SELECT id FROM changes")
    suspend fun ids(): List<String>

    @Query("SELECT id FROM changes WHERE inFile = 1")
    suspend fun idsInFile(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM changes WHERE id = :id)")
    suspend fun has(id: String): Boolean

    @Query("UPDATE changes SET inFile = :inFile WHERE id = :id")
    suspend fun setInFile(
        id: String,
        inFile: Boolean,
    )

    @Query("SELECT * FROM changes WHERE inFile = 1 OR handledAt >= :since ORDER BY handledAt DESC, rowid DESC")
    suspend fun recent(since: Instant): List<ChangeEntity>

    @Query("SELECT * FROM changes WHERE inFile = 1 OR handledAt >= :since ORDER BY handledAt DESC, rowid DESC")
    fun observeRecent(since: Instant): Flow<List<ChangeEntity>>
}
