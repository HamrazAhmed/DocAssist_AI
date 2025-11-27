package com.example.data.model

enum class DocType(val displayName: String, val categoryName: String) {
    UTILITY_BILL("Utility Bill", "Bills"),
    MEDICAL_REPORT("Medical Report", "Medical"),
    RECEIPT("Receipt", "Receipts"),
    INVOICE("Invoice", "Financial"),
    PRESCRIPTION("Prescription", "Medical"),
    BANK("Bank Statement", "Financial"),
    GOVERNMENT("Government Document", "Government"),
    CONTRACT("Contract / Agreement", "Legal"),
    FORM("Form / Application", "General"),
    CERTIFICATE("Certificate", "Education"),
    EDUCATION("Educational Document", "Education"),
    OTHER("Other Document", "General");

    companion object {
        fun fromString(value: String): DocType {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: OTHER
        }
    }
}

enum class ConfidenceLevel {
    HIGH, MEDIUM, LOW
}

enum class ProcessingStatus {
    SAVED, OCR_PENDING, OCR_DONE, AI_PENDING, EXPLAINED, OCR_FAILED, AI_FAILED
}

enum class SyncStatus {
    LOCAL_ONLY, PENDING, SYNCING, SYNCED, FAILED, CONFLICT
}

data class KeyValuePair(
    val label: String,
    val value: String
)

data class AiExplanation(
    val whatIsThis: String,
    val keyInformation: List<KeyValuePair>,
    val simpleExplanation: String,
    val importantPoints: List<String>,
    val questionsToAsk: List<String>,
    val modeSpecificNotes: String? = null,
    val language: String = "en"
)

data class ReceiptItem(
    val name: String,
    val qty: Double = 1.0,
    val unitPrice: Double? = null,
    val price: Double
)
