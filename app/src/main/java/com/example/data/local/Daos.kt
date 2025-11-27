package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    fun getDocumentFlow(id: String): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun getFavoriteDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE categoryId = :category ORDER BY createdAt DESC")
    fun getDocumentsByCategory(category: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE docType = :docType ORDER BY createdAt DESC")
    fun getDocumentsByType(docType: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE name LIKE '%' || :query || '%' OR ocrText LIKE '%' || :query || '%' OR userNotes LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun searchDocuments(query: String): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity)

    @Update
    suspend fun updateDocument(document: DocumentEntity)

    @Delete
    suspend fun deleteDocument(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()
}

@Dao
interface ReceiptDao {
    @Query("SELECT * FROM receipts ORDER BY receiptDate DESC, createdAt DESC")
    fun getAllReceipts(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE id = :id LIMIT 1")
    suspend fun getReceiptById(id: String): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE documentId = :documentId LIMIT 1")
    suspend fun getReceiptByDocumentId(documentId: String): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE documentId = :documentId LIMIT 1")
    fun getReceiptFlowByDocumentId(documentId: String): Flow<ReceiptEntity?>

    @Query("SELECT * FROM receipts WHERE receiptDate LIKE :monthPrefix || '%' ORDER BY receiptDate DESC")
    fun getReceiptsByMonth(monthPrefix: String): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE storeName LIKE '%' || :query || '%' OR itemsJson LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%'")
    fun searchReceipts(query: String): Flow<List<ReceiptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity)

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteReceiptById(id: String)

    @Query("DELETE FROM receipts WHERE documentId = :docId")
    suspend fun deleteReceiptByDocumentId(docId: String)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE documentId = :documentId LIMIT 1")
    suspend fun getBillByDocumentId(documentId: String): BillEntity?

    @Query("SELECT * FROM bills WHERE documentId = :documentId LIMIT 1")
    fun getBillFlowByDocumentId(documentId: String): Flow<BillEntity?>

    @Query("SELECT * FROM bills WHERE provider = :provider AND utilityType = :utilityType ORDER BY billingMonth ASC")
    fun getBillsByProviderAndType(provider: String, utilityType: String): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills ORDER BY billingMonth DESC")
    fun getAllBills(): Flow<List<BillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity)

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE documentId = :docId")
    suspend fun deleteBillByDocumentId(docId: String)
}

@Dao
interface LabResultDao {
    @Query("SELECT * FROM lab_results WHERE documentId = :documentId")
    fun getLabResultsByDocumentId(documentId: String): Flow<List<LabResultEntity>>

    @Query("SELECT * FROM lab_results WHERE documentId = :documentId")
    suspend fun getLabResultsDirect(documentId: String): List<LabResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLabResults(results: List<LabResultEntity>)

    @Query("DELETE FROM lab_results WHERE documentId = :documentId")
    suspend fun deleteLabResultsByDocumentId(documentId: String)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE documentId = :documentId ORDER BY createdAt ASC")
    fun getMessagesForDocument(documentId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE documentId = :documentId")
    suspend fun deleteMessagesForDocument(documentId: String)
}
