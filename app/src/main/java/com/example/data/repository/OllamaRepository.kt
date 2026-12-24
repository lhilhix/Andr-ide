package com.example.data.repository

import com.example.data.api.*
import com.example.data.db.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class OllamaRepository(private val dao: OllamaDao) {

    // Database: Hosts
    val allHosts: Flow<List<OllamaHost>> = dao.getAllHosts()

    suspend fun getDefaultHost(): OllamaHost? = dao.getDefaultHost()

    suspend fun insertHost(host: OllamaHost) = dao.insertHost(host)

    suspend fun updateHost(host: OllamaHost) = dao.updateHost(host)

    suspend fun deleteHost(host: OllamaHost) = dao.deleteHost(host)

    suspend fun setDefaultHost(hostId: Int) = dao.setDefaultHost(hostId)

    // Database: Sessions
    val allSessions: Flow<List<ChatSession>> = dao.getAllSessions()

    suspend fun getSessionById(id: Int): ChatSession? = dao.getSessionById(id)

    suspend fun insertSession(session: ChatSession): Long = dao.insertSession(session)

    suspend fun updateSession(session: ChatSession) = dao.updateSession(session)

    suspend fun deleteSession(session: ChatSession) {
        dao.deleteMessagesForSession(session.id)
        dao.deleteSession(session)
    }

    // Database: Messages
    fun getMessagesForSession(sessionId: Int): Flow<List<ChatMessage>> =
        dao.getMessagesForSession(sessionId)

    suspend fun insertMessage(message: ChatMessage): Long = dao.insertMessage(message)

    suspend fun updateMessage(message: ChatMessage) = dao.updateMessage(message)

    suspend fun deleteMessagesForSession(sessionId: Int) = dao.deleteMessagesForSession(sessionId)

    // API Service Factory
    private fun createApiService(host: OllamaHost): OllamaApiService {
        val okHttpBuilder = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(300, TimeUnit.SECONDS)

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.HEADERS
        }
        okHttpBuilder.addInterceptor(logging)

        if (!host.headerName.isNullOrBlank() && !host.headerValue.isNullOrBlank()) {
            okHttpBuilder.addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(host.headerName.trim(), host.headerValue.trim())
                    .build()
                chain.proceed(request)
            }
        }

        val url = host.url.trim()
        val baseUrl = if (url.endsWith("/")) url else "$url/"

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpBuilder.build())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        return retrofit.create(OllamaApiService::class.java)
    }

    // Network API Calls
    suspend fun getModels(host: OllamaHost): List<OllamaModel> {
        val api = createApiService(host)
        val response = api.getModels()
        if (response.isSuccessful) {
            return response.body()?.models ?: emptyList()
        } else {
            val errorMsg = response.errorBody()?.string() ?: ""
            throw Exception("Failed to fetch models (HTTP ${response.code()}): $errorMsg")
        }
    }

    suspend fun chat(host: OllamaHost, request: OllamaChatRequest): OllamaChatResponse {
        val api = createApiService(host)
        val response = api.chat(request)
        if (response.isSuccessful) {
            return response.body() ?: throw Exception("Null response body")
        } else {
            val errorMsg = response.errorBody()?.string() ?: ""
            throw Exception("Chat failed (HTTP ${response.code()}): $errorMsg")
        }
    }

    suspend fun chatStream(host: OllamaHost, request: OllamaChatRequest): Flow<OllamaChatResponse> = flow {
        val api = createApiService(host)
        val response = api.chatStream(request)
        if (!response.isSuccessful) {
            val errorMsg = response.errorBody()?.string() ?: ""
            throw Exception("Chat stream failed (HTTP ${response.code()}): $errorMsg")
        }
        val responseBody = response.body() ?: throw Exception("Empty response body")
        val reader = responseBody.charStream().buffered()
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
        val adapter = moshi.adapter(OllamaChatResponse::class.java)

        try {
            var line: String? = reader.readLine()
            while (line != null) {
                if (line.isNotBlank()) {
                    try {
                        val chatResponse = adapter.fromJson(line)
                        if (chatResponse != null) {
                            emit(chatResponse)
                        }
                    } catch (_: Exception) {
                        // Skip unparseable NDJSON fragment
                    }
                }
                line = reader.readLine()
            }
        } finally {
            try {
                reader.close()
            } catch (_: Exception) {}
        }
    }.flowOn(Dispatchers.IO)

    suspend fun pullModel(host: OllamaHost, modelName: String): Flow<OllamaPullResponse> = flow {
        val api = createApiService(host)
        val response = api.pullModel(OllamaPullRequest(name = modelName))
        if (!response.isSuccessful) {
            val errorMsg = response.errorBody()?.string() ?: ""
            throw Exception("Pull model failed (HTTP ${response.code()}): $errorMsg")
        }
        val responseBody = response.body() ?: throw Exception("Empty response body")
        val reader = responseBody.charStream().buffered()
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
        val adapter = moshi.adapter(OllamaPullResponse::class.java)

        try {
            var line: String? = reader.readLine()
            while (line != null) {
                if (line.isNotBlank()) {
                    val pullResponse = adapter.fromJson(line)
                    if (pullResponse != null) {
                        emit(pullResponse)
                    }
                }
                line = reader.readLine()
            }
        } finally {
            reader.close()
        }
    }.flowOn(Dispatchers.IO)
}
