package com.example.api

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse
}

object RetrofitClient {
    private const val TAG = "RetrofitClient"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(loggingInterceptor)
        .build()

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    val moshiInstance: Moshi = moshi
}

class GeminiFaceComparer {
    private val TAG = "GeminiFaceComparer"

    suspend fun compareFaces(
        image1: Bitmap,
        image2: Bitmap
    ): Result<FaceComparisonResult> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.failure(
                Exception("Gemini API key is not configured. Please add your key in the Secrets panel in AI Studio.")
            )
        }

        // Convert Bitmaps to Base64 JPEG strings (compressed slightly to avoid huge payloads)
        val image1Base64 = bitmapToBase64(image1)
        val image2Base64 = bitmapToBase64(image2)

        val prompt = "Compare the faces of the persons in these two images. Determine if they are the EXACT SAME PERSON. " +
                "Evaluate similarities and differences in key facial structures, including eyes, nose shape, lip shape, jawline, cheekbones, and face proportions. " +
                "Be detailed but precise. Output the response strictly as a JSON object matching the defined schema."

        // Construct properties map for the JSON schema
        val schemaProperties = mapOf(
            "match" to SchemaProperty(
                type = "BOOLEAN",
                description = "True if the two images depict the exact same person, false otherwise."
            ),
            "confidenceScore" to SchemaProperty(
                type = "INTEGER",
                description = "Integer confidence score from 0 to 100 on how likely they are to match."
            ),
            "explanation" to SchemaProperty(
                type = "STRING",
                description = "A concise, detailed visual analysis explaining the face comparison findings."
            ),
            "similarities" to SchemaProperty(
                type = "ARRAY",
                description = "List of similar facial characteristics found.",
                items = ResponseSchema(type = "STRING")
            ),
            "differences" to SchemaProperty(
                type = "ARRAY",
                description = "List of distinct differences in facial characteristics found.",
                items = ResponseSchema(type = "STRING")
            )
        )

        val responseSchema = ResponseSchema(
            type = "OBJECT",
            properties = schemaProperties,
            required = listOf("match", "confidenceScore", "explanation", "similarities", "differences")
        )

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = prompt),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = image1Base64)),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = image2Base64))
                    )
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                responseSchema = responseSchema,
                temperature = 0.2f
            ),
            systemInstruction = Content(
                parts = listOf(
                    Part(text = "You are an expert biometrics and forensic facial comparison system. Be objective and extremely accurate.")
                )
            )
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                Log.d(TAG, "Gemini Response JSON: $jsonText")
                val adapter = RetrofitClient.moshiInstance.adapter(FaceComparisonResult::class.java)
                val result = adapter.fromJson(jsonText)
                if (result != null) {
                    Result.success(result)
                } else {
                    Result.failure(Exception("Failed to parse face comparison result from response."))
                }
            } else {
                Result.failure(Exception("Gemini returned an empty response. Ensure the images contain visible faces."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini call failed", e)
            Result.failure(e)
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = ByteArrayOutputStream()
        // Compress to 85% JPEG to preserve detail while reducing size
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
        val byteArray = outputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }
}
