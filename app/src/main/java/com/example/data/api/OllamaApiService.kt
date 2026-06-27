package com.example.data.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface OllamaApiService {
    @GET("api/tags")
    suspend fun getModels(): Response<OllamaModelsResponse>

    @POST("api/chat")
    suspend fun chat(@Body request: OllamaChatRequest): Response<OllamaChatResponse>

    @Streaming
    @POST("api/chat")
    suspend fun chatStream(@Body request: OllamaChatRequest): Response<ResponseBody>

    @Streaming
    @POST("api/pull")
    suspend fun pullModel(@Body request: OllamaPullRequest): Response<ResponseBody>
}
