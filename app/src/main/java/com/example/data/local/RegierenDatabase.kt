package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class SessionEntity(
  @PrimaryKey val id: String,
  val title: String,
  val mode: String,
  val modelId: String,
  val previewSnippet: String,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(
  tableName = "messages",
  foreignKeys =
    [
      ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("sessionId")],
)
data class MessageEntity(
  @PrimaryKey val id: String,
  val sessionId: String,
  val role: String,
  val mode: String,
  val content: String,
  val thinkingTrace: String,
  val attachmentPath: String?,
  val generatedImagePath: String?,
  val modelId: String,
  val timestamp: Long,
  val isError: Boolean = false,
)

@Dao
interface RegierenDao {
  @Query("SELECT * FROM sessions ORDER BY updatedAt DESC")
  fun observeSessions(): Flow<List<SessionEntity>>

  @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
  fun observeMessages(sessionId: String): Flow<List<MessageEntity>>

  @Query("SELECT * FROM sessions WHERE id = :sessionId LIMIT 1")
  suspend fun getSession(sessionId: String): SessionEntity?

  @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
  suspend fun getMessagesSnapshot(sessionId: String): List<MessageEntity>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertSessionIfAbsent(session: SessionEntity): Long

  @Update suspend fun updateSessionRow(session: SessionEntity)

  @Transaction
  suspend fun upsertSession(session: SessionEntity) {
    val insertedId = insertSessionIfAbsent(session)
    if (insertedId == -1L) {
      updateSessionRow(session)
    }
  }

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: MessageEntity)

  @Update suspend fun updateMessage(message: MessageEntity)

  @Query("DELETE FROM sessions WHERE id = :sessionId")
  suspend fun deleteSession(sessionId: String)

  @Query("DELETE FROM sessions") suspend fun clearAllSessions()
}

@Database(entities = [SessionEntity::class, MessageEntity::class], version = 1, exportSchema = false)
abstract class RegierenDatabase : RoomDatabase() {
  abstract fun regierenDao(): RegierenDao

  companion object {
    @Volatile private var INSTANCE: RegierenDatabase? = null

    fun getInstance(context: Context): RegierenDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                RegierenDatabase::class.java,
                "regieren_local.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
