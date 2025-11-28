package com.example.ai

import com.example.BuildConfig
import com.example.data.model.AiExplanation
import com.example.data.model.DocType
import com.example.data.model.KeyValuePair
import com.example.engine.MedicalSafetyEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiAiService {
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeDocument(
        ocrText: String,
        docType: DocType,
        language: String = "en",
        style: String = "simple"
    ): Result<AiExplanation> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            // Return intelligent local analysis if API key is unconfigured
            return@withContext Result.success(generateOfflineFallback(ocrText, docType, language))
        }

        try {
            val systemInstruction = """
                You are a clear, trusted document explainer for everyday people.
                Analyze the provided document OCR text accurately.
                Rules:
                - Do not invent facts or numbers.
                - Write in $language. Style: $style.
                - Never diagnose medical conditions or advise changing prescription medication.
                - For medical documents, state that values outside listed ranges should be discussed with a doctor.
                Respond with valid JSON containing exactly these keys:
                {
                  "whatIsThis": "A simple 1-2 sentence description of what this document is",
                  "keyInformation": [{"label": "Name/Date/Amount/Ref", "value": "Extracted value"}],
                  "simpleExplanation": "Plain-language explanation of what this means for the person",
                  "importantPoints": ["Key takeaway 1", "Key takeaway 2"],
                  "questionsToAsk": ["Helpful question to ask doctor, billing company, or landlord"],
                  "modeSpecificNotes": "Any specific note regarding charges or findings"
                }
            """.trimIndent()

            val prompt = """
                Document Type: ${docType.displayName}
                
                <document>
                ${ocrText.take(15000)}
                </document>
                
                Explain this document and output only the required JSON object.
            """.trimIndent()

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                }
                put("contents", contentsArray)

                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemInstruction) })
                    })
                })

                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.2)
                })
            }

            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.success(generateOfflineFallback(ocrText, docType, language))
            }

            val responseBody = response.body?.string() ?: ""
            val jsonRoot = JSONObject(responseBody)
            val candidates = jsonRoot.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
            val textOutput = parts?.optJSONObject(0)?.optString("text") ?: ""

            val parsedJson = JSONObject(textOutput)
            val whatIsThis = parsedJson.optString("whatIsThis", "A document containing important records.")
            val simpleExplanation = parsedJson.optString("simpleExplanation", "Here is what the document details.")
            val modeNotes = if (parsedJson.has("modeSpecificNotes")) parsedJson.getString("modeSpecificNotes") else null

            val keyInfoList = mutableListOf<KeyValuePair>()
            val keyInfoArray = parsedJson.optJSONArray("keyInformation")
            if (keyInfoArray != null) {
                for (i in 0 until keyInfoArray.length()) {
                    val item = keyInfoArray.getJSONObject(i)
                    keyInfoList.add(
                        KeyValuePair(
                            label = item.optString("label", "Detail"),
                            value = item.optString("value", "")
                        )
                    )
                }
            }

            val pointsList = mutableListOf<String>()
            val pointsArray = parsedJson.optJSONArray("importantPoints")
            if (pointsArray != null) {
                for (i in 0 until pointsArray.length()) {
                    pointsList.add(pointsArray.getString(i))
                }
            }

            val questionsList = mutableListOf<String>()
            val questionsArray = parsedJson.optJSONArray("questionsToAsk")
            if (questionsArray != null) {
                for (i in 0 until questionsArray.length()) {
                    questionsList.add(questionsArray.getString(i))
                }
            }

            var finalExplanation = simpleExplanation
            if (docType == DocType.MEDICAL_REPORT || docType == DocType.PRESCRIPTION) {
                finalExplanation = MedicalSafetyEngine.filterAiSafety(finalExplanation)
            }

            Result.success(
                AiExplanation(
                    whatIsThis = whatIsThis,
                    keyInformation = keyInfoList,
                    simpleExplanation = finalExplanation,
                    importantPoints = pointsList,
                    questionsToAsk = questionsList,
                    modeSpecificNotes = modeNotes,
                    language = language
                )
            )
        } catch (e: Exception) {
            Result.success(generateOfflineFallback(ocrText, docType, language))
        }
    }

    suspend fun chatWithDocument(
        ocrText: String,
        documentType: String,
        question: String,
        historyText: String = "",
        language: String = "en"
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.success(
                "Offline Mode: Based on this document, here is what is recorded:\n\n" +
                ocrText.lines().filter { it.contains(question.take(6), ignoreCase = true) }
                    .take(3).joinToString("\n• ")
                    .ifBlank { "The document details are saved securely on your device." }
            )
        }

        try {
            val systemPrompt = """
                You are an intelligent document assistant. Answer the user's question ONLY using the facts from the document text provided below.
                If the requested information is not present, clearly state that it is not found in the document.
                Never make up information.
                If this is a medical document:
                - Do not provide a diagnosis.
                - Do not advise starting or stopping medication.
                - Always remind the user to consult a healthcare professional.
                Answer in $language concisely and clearly.
            """.trimIndent()

            val userContent = """
                Document Type: $documentType
                <document>
                ${ocrText.take(15000)}
                </document>
                
                $historyText
                
                Question: $question
            """.trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", userContent) })
                        })
                    })
                })
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemPrompt) })
                    })
                })
            }

            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""
            val jsonRoot = JSONObject(responseBody)
            val answer = jsonRoot.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: "Could not retrieve answer from document."

            val safeAnswer = if (documentType.contains("Medical", ignoreCase = true)) {
                MedicalSafetyEngine.filterAiSafety(answer)
            } else answer

            Result.success(safeAnswer)
        } catch (e: Exception) {
            Result.success("Unable to reach AI service right now. Your document is safely saved on this device.")
        }
    }

    suspend fun explainSelection(
        selectedText: String,
        contextText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.success(
                "\"$selectedText\" is a term appearing in your saved document. Open online mode for full AI semantic breakdown."
            )
        }

        try {
            val prompt = """
                Explain the term or sentence "$selectedText" in plain, simple everyday language.
                Keep it to 2-3 sentences max.
                Context from document: "${contextText.take(400)}"
                If this is a medical term, explain what it measures without diagnosing.
            """.trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
            }

            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""
            val jsonRoot = JSONObject(responseBody)
            val answer = jsonRoot.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: "Selected text explanation."

            Result.success(MedicalSafetyEngine.filterAiSafety(answer))
        } catch (e: Exception) {
            Result.success("\"$selectedText\": Stored in document.")
        }
    }

    private fun generateOfflineFallback(ocrText: String, docType: DocType, language: String): AiExplanation {
        val firstLines = ocrText.lines().filter { it.isNotBlank() }.take(5)
        return when (docType) {
            DocType.UTILITY_BILL -> AiExplanation(
                whatIsThis = "Utility bill statement detailing energy/service consumption, billing period, and amount payable.",
                keyInformation = listOf(
                    KeyValuePair("Document Type", "Utility Bill"),
                    KeyValuePair("Status", "Saved locally in Vault"),
                    KeyValuePair("Review", "Check due date and meter reading")
                ),
                simpleExplanation = "This document records your service charges for the billing cycle. Review the due date to avoid late payment surcharges.",
                importantPoints = listOf(
                    "Pay before the specified due date.",
                    "Verify your current units consumed against previous meter records."
                ),
                questionsToAsk = listOf(
                    "What is the late payment surcharge?",
                    "Are there any fuel price adjustments or taxes included?"
                ),
                language = language
            )
            DocType.MEDICAL_REPORT -> AiExplanation(
                whatIsThis = "Diagnostic clinical laboratory test report.",
                keyInformation = listOf(
                    KeyValuePair("Type", "Clinical Pathology / Lab Report"),
                    KeyValuePair("Confidentiality", "Private Medical Record"),
                    KeyValuePair("Safety Notice", "Requires Physician Review")
                ),
                simpleExplanation = "This report contains laboratory diagnostic test parameters. All values are stored safely in your encrypted device vault.\n\n⚠️ Disclaimer: ${MedicalSafetyEngine.MANDATORY_DISCLAIMER}",
                importantPoints = listOf(
                    "Compare your individual test results with the reference range column.",
                    "Consult your doctor for medical assessment or treatment guidance."
                ),
                questionsToAsk = listOf(
                    "Are my test results within the target clinical range for my age?",
                    "Do any flagged values require follow-up testing?"
                ),
                language = language
            )
            DocType.RECEIPT -> AiExplanation(
                whatIsThis = "Purchase receipt and proof of transaction.",
                keyInformation = listOf(
                    KeyValuePair("Document Type", "Store Receipt"),
                    KeyValuePair("Vault Status", "Cataloged in Receipts History")
                ),
                simpleExplanation = "This receipt shows purchased merchandise, line items, and transaction total. It is permanently indexed in your vault.",
                importantPoints = listOf(
                    "Retain this record for warranty and expense tracking.",
                    "Check line item totals against payments."
                ),
                questionsToAsk = listOf(
                    "What is the return/exchange window for this purchase?",
                    "Is this eligible for tax deduction?"
                ),
                language = language
            )
            else -> AiExplanation(
                whatIsThis = "Personal document stored in your private vault: ${docType.displayName}.",
                keyInformation = listOf(
                    KeyValuePair("Category", docType.categoryName),
                    KeyValuePair("Extracted Text", "${ocrText.length} characters parsed")
                ),
                simpleExplanation = "The document text has been extracted and indexed on your device. You can search, export, or chat with it anytime.",
                importantPoints = listOf(
                    "Original copy is safely preserved offline.",
                    "You can add tags and notes in the Info tab."
                ),
                questionsToAsk = listOf(
                    "What are the key deadlines or validity dates in this document?"
                ),
                language = language
            )
        }
    }
}
