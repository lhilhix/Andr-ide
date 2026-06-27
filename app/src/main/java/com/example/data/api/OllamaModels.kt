package com.example.data.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OllamaModelDetails(
    val format: String? = null,
    val family: String? = null,
    val families: List<String>? = null,
    val parameter_size: String? = null,
    val quantization_level: String? = null
)

@JsonClass(generateAdapter = true)
data class OllamaModel(
    val name: String,
    val modified_at: String? = null,
    val size: Long? = null,
    val digest: String? = null,
    val details: OllamaModelDetails? = null
)

@JsonClass(generateAdapter = true)
data class OllamaModelsResponse(
    val models: List<OllamaModel> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OllamaChatMessage(
    val role: String, // "system", "user", "assistant"
    val content: String
)

@JsonClass(generateAdapter = true)
data class OllamaChatOptions(
    val temperature: Float? = null,
    val num_predict: Int? = null
)

@JsonClass(generateAdapter = true)
data class OllamaChatRequest(
    val model: String,
    val messages: List<OllamaChatMessage>,
    val stream: Boolean = false,
    val options: OllamaChatOptions? = null
)

@JsonClass(generateAdapter = true)
data class OllamaChatResponse(
    val model: String? = null,
    val created_at: String? = null,
    val message: OllamaChatMessage? = null,
    val done: Boolean = false,
    val total_duration: Long? = null,
    val load_duration: Long? = null,
    val prompt_eval_count: Int? = null,
    val prompt_eval_duration: Long? = null,
    val eval_count: Int? = null,
    val eval_duration: Long? = null
)

@JsonClass(generateAdapter = true)
data class OllamaPullRequest(
    val name: String,
    val stream: Boolean = true
)

@JsonClass(generateAdapter = true)
data class OllamaPullResponse(
    val status: String? = null,
    val digest: String? = null,
    val total: Long? = null,
    val completed: Long? = null
)
