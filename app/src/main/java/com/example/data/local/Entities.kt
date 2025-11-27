package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ConfidenceLevel
import com.example.data.model.DocType
import com.example.data.model.ProcessingStatus
import com.example.data.model.SyncStatus

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val docType: String = DocType.OTHER.name,
    val categoryId: String = "General",
    val classificationConfidence: String = ConfidenceLevel.HIGH.name,
    val pageCount: Int = 1,
    val imagePath: String = "",
    val ocrText: String = "",
    val ocrConfidence: Float = 0.9f,
    val extractedFieldsJson: String = "{}",
    val aiExplanationJson: String? = null,
    val userNotes: String = "",
    val tags: String = "", // Comma-separated
    val isFavorite: Boolean = false,
    val isSensitive: Boolean = false,
    val processingStatus: String = ProcessingStatus.SAVED.name,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.name,
    val localVersion: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val storeName: String,
    val receiptDate: String, // yyyy-MM-dd
    val total: Double,
    val tax: Double = 0.0,
    val currency: String = "PKR",
    val receiptNumber: String = "",
    val paymentMethod: String = "Cash",
    val categoryId: String = "Grocery",
    val itemsJson: String = "[]",
    val totalVerified: Boolean = true,
    val userEdited: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val utilityType: String = "electricity", // electricity, gas, water, internet, mobile, other
    val provider: String = "",
    val billingMonth: String = "", // yyyy-MM
    val amount: Double = 0.0,
    val dueDate: String = "",
    val previousAmount: Double = 0.0,
    val unitsConsumed: Double = 0.0,
    val meterPrevious: Double = 0.0,
    val meterCurrent: Double = 0.0,
    val taxes: Double = 0.0,
    val previousBalance: Double = 0.0,
    val adjustments: Double = 0.0,
    val tariff: String = ""
)

@Entity(tableName = "lab_results")
data class LabResultEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val test: String,
    val value: String,
    val numericValue: Double? = null,
    val unit: String? = null,
    val refLow: Double? = null,
    val refHigh: Double? = null,
    val refRaw: String? = null,
    val flag: String = "normal" // normal, low, high, unknown - COMPUTED IN CODE
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val role: String, // user, assistant
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)
