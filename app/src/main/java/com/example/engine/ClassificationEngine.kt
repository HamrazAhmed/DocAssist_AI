package com.example.engine

import com.example.data.model.ConfidenceLevel
import com.example.data.model.DocType
import java.util.Locale

data class ClassificationResult(
    val docType: DocType,
    val category: String,
    val confidence: ConfidenceLevel,
    val detectedTitle: String,
    val extractedFields: Map<String, String>
)

object ClassificationEngine {

    fun classifyAndExtract(ocrText: String): ClassificationResult {
        val lower = ocrText.lowercase(Locale.ROOT)
        val lines = ocrText.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Heuristic scoring based on weighted signals
        var billScore = 0
        var medicalScore = 0
        var receiptScore = 0
        var bankScore = 0
        var contractScore = 0
        var govScore = 0
        var prescriptionScore = 0

        // Bill signals
        if (lower.contains("kwh") || lower.contains("meter reading") || lower.contains("units consumed")) billScore += 6
        if (lower.contains("due date") || lower.contains("bill month") || lower.contains("tariff")) billScore += 4
        if (lower.contains("electricity") || lower.contains("k-electric") || lower.contains("wapda") ||
            lower.contains("iesco") || lower.contains("lesco") || lower.contains("sngpl") || lower.contains("ssgc") ||
            lower.contains("water board") || lower.contains("ptcl") || lower.contains("nayatel")) billScore += 5

        // Medical signals
        if (lower.contains("hemoglobin") || lower.contains("wbc") || lower.contains("platelets") || lower.contains("reference range")) medicalScore += 6
        if (lower.contains("specimen") || lower.contains("pathology") || lower.contains("laboratory") || lower.contains("serum") || lower.contains("mg/dl")) medicalScore += 5
        if (lower.contains("patient name") || lower.contains("doctor") || lower.contains("clinical report")) medicalScore += 4

        // Prescription signals
        if (lower.contains("rx") || lower.contains("tablet") || lower.contains("capsule") || lower.contains("dosage") || lower.contains("syrup")) prescriptionScore += 5

        // Receipt signals
        if (lower.contains("qty") && lower.contains("total")) receiptScore += 5
        if (lower.contains("cashier") || lower.contains("pos") || lower.contains("subtotal") || lower.contains("gst") || lower.contains("tax invoice")) receiptScore += 4
        if (lower.contains("change due") || lower.contains("items count") || lower.contains("receipt #")) receiptScore += 4

        // Bank signals
        if (lower.contains("iban") || lower.contains("account number") || lower.contains("opening balance") || lower.contains("credit") && lower.contains("debit")) bankScore += 6

        // Contract signals
        if (lower.contains("agreement") || lower.contains("herein") || lower.contains("witnesseth") || lower.contains("terms and conditions")) contractScore += 6

        // Government signals
        if (lower.contains("cnic") || lower.contains("nadra") || lower.contains("government of") || lower.contains("national identity") || lower.contains("passport")) govScore += 6

        // Pick highest score
        val scores = listOf(
            DocType.UTILITY_BILL to billScore,
            DocType.MEDICAL_REPORT to medicalScore,
            DocType.RECEIPT to receiptScore,
            DocType.PRESCRIPTION to prescriptionScore,
            DocType.BANK to bankScore,
            DocType.CONTRACT to contractScore,
            DocType.GOVERNMENT to govScore
        ).sortedByDescending { it.second }

        val top = scores.first()
        val docType: DocType
        val confidence: ConfidenceLevel

        if (top.second >= 8) {
            docType = top.first
            confidence = ConfidenceLevel.HIGH
        } else if (top.second >= 4) {
            docType = top.first
            confidence = ConfidenceLevel.MEDIUM
        } else {
            docType = DocType.OTHER
            confidence = ConfidenceLevel.LOW
        }

        // Field extraction via regex
        val fields = mutableMapOf<String, String>()

        // Extract amount
        val amountRegex = Regex("""(?:Rs\.?|PKR|\$)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        val amountMatch = amountRegex.find(ocrText)
        if (amountMatch != null) {
            fields["Amount"] = amountMatch.groupValues[1].replace(",", "")
        } else {
            val totalRegex = Regex("""(?:Total|Amount Due|Payable)[:\s]*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
            val totalMatch = totalRegex.find(ocrText)
            if (totalMatch != null) {
                fields["Amount"] = totalMatch.groupValues[1].replace(",", "")
            }
        }

        // Extract date
        val dateRegex = Regex("""(\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b|\b\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{4}\b)""", RegexOption.IGNORE_CASE)
        val dateMatch = dateRegex.find(ocrText)
        if (dateMatch != null) {
            fields["Date"] = dateMatch.groupValues[1]
        }

        // Detect plausible title
        val firstMeaningfulLine = lines.firstOrNull { it.length in 3..40 && !it.contains(Regex("""^\d+$""")) } ?: docType.displayName
        val detectedTitle = when (docType) {
            DocType.UTILITY_BILL -> {
                val provider = when {
                    lower.contains("k-electric") -> "K-Electric Bill"
                    lower.contains("wapda") -> "WAPDA Bill"
                    lower.contains("iesco") -> "IESCO Electricity Bill"
                    lower.contains("lesco") -> "LESCO Electricity Bill"
                    lower.contains("sngpl") -> "SNGPL Gas Bill"
                    lower.contains("ssgc") -> "SSGC Gas Bill"
                    lower.contains("ptcl") -> "PTCL Internet Bill"
                    else -> "Utility Bill"
                }
                provider
            }
            DocType.RECEIPT -> {
                val store = lines.take(3).firstOrNull { it.length in 3..30 } ?: "Store"
                "$store Receipt"
            }
            DocType.MEDICAL_REPORT -> {
                if (lower.contains("blood")) "Blood Test Report"
                else if (lower.contains("lipid")) "Lipid Profile Report"
                else if (lower.contains("urine")) "Urine Analysis Report"
                else "Medical Lab Report"
            }
            else -> firstMeaningfulLine
        }

        return ClassificationResult(
            docType = docType,
            category = docType.categoryName,
            confidence = confidence,
            detectedTitle = detectedTitle,
            extractedFields = fields
        )
    }
}
