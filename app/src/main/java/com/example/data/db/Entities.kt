package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "ollama_hosts")
data class OllamaHost(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val url: String,
    val headerName: String? = null,
    val headerValue: String? = null,
    val isDefault: Boolean = false
)

@Entity(tableName = "chat_sessions")
data class ChatSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val model: String,
    val systemPrompt: String = "You are a helpful, respectful, and honest assistant.",
    val temperature: Float = 0.7f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["sessionId"])]
)
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionId: Int,
    val role: String, // "system", "user", "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isPending: Boolean = false,
    val tokensPerSec: Double = 0.0,
    val evalCount: Int = 0,
    val evalDuration: Long = 0
)
