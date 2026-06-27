package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface OllamaDao {
    // Hosts
    @Query("SELECT * FROM ollama_hosts ORDER BY name ASC")
    fun getAllHosts(): Flow<List<OllamaHost>>

    @Query("SELECT * FROM ollama_hosts WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultHost(): OllamaHost?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHost(host: OllamaHost)

    @Update
    suspend fun updateHost(host: OllamaHost)

    @Delete
    suspend fun deleteHost(host: OllamaHost)

    @Query("UPDATE ollama_hosts SET isDefault = 0")
    suspend fun clearDefaultHosts()

    @Transaction
    suspend fun setDefaultHost(hostId: Int) {
        clearDefaultHosts()
        QuerySetDefaultHost(hostId)
    }

    @Query("UPDATE ollama_hosts SET isDefault = 1 WHERE id = :hostId")
    suspend fun QuerySetDefaultHost(hostId: Int)

    // Sessions
    @Query("SELECT * FROM chat_sessions ORDER BY createdAt DESC")
    fun getAllSessions(): Flow<List<ChatSession>>

    @Query("SELECT * FROM chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Int): ChatSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSession): Long

    @Update
    suspend fun updateSession(session: ChatSession)

    @Delete
    suspend fun deleteSession(session: ChatSession)

    // Messages
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getMessagesForSession(sessionId: Int): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage): Long

    @Update
    suspend fun updateMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: Int)
}
