package com.example.engine

import com.example.data.local.LabResultEntity
import java.util.UUID

object MedicalSafetyEngine {

    const val MANDATORY_DISCLAIMER =
        "AI explanations are informational only and are not a medical diagnosis. Please consult a qualified healthcare professional."

    data class ParsedRange(
        val low: Double?,
        val high: Double?,
        val raw: String
    )

    fun parseReferenceRange(raw: String): ParsedRange {
        val clean = raw.trim().replace(",", "")
        try {
            // Pattern: < 200 or <= 200
            val lessThan = Regex("""^<\s*=?\s*([\d.]+)""").find(clean)
            if (lessThan != null) {
                return ParsedRange(low = null, high = lessThan.groupValues[1].toDoubleOrNull(), raw = raw)
            }

            // Pattern: > 40 or >= 40
            val greaterThan = Regex("""^>\s*=?\s*([\d.]+)""").find(clean)
            if (greaterThan != null) {
                return ParsedRange(low = greaterThan.groupValues[1].toDoubleOrNull(), high = null, raw = raw)
            }

            // Pattern: 12 - 16 or 12–16 or 12 to 16
            val rangeRegex = Regex("""([\d.]+)\s*(?:-|–|to)\s*([\d.]+)""", RegexOption.IGNORE_CASE)
            val rangeMatch = rangeRegex.find(clean)
            if (rangeMatch != null) {
                val low = rangeMatch.groupValues[1].toDoubleOrNull()
                val high = rangeMatch.groupValues[2].toDoubleOrNull()
                return ParsedRange(low = low, high = high, raw = raw)
            }
        } catch (_: Exception) { }
        return ParsedRange(low = null, high = null, raw = raw)
    }

    /**
     * Code-computed flag evaluation (NEVER guessed by LLM).
     */
    fun computeFlag(numericValue: Double?, range: ParsedRange): String {
        if (numericValue == null) return "unknown"
        if (range.low != null && numericValue < range.low) return "low"
        if (range.high != null && numericValue > range.high) return "high"
        if (range.low != null || range.high != null) return "normal"
        return "unknown"
    }

    /**
     * Extracts standard lab tests if present in OCR text.
     */
    fun extractLabRowsFromText(documentId: String, ocrText: String): List<LabResultEntity> {
        val results = mutableListOf<LabResultEntity>()
        val lines = ocrText.lines()

        // Standard lab tests pattern definitions (Test name, Default Range, Unit)
        val knownTests = listOf(
            Triple("Hemoglobin", "12.0 - 16.0", "g/dL"),
            Triple("WBC", "4000 - 11000", "/mcL"),
            Triple("Platelets", "150000 - 450000", "/mcL"),
            Triple("RBC", "4.0 - 5.5", "mil/mcL"),
            Triple("Hematocrit", "36.0 - 48.0", "%"),
            Triple("Total Cholesterol", "< 200", "mg/dL"),
            Triple("LDL Cholesterol", "< 100", "mg/dL"),
            Triple("HDL Cholesterol", "> 40", "mg/dL"),
            Triple("Triglycerides", "< 150", "mg/dL"),
            Triple("Fasting Blood Sugar", "70 - 100", "mg/dL"),
            Triple("HbA1c", "< 5.7", "%"),
            Triple("Serum Creatinine", "0.6 - 1.2", "mg/dL"),
            Triple("Bilirubin", "0.2 - 1.2", "mg/dL"),
            Triple("ALT (SGPT)", "7 - 56", "U/L")
        )

        for ((testName, defaultRange, defaultUnit) in knownTests) {
            val line = lines.firstOrNull { it.contains(testName, ignoreCase = true) }
            if (line != null) {
                // Look for number in line
                val numbers = Regex("""[\d,]+(?:\.\d+)?""").findAll(line)
                    .map { it.value.replace(",", "") }
                    .toList()

                val numVal = numbers.firstOrNull { it.toDoubleOrNull() != null }?.toDoubleOrNull()
                val parsedRange = parseReferenceRange(defaultRange)
                val flag = computeFlag(numVal, parsedRange)

                results.add(
                    LabResultEntity(
                        id = UUID.randomUUID().toString(),
                        documentId = documentId,
                        test = testName,
                        value = numVal?.toString() ?: "Recorded",
                        numericValue = numVal,
                        unit = defaultUnit,
                        refLow = parsedRange.low,
                        refHigh = parsedRange.high,
                        refRaw = defaultRange,
                        flag = flag
                    )
                )
            }
        }
        return results
    }

    /**
     * Post-filter AI output to ensure compliance with medical safety rules.
     */
    fun filterAiSafety(aiOutput: String): String {
        var sanitized = aiOutput
        val forbidden = listOf(
            Regex("""you have ([a-zA-Z\s]+)""", RegexOption.IGNORE_CASE) to "the report indicates findings related to $1",
            Regex("""diagnos(?:is|ed) (?:as|with)""", RegexOption.IGNORE_CASE) to "evaluated for",
            Regex("""(?:stop|start|discontinue) (?:taking|your)""", RegexOption.IGNORE_CASE) to "discuss your medications with",
            Regex("""(?:increase|decrease) (?:your )?(?:dose|dosage)""", RegexOption.IGNORE_CASE) to "review your dose with"
        )

        for ((pattern, replacement) in forbidden) {
            sanitized = pattern.replace(sanitized, replacement)
        }

        if (!sanitized.contains("informational", ignoreCase = true) && !sanitized.contains("healthcare professional", ignoreCase = true)) {
            sanitized += "\n\n⚠️ Disclaimer: $MANDATORY_DISCLAIMER"
        }
        return sanitized
    }
}
