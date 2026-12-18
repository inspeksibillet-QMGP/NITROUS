package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.FitStatus
import com.example.data.model.HazardAiAnalysis
import com.example.data.model.HazardCategory
import com.example.data.model.RiskLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SafetyAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SafetyAiService {

    private val hazardSchema = Schema.obj(
        properties = mapOf(
            "hazardTitle" to Schema.string(
                description = "Judul singkat bahaya keselamatan kerja dalam Bahasa Indonesia (maksimal 100 karakter)."
            ),
            "hazardCategory" to Schema.enumeration(
                values = HazardCategory.entries.map { it.name },
                description = "Kategori sumber bahaya K3 paling dominan."
            ),
            "riskLevel" to Schema.enumeration(
                values = RiskLevel.entries.map { it.name },
                description = "Tingkat keparahan risiko keselamatan kerja."
            ),
            "detectedHazards" to Schema.array(
                items = Schema.string(),
                description = "Daftar 1 hingga 5 sumber bahaya spesifik yang terlihat pada gambar dalam Bahasa Indonesia."
            ),
            "ppeCompliance" to Schema.string(
                description = "Evaluasi singkat kepatuhan APD (Helm, Rompi, Kacamata, Sarung Tangan, Sepatu Safety) pada gambar."
            ),
            "recommendedAction" to Schema.string(
                description = "Langkah mitigasi dan pengendalian K3 segera dalam Bahasa Indonesia."
            ),
            "summary" to Schema.string(
                description = "Ringkasan inspeksi keselamatan kerja pada area tersebut dalam 1-2 kalimat."
            )
        )
    )

    private fun hazardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = hazardSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val hazardSystemInstruction = content {
        text(
            "Anda adalah Auditor Keselamatan dan Kesehatan Kerja (K3 / HSE) industri profesional. " +
                "Analisis foto area kerja secara objektif dan akurat. Identifikasi setiap sumber bahaya fisik, " +
                "mekanis, listrik, kimia, ketinggian, kebakaran, ergonomi, atau pelanggaran APD yang tampak. " +
                "Berikan jawaban terstruktur dalam Bahasa Indonesia yang jelas, teknis, dan dapat langsung ditindaklanjuti."
        )
    }

    private val healthSystemInstruction = content {
        text(
            "Anda adalah Dokter Perusahaan / Petugas Kesehatan Kerja (K3) industri. " +
                "Berikan panduan triase singkat (maksimal 3 kalimat, Bahasa Indonesia) mengenai kelayakan kerja " +
                "dan tindakan pencegahan di area industri berdasarkan keluhan dan tanda vital karyawan."
        )
    }

    private val primaryHazardModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = hazardConfig(ThinkingLevel.LOW),
            systemInstruction = hazardSystemInstruction
        )
    }

    private val fallbackHazardModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = hazardConfig(ThinkingLevel.MINIMAL),
            systemInstruction = hazardSystemInstruction
        )
    }

    private val primaryHealthModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = healthSystemInstruction
        )
    }

    private val fallbackHealthModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = healthSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun downscaleForUpload(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    suspend fun analyzeWorkplaceHazard(
        bitmap: Bitmap,
        areaHint: String
    ): HazardAiAnalysis {
        val scaledBitmap = downscaleForUpload(bitmap)
        val promptText = buildString {
            append("Lakukan identifikasi sumber bahaya K3 pada gambar area industri ini.")
            if (areaHint.isNotBlank()) {
                append(" Konteks lokasi: $areaHint.")
            }
            append(" Jika kondisi tampak aman, tetap laporkan potensi bahaya laten atau verifikasi kepatuhan APD.")
        }

        val inputContent = content {
            image(scaledBitmap)
            text(promptText)
        }

        val jsonString = runWithFallback(
            primary = primaryHazardModel,
            fallback = fallbackHazardModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons kosong.")
        }

        val json = JSONObject(jsonString)
        val findingsArray = json.optJSONArray("detectedHazards")
        val findings = if (findingsArray != null) {
            (0 until findingsArray.length())
                .mapNotNull { idx -> findingsArray.optString(idx).takeIf { it.isNotBlank() } }
                .take(10)
        } else {
            emptyList()
        }

        return HazardAiAnalysis(
            hazardTitle = json.optString("hazardTitle", "Temuan Inspeksi K3").take(120),
            hazardCategory = HazardCategory.fromRaw(json.optString("hazardCategory")),
            riskLevel = RiskLevel.fromRaw(json.optString("riskLevel")),
            detectedHazards = findings.ifEmpty { listOf("Diperlukan inspeksi visual lanjutan di lokasi.") },
            ppeCompliance = json.optString("ppeCompliance", "Pastikan APD standar industri terpasang lengkap.").take(300),
            recommendedAction = json.optString("recommendedAction", "Terapkan kontrol keselamatan dan laporkan ke supervisor K3.").take(600),
            summary = json.optString("summary", "Analisis keselamatan area selesai.").take(400)
        )
    }

    suspend fun generateHealthGuidance(
        fitStatus: FitStatus,
        bodyTempCelsius: Double,
        fatigueLevel: Int,
        heartRateBpm: Int,
        symptoms: List<String>,
        notes: String
    ): String {
        val prompt = buildString {
            append("Status Fit-to-Work: ${fitStatus.label}. ")
            append("Suhu tubuh: ${String.format("%.1f", bodyTempCelsius)}°C. ")
            append("Tingkat kelelahan: $fatigueLevel/5. ")
            append("Denyut nadi: $heartRateBpm bpm. ")
            if (symptoms.isNotEmpty()) {
                append("Gejala: ${symptoms.joinToString(", ")}. ")
            } else {
                append("Gejala: Tidak ada keluhan khusus. ")
            }
            if (notes.isNotBlank()) {
                append("Catatan: $notes. ")
            }
            append("Berikan rekomendasi K3 dan tindakan medis awal yang singkat dan jelas dalam Bahasa Indonesia.")
        }

        val guidance = runWithFallback(
            primary = primaryHealthModel,
            fallback = fallbackHealthModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (guidance.isBlank()) {
            throw IllegalStateException("Model AI tidak mengembalikan panduan kesehatan.")
        }
        return guidance.trim().take(800)
    }
}
