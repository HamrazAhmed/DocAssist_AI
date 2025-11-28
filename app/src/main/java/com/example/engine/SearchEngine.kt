package com.example.engine

import com.example.data.local.DocumentEntity
import com.example.data.local.ReceiptEntity
import java.util.Locale

data class ParsedSearchQuery(
    val textTokens: List<String>,
    val targetAmount: Double? = null,
    val amountOperator: AmountOp = AmountOp.APPROX, // APPROX, GREATER_THAN, LESS_THAN
    val targetMonth: String? = null, // e.g. "09" or "sep"
    val targetCategory: String? = null
)

enum class AmountOp {
    APPROX, GREATER_THAN, LESS_THAN
}

data class SearchResult(
    val document: DocumentEntity,
    val receipt: ReceiptEntity? = null,
    val matchSnippet: String,
    val score: Int
)

object SearchEngine {

    private val MONTH_MAP = mapOf(
        "jan" to "01", "january" to "01",
        "feb" to "02", "february" to "02",
        "mar" to "03", "march" to "03",
        "apr" to "04", "april" to "04",
        "may" to "05",
        "jun" to "06", "june" to "06",
        "jul" to "07", "july" to "07",
        "aug" to "08", "august" to "08",
        "sep" to "09", "september" to "09",
        "oct" to "10", "october" to "10",
        "nov" to "11", "november" to "11",
        "dec" to "12", "december" to "12"
    )

    fun parseQuery(rawQuery: String): ParsedSearchQuery {
        val trimmed = rawQuery.trim().lowercase(Locale.ROOT)
        val tokens = trimmed.split("\\s+".toRegex()).toMutableList()

        var targetAmount: Double? = null
        var amountOp = AmountOp.APPROX
        var targetMonth: String? = null
        var targetCategory: String? = null

        val iterator = tokens.iterator()
        while (iterator.hasNext()) {
            val token = iterator.next()

            // Check for month
            if (MONTH_MAP.containsKey(token)) {
                targetMonth = MONTH_MAP[token]
                iterator.remove()
                continue
            }

            // Check for category
            val matchedCat = ReceiptEngine.DEFAULT_CATEGORIES.firstOrNull { cat ->
                cat.equals(token, ignoreCase = true) ||
                (cat.equals("Grocery", ignoreCase = true) && (token == "groceries" || token == "grocery")) ||
                (cat.length >= 4 && token.startsWith(cat.lowercase().take(4)))
            }
            if (matchedCat != null) {
                targetCategory = matchedCat
                iterator.remove()
                continue
            }

            // Check for amount operator like >5000, <2000, rs5000
            val cleanAmount = token.replace("rs.", "").replace("rs", "").replace("pkr", "").replace(",", "")
            if (cleanAmount.startsWith(">") || cleanAmount.startsWith("above") || cleanAmount.startsWith("over")) {
                val num = cleanAmount.removePrefix(">").removePrefix("above").removePrefix("over").toDoubleOrNull()
                if (num != null) {
                    targetAmount = num
                    amountOp = AmountOp.GREATER_THAN
                    iterator.remove()
                    continue
                }
            } else if (cleanAmount.startsWith("<") || cleanAmount.startsWith("under") || cleanAmount.startsWith("below")) {
                val num = cleanAmount.removePrefix("<").removePrefix("under").removePrefix("below").toDoubleOrNull()
                if (num != null) {
                    targetAmount = num
                    amountOp = AmountOp.LESS_THAN
                    iterator.remove()
                    continue
                }
            } else {
                val num = cleanAmount.toDoubleOrNull()
                if (num != null && num > 10) { // plausible amount
                    targetAmount = num
                    amountOp = AmountOp.APPROX
                    iterator.remove()
                    continue
                }
            }
        }

        return ParsedSearchQuery(
            textTokens = tokens,
            targetAmount = targetAmount,
            amountOperator = amountOp,
            targetMonth = targetMonth,
            targetCategory = targetCategory
        )
    }

    fun search(
        documents: List<DocumentEntity>,
        receipts: List<ReceiptEntity>,
        query: String
    ): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val parsed = parseQuery(query)
        val results = mutableListOf<SearchResult>()

        val receiptMap = receipts.associateBy { it.documentId }

        for (doc in documents) {
            val receipt = receiptMap[doc.id]
            var score = 0
            var matchedSnippet = ""

            val searchableText = buildString {
                append(doc.name).append(" ")
                append(doc.categoryId).append(" ")
                append(doc.docType).append(" ")
                append(doc.userNotes).append(" ")
                append(doc.tags).append(" ")
                append(doc.ocrText).append(" ")
                if (receipt != null) {
                    append(receipt.storeName).append(" ")
                    append(receipt.categoryId).append(" ")
                    append(receipt.itemsJson).append(" ")
                    append(receipt.notes)
                }
            }.lowercase(Locale.ROOT)

            // Token matching
            var allTokensMatch = true
            for (token in parsed.textTokens) {
                if (searchableText.contains(token)) {
                    score += 5
                    if (doc.name.contains(token, ignoreCase = true)) score += 10
                    if (receipt != null && receipt.storeName.contains(token, ignoreCase = true)) score += 10
                    if (receipt != null && receipt.itemsJson.contains(token, ignoreCase = true)) score += 8

                    if (matchedSnippet.isEmpty()) {
                        val idx = searchableText.indexOf(token)
                        val start = (idx - 25).coerceAtLeast(0)
                        val end = (idx + token.length + 35).coerceAtMost(searchableText.length)
                        matchedSnippet = "…" + searchableText.substring(start, end).replace("\n", " ") + "…"
                    }
                } else {
                    allTokensMatch = false
                }
            }

            if (parsed.textTokens.isNotEmpty() && !allTokensMatch) {
                continue
            }

            // Month matching
            if (parsed.targetMonth != null) {
                val hasMonth = doc.name.contains(parsed.targetMonth) ||
                        doc.ocrText.contains(parsed.targetMonth) ||
                        (receipt != null && receipt.receiptDate.contains("-${parsed.targetMonth}-"))
                if (hasMonth) score += 8 else continue
            }

            // Category matching
            if (parsed.targetCategory != null) {
                val catMatches = doc.categoryId.equals(parsed.targetCategory, ignoreCase = true) ||
                        (receipt != null && receipt.categoryId.equals(parsed.targetCategory, ignoreCase = true))
                if (catMatches) score += 8 else continue
            }

            // Amount matching
            if (parsed.targetAmount != null) {
                val docAmount = receipt?.total ?: extractAmountFromDoc(doc)
                if (docAmount != null) {
                    val matchesAmount = when (parsed.amountOperator) {
                        AmountOp.GREATER_THAN -> docAmount >= parsed.targetAmount
                        AmountOp.LESS_THAN -> docAmount <= parsed.targetAmount
                        AmountOp.APPROX -> kotlin.math.abs(docAmount - parsed.targetAmount) <= (parsed.targetAmount * 0.25) // Within 25%
                    }
                    if (matchesAmount) score += 12 else continue
                }
            }

            if (score > 0) {
                if (matchedSnippet.isEmpty()) {
                    matchedSnippet = doc.ocrText.take(60).replace("\n", " ") + "…"
                }
                results.add(SearchResult(doc, receipt, matchedSnippet, score))
            }
        }

        return results.sortedByDescending { it.score }
    }

    private fun extractAmountFromDoc(doc: DocumentEntity): Double? {
        val regex = Regex("""(?:Rs\.?|PKR|\$)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        val match = regex.find(doc.ocrText)
        return match?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
    }
}
