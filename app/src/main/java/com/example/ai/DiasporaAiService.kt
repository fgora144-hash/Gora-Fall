package com.example.ai

import android.util.Log
import com.example.model.DatingProfile
import com.example.model.Product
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DiasporaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class FraudAssessment(
    val riskScore: Long,
    val verdict: String,
    val summary: String
)

data class CompatibilityAssessment(
    val scorePercent: Long,
    val highlights: String,
    val advice: String
)

class DiasporaAiService {

    private fun conciergeInstruction() = content {
        text(
            "Tu es le Concierge Luxe & Sécurité de DIASPORA LUX, marketplace internationale " +
                "(parfums authentiques, chaussures premium, mode homme/femme, mode africaine haut de gamme, accessoires) " +
                "et conseiller d'élégance. Réponds en français raffiné, concis et actionnable. " +
                "RÈGLE CRITIQUE DE VÉRITÉ : Ne prétends JAMAIS qu'un vendeur ou produit est vérifié " +
                "s'il n'apparaît pas explicitement avec sellerVerified=true dans le catalogue fourni."
        )
    }

    private val primaryConcierge by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = conciergeInstruction()
        )
    }

    private val fallbackConcierge by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = conciergeInstruction()
        )
    }

    private val fraudSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(description = "Fraud/counterfeit risk score from 0 to 100"),
            "verdict" to Schema.enumeration(listOf("SAIN", "A_VERIFIER", "SUSPECT"), description = "Risk classification"),
            "summary" to Schema.string(description = "Concise French explanation of authenticity or pricing anomalies")
        )
    )

    private fun fraudConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fraudSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryFraudModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = fraudConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFraudModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = fraudConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val compatibilitySchema = Schema.obj(
        properties = mapOf(
            "scorePercent" to Schema.integer(description = "Compatibility score between 0 and 100"),
            "highlights" to Schema.string(description = "Key shared values, languages, or life goals in French"),
            "advice" to Schema.string(description = "Respectful first-message suggestion for a serious relationship")
        )
    )

    private fun compatibilityConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = compatibilitySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryCompatibilityModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = compatibilityConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCompatibilityModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = compatibilityConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamConciergeAdvice(
        userQuestion: String,
        budgetEur: Double?,
        verifiedCatalog: List<Product>
    ): Flow<String> = flow {
        val catalogSnapshot = if (verifiedCatalog.isEmpty()) {
            "Catalogue vérifié actuellement vide (aucun produit approuvé en stock)."
        } else {
            verifiedCatalog.take(12).joinToString("\n") {
                "- ${it.title} (${it.category}) | ${it.priceEur} € | Stock: ${it.stock} | Boutique: ${it.sellerName} (sellerVerified=${it.sellerVerified}, pays=${it.sellerCountry})"
            }
        }
        val prompt = buildString {
            appendLine("Question client: $userQuestion")
            if (budgetEur != null) appendLine("Budget max: $budgetEur €")
            appendLine("Catalogue réel DIASPORA LUX:")
            appendLine(catalogSnapshot)
            appendLine("Donne un conseil personnalisé (parfum, tenue, taille ou sélection selon budget) sans inventer de vendeur ou produit vérifié.")
        }

        val fullText = runWithFallback(primaryConcierge, fallbackConcierge) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("Le modèle IA n'a retourné aucune réponse.")
        }
    }

    suspend fun assessProductRisk(
        title: String,
        brandName: String,
        priceEur: Double,
        originCountry: String,
        authenticityCode: String,
        description: String
    ): FraudAssessment {
        val prompt = """
            Analyse cette annonce e-commerce DIASPORA LUX pour détecter toute contrefaçon, prix anormalement bas, ou information suspecte:
            Titre: $title
            Marque: $brandName
            Prix: $priceEur EUR
            Origine déclarée: $originCountry
            Code authenticité: $authenticityCode
            Description: $description
        """.trimIndent()

        val jsonStr = runWithFallback(primaryFraudModel, fallbackFraudModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) {
            throw IllegalStateException("Réponse d'audit IA vide.")
        }
        val json = JSONObject(jsonStr)
        return FraudAssessment(
            riskScore = json.optLong("riskScore", 25L).coerceIn(0L, 100L),
            verdict = json.optString("verdict", "A_VERIFIER"),
            summary = json.optString("summary", "Analyse complétée.")
        )
    }

    suspend fun evaluateDatingCompatibility(
        myProfile: DatingProfile,
        candidate: DatingProfile
    ): CompatibilityAssessment {
        val prompt = """
            Évalue la compatibilité pour une relation sérieuse / projet de mariage entre ces deux profils adultes DIASPORA RENCONTRES SÉRIEUSES :
            Profil A: ${myProfile.age} ans, ${myProfile.city} (${myProfile.country}), ${myProfile.profession}, Objectif: ${myProfile.relationshipGoal}, Langues: ${myProfile.languages.joinToString()}, Intérêts: ${myProfile.interests.joinToString()}, Bio: ${myProfile.bio}
            Profil B: ${candidate.age} ans, ${candidate.city} (${candidate.country}), ${candidate.profession}, Objectif: ${candidate.relationshipGoal}, Langues: ${candidate.languages.joinToString()}, Intérêts: ${candidate.interests.joinToString()}, Bio: ${candidate.bio}
        """.trimIndent()

        val jsonStr = runWithFallback(primaryCompatibilityModel, fallbackCompatibilityModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) {
            throw IllegalStateException("Réponse de compatibilité IA vide.")
        }
        val json = JSONObject(jsonStr)
        return CompatibilityAssessment(
            scorePercent = json.optLong("scorePercent", 75L).coerceIn(0L, 100L),
            highlights = json.optString("highlights", "Valeurs complémentaires."),
            advice = json.optString("advice", "Envoyez une présentation sincère et respectueuse.")
        )
    }
}
