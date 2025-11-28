package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.example.engine.GoogleDriveSyncManager
import kotlinx.coroutines.flow.first
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import com.example.ai.GeminiAiService
import com.example.data.local.AppDatabase
import com.example.data.local.BillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.LabResultEntity
import com.example.data.local.ReceiptEntity
import com.example.data.model.DocType
import com.example.data.model.ProcessingStatus
import com.example.data.model.SyncStatus
import com.example.engine.BillAnalysisEngine
import com.example.engine.ClassificationEngine
import com.example.engine.MedicalSafetyEngine
import com.example.engine.OcrEngine
import com.example.engine.OcrResult
import com.example.engine.ReceiptEngine
import com.example.engine.SecurityManager
import com.example.engine.SyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class VaultRepository(private val context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val docDao = db.documentDao()
    private val receiptDao = db.receiptDao()
    private val billDao = db.billDao()
    private val labDao = db.labResultDao()
    private val chatDao = db.chatMessageDao()

    val securityManager = SecurityManager(context)
    val syncManager = SyncManager(context)

    val allDocuments: Flow<List<DocumentEntity>> = docDao.getAllDocuments()
    val allReceipts: Flow<List<ReceiptEntity>> = receiptDao.getAllReceipts()

    fun getDocumentFlow(id: String): Flow<DocumentEntity?> = docDao.getDocumentFlow(id)
    suspend fun getDocumentById(id: String): DocumentEntity? = docDao.getDocumentById(id)

    fun getReceiptFlow(docId: String): Flow<ReceiptEntity?> = receiptDao.getReceiptFlowByDocumentId(docId)
    suspend fun getReceiptByDocId(docId: String): ReceiptEntity? = receiptDao.getReceiptByDocumentId(docId)

    fun getBillFlow(docId: String): Flow<BillEntity?> = billDao.getBillFlowByDocumentId(docId)
    suspend fun getBillByDocId(docId: String): BillEntity? = billDao.getBillByDocumentId(docId)

    fun getBillsByProvider(provider: String, type: String): Flow<List<BillEntity>> =
        billDao.getBillsByProviderAndType(provider, type)

    fun getLabResults(docId: String): Flow<List<LabResultEntity>> = labDao.getLabResultsByDocumentId(docId)

    fun getChatMessages(docId: String): Flow<List<ChatMessageEntity>> = chatDao.getMessagesForDocument(docId)

    suspend fun saveImageToInternalStorage(bitmap: Bitmap, filename: String): String = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        file.absolutePath
    }

    /**
     * Complete write-ahead Document Ingestion & Processing Pipeline
     */
    suspend fun processAndSaveDocument(
        name: String,
        bitmap: Bitmap?,
        forcedDocType: DocType? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val docId = UUID.randomUUID().toString()
        val imagePath = if (bitmap != null) {
            saveImageToInternalStorage(bitmap, "doc_$docId.jpg")
        } else ""

        // 1. Initial write-ahead save
        var doc = DocumentEntity(
            id = docId,
            name = name,
            docType = (forcedDocType ?: DocType.OTHER).name,
            categoryId = (forcedDocType ?: DocType.OTHER).categoryName,
            imagePath = imagePath,
            processingStatus = ProcessingStatus.SAVED.name,
            syncStatus = if (syncManager.isGoogleConnected) SyncStatus.PENDING.name else SyncStatus.LOCAL_ONLY.name
        )
        docDao.insertDocument(doc)

        // 2. OCR Step
        val ocrResult = if (bitmap != null) {
            OcrEngine.recognizeFromBitmap(bitmap)
        } else {
            OcrResult(fullText = name, confidence = 1.0f, wordCount = 1, lines = listOf(name), success = true)
        }

        // 3. Classification Step
        val classification = ClassificationEngine.classifyAndExtract(ocrResult.fullText)
        val finalType = forcedDocType ?: classification.docType
        val finalTitle = if (name.isBlank() || name == "New Scan" || name == "Imported Document") {
            classification.detectedTitle
        } else name

        doc = doc.copy(
            name = finalTitle,
            docType = finalType.name,
            categoryId = finalType.categoryName,
            classificationConfidence = classification.confidence.name,
            ocrText = ocrResult.fullText,
            ocrConfidence = ocrResult.confidence,
            isSensitive = (finalType == DocType.MEDICAL_REPORT || finalType == DocType.PRESCRIPTION || finalType == DocType.GOVERNMENT),
            processingStatus = ProcessingStatus.OCR_DONE.name
        )
        docDao.updateDocument(doc)

        // 4. Mode-specific record derivation
        when (finalType) {
            DocType.UTILITY_BILL -> {
                val bill = BillAnalysisEngine.parseBillFromOcr(docId, ocrResult.fullText)
                billDao.insertBill(bill)
            }
            DocType.RECEIPT -> {
                val receipt = ReceiptEngine.extractReceiptFromOcr(docId, ocrResult.fullText)
                receiptDao.insertReceipt(receipt)
            }
            DocType.MEDICAL_REPORT -> {
                val labRows = MedicalSafetyEngine.extractLabRowsFromText(docId, ocrResult.fullText)
                if (labRows.isNotEmpty()) {
                    labDao.insertLabResults(labRows)
                }
            }
            else -> {}
        }

        // 5. AI Analysis Step
        val aiResult = GeminiAiService.analyzeDocument(ocrResult.fullText, finalType)
        if (aiResult.isSuccess) {
            val aiExplanation = aiResult.getOrNull()
            if (aiExplanation != null) {
                val json = JSONObject().apply {
                    put("whatIsThis", aiExplanation.whatIsThis)
                    put("simpleExplanation", aiExplanation.simpleExplanation)
                    val keyInfoArr = JSONArray()
                    aiExplanation.keyInformation.forEach {
                        keyInfoArr.put(JSONObject().apply {
                            put("label", it.label)
                            put("value", it.value)
                        })
                    }
                    put("keyInformation", keyInfoArr)
                    val pointsArr = JSONArray()
                    aiExplanation.importantPoints.forEach { pointsArr.put(it) }
                    put("importantPoints", pointsArr)
                    val qArr = JSONArray()
                    aiExplanation.questionsToAsk.forEach { qArr.put(it) }
                    put("questionsToAsk", qArr)
                    if (aiExplanation.modeSpecificNotes != null) {
                        put("modeSpecificNotes", aiExplanation.modeSpecificNotes)
                    }
                }

                doc = doc.copy(
                    aiExplanationJson = json.toString(),
                    processingStatus = ProcessingStatus.EXPLAINED.name
                )
                docDao.updateDocument(doc)
            }
        } else {
            doc = doc.copy(processingStatus = ProcessingStatus.AI_PENDING.name)
            docDao.updateDocument(doc)
        }

        doc
    }

    suspend fun updateDocumentNotes(docId: String, notes: String, tags: String, category: String) = withContext(Dispatchers.IO) {
        val doc = docDao.getDocumentById(docId) ?: return@withContext
        docDao.updateDocument(doc.copy(userNotes = notes, tags = tags, categoryId = category, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun toggleFavorite(docId: String) = withContext(Dispatchers.IO) {
        val doc = docDao.getDocumentById(docId) ?: return@withContext
        docDao.updateDocument(doc.copy(isFavorite = !doc.isFavorite))
    }

    suspend fun deleteDocument(docId: String) = withContext(Dispatchers.IO) {
        docDao.deleteDocumentById(docId)
        receiptDao.deleteReceiptByDocumentId(docId)
        billDao.deleteBillByDocumentId(docId)
        labDao.deleteLabResultsByDocumentId(docId)
        chatDao.deleteMessagesForDocument(docId)
    }

    suspend fun saveReceipt(receipt: ReceiptEntity) = withContext(Dispatchers.IO) {
        receiptDao.insertReceipt(receipt)
        val doc = docDao.getDocumentById(receipt.documentId)
        if (doc != null) {
            docDao.updateDocument(doc.copy(modifiedAt = System.currentTimeMillis()))
        }
    }

    suspend fun sendChatMessage(docId: String, question: String, docType: String, ocrText: String) = withContext(Dispatchers.IO) {
        // 1. Save user message
        val userMsg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            documentId = docId,
            role = "user",
            text = question
        )
        chatDao.insertMessage(userMsg)

        // 2. Query Gemini
        val result = GeminiAiService.chatWithDocument(ocrText, docType, question)
        val reply = result.getOrDefault("I couldn't find an answer in this document.")

        // 3. Save assistant response
        val assistantMsg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            documentId = docId,
            role = "assistant",
            text = reply
        )
        chatDao.insertMessage(assistantMsg)
    }

    /**
     * Seeds initial realistic sample documents on first run so the vault is lively and demonstrates
     * Bill Mode, Medical Mode, and Receipts immediately.
     */
    suspend fun seedInitialDataIfEmpty() = withContext(Dispatchers.IO) {
        val existing = docDao.getDocumentById("seed_bill_1")
        if (existing != null) return@withContext

        // 1. Electricity Bill
        val billDocId = "seed_bill_1"
        val billOcr = """
            K-ELECTRIC LIMITED
            BILL OF ELECTRICITY CONSUMPTION
            Account No: 040001849204
            Billing Month: September 2026
            Consumer Name: Muhammad Salman
            Tariff: A-1a Residential
            Previous Reading: 12,450 kWh
            Current Reading: 12,830 kWh
            Units Consumed: 380 kWh
            Cost of Electricity: Rs. 14,200
            Fuel Charges Adjustment: Rs. 1,450
            Electricity Duty & Taxes: Rs. 2,800
            Total Amount Due: Rs. 18,450
            Due Date: 15 October 2026
            Payable After Due Date: Rs. 19,800
            Previous Bill Amount: Rs. 14,200
        """.trimIndent()

        val billExplanation = JSONObject().apply {
            put("whatIsThis", "Official electricity utility bill issued by K-Electric for residential consumption in September 2026.")
            put("simpleExplanation", "Your electricity bill for this month is Rs. 18,450, due on 15 Oct 2026. This is Rs. 4,250 higher than last month due to higher summer unit consumption and seasonal fuel adjustment.")
            val keyInfoArr = JSONArray().apply {
                put(JSONObject().apply { put("label", "Provider"); put("value", "K-Electric") })
                put(JSONObject().apply { put("label", "Amount Due"); put("value", "Rs. 18,450") })
                put(JSONObject().apply { put("label", "Due Date"); put("value", "15 Oct 2026") })
                put(JSONObject().apply { put("label", "Units"); put("value", "380 kWh") })
                put(JSONObject().apply { put("label", "Previous Amount"); put("value", "Rs. 14,200") })
            }
            put("keyInformation", keyInfoArr)
            put("importantPoints", JSONArray().apply {
                put("Paying after 15 Oct will incur a late fee of Rs. 1,350 (Total: Rs. 19,800).")
                put("Units consumed increased from 290 kWh to 380 kWh (+90 units).")
            })
            put("questionsToAsk", JSONArray().apply {
                put("Can I set up auto-debit with my bank before the 15th?")
                put("What is the current slab rate for consumption exceeding 300 units?")
            })
            put("modeSpecificNotes", "Noticeable +30% consumption spike compared to August.")
        }

        docDao.insertDocument(
            DocumentEntity(
                id = billDocId,
                name = "Electricity Bill - September 2026",
                docType = DocType.UTILITY_BILL.name,
                categoryId = "Bills",
                ocrText = billOcr,
                ocrConfidence = 0.98f,
                aiExplanationJson = billExplanation.toString(),
                processingStatus = ProcessingStatus.EXPLAINED.name,
                syncStatus = SyncStatus.SYNCED.name,
                createdAt = System.currentTimeMillis() - 86400000L * 2
            )
        )

        billDao.insertBill(
            BillEntity(
                id = UUID.randomUUID().toString(),
                documentId = billDocId,
                utilityType = "electricity",
                provider = "K-Electric",
                billingMonth = "2026-09",
                amount = 18450.0,
                dueDate = "15 Oct 2026",
                previousAmount = 14200.0,
                unitsConsumed = 380.0,
                meterPrevious = 12450.0,
                meterCurrent = 12830.0,
                taxes = 2800.0,
                previousBalance = 0.0,
                adjustments = 1450.0,
                tariff = "A-1a Residential"
            )
        )

        // Seed 3 historical bills for chart!
        billDao.insertBill(BillEntity(UUID.randomUUID().toString(), "hist_jul", "electricity", "K-Electric", "2026-07", 12400.0, "15 Jul 2026", 11200.0, 260.0))
        billDao.insertBill(BillEntity(UUID.randomUUID().toString(), "hist_aug", "electricity", "K-Electric", "2026-08", 14200.0, "15 Aug 2026", 12400.0, 290.0))
        billDao.insertBill(BillEntity(UUID.randomUUID().toString(), "hist_oct", "electricity", "K-Electric", "2026-10", 16900.0, "15 Nov 2026", 18450.0, 340.0))

        // 2. Medical Report
        val medDocId = "seed_med_1"
        val medOcr = """
            CHUGHTAI PATHOLOGY LAB
            CLINICAL DIAGNOSTIC REPORT
            Patient: Ayesha Tariq, Age: 34, Gender: Female
            Referred by: Dr. Kamran Siddiqui
            Specimen: Venous Blood, Date: 05-Oct-2026
            
            COMPLETE BLOOD COUNT (CBC) & LIPIDS
            Hemoglobin: 13.4 g/dL (Reference Range: 12.0 - 16.0)
            WBC Count: 7,200 /mcL (Reference Range: 4,000 - 11,000)
            Platelets: 240,000 /mcL (Reference Range: 150,000 - 450,000)
            Total Cholesterol: 215 mg/dL (Reference Range: < 200)
            LDL Cholesterol: 142 mg/dL (Reference Range: < 100)
            Fasting Blood Sugar: 88 mg/dL (Reference Range: 70 - 100)
        """.trimIndent()

        val medExplanation = JSONObject().apply {
            put("whatIsThis", "Diagnostic blood report including Complete Blood Count (CBC), fasting glucose, and lipid panel.")
            put("simpleExplanation", "Your blood counts and sugar are within healthy reference limits. Total Cholesterol and LDL Cholesterol are slightly above the listed reference threshold.\n\n⚠️ Disclaimer: ${MedicalSafetyEngine.MANDATORY_DISCLAIMER}")
            put("keyInformation", JSONArray().apply {
                put(JSONObject().apply { put("label", "Laboratory"); put("value", "Chughtai Pathology") })
                put(JSONObject().apply { put("label", "Patient"); put("value", "Ayesha Tariq") })
                put(JSONObject().apply { put("label", "Specimen Date"); put("value", "05 Oct 2026") })
            })
            put("importantPoints", JSONArray().apply {
                put("Hemoglobin (13.4), WBC (7,200), and Platelets (240k) are in the normal range.")
                put("LDL Cholesterol (142 mg/dL) is flagged above the optimal reference limit (< 100). Discuss dietary habits with your physician.")
            })
            put("questionsToAsk", JSONArray().apply {
                put("Do I need lifestyle modifications or further cardiovascular screening for my LDL level?")
                put("When should I schedule a follow-up lipid profile check?")
            })
        }

        docDao.insertDocument(
            DocumentEntity(
                id = medDocId,
                name = "Blood Test & Lipid Report",
                docType = DocType.MEDICAL_REPORT.name,
                categoryId = "Medical",
                ocrText = medOcr,
                ocrConfidence = 0.99f,
                aiExplanationJson = medExplanation.toString(),
                isSensitive = true,
                processingStatus = ProcessingStatus.EXPLAINED.name,
                syncStatus = SyncStatus.LOCAL_ONLY.name,
                createdAt = System.currentTimeMillis() - 86400000L
            )
        )

        labDao.insertLabResults(
            listOf(
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "Hemoglobin", "13.4", 13.4, "g/dL", 12.0, 16.0, "12.0 - 16.0", "normal"),
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "WBC", "7,200", 7200.0, "/mcL", 4000.0, 11000.0, "4,000 - 11,000", "normal"),
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "Platelets", "240,000", 240000.0, "/mcL", 150000.0, 450000.0, "150,000 - 450,000", "normal"),
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "Total Cholesterol", "215", 215.0, "mg/dL", null, 200.0, "< 200", "high"),
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "LDL Cholesterol", "142", 142.0, "mg/dL", null, 100.0, "< 100", "high"),
                LabResultEntity(UUID.randomUUID().toString(), medDocId, "Fasting Blood Sugar", "88", 88.0, "mg/dL", 70.0, 100.0, "70 - 100", "normal")
            )
        )

        // 3. Grocery Receipt
        val recDocId = "seed_rec_1"
        val recOcr = """
            METRO CASH & CARRY PAKISTAN
            Branch: Airport Road, Lahore
            Date: 07-Oct-2026  14:32:10
            Cashier: Alex
            Receipt #: MET-849102
            
            1. Olper's Milk 1L x 4           Rs. 1,280
            2. Dawn Bread Large x 2          Rs. 360
            3. Guard Super Basmati Rice 5kg  Rs. 1,850
            4. Habib Canola Oil 5L           Rs. 2,750
            5. Lipton Tea 950g               Rs. 1,450
            6. Fresh Eggs (Dozen) x 2        Rs. 760
            
            SUBTOTAL:                        Rs. 8,450
            GST / TAX:                       Rs. 0
            GRAND TOTAL:                     Rs. 8,450
            PAYMENT METHOD:                  Card (Visa ending in 4192)
            Items Count: 6
            Thank you for shopping at METRO!
        """.trimIndent()

        docDao.insertDocument(
            DocumentEntity(
                id = recDocId,
                name = "Metro Cash & Carry - Grocery",
                docType = DocType.RECEIPT.name,
                categoryId = "Receipts",
                ocrText = recOcr,
                ocrConfidence = 0.99f,
                processingStatus = ProcessingStatus.EXPLAINED.name,
                syncStatus = SyncStatus.SYNCED.name,
                createdAt = System.currentTimeMillis() - 3600000L * 4
            )
        )

        val receiptItems = listOf(
            com.example.data.model.ReceiptItem("Olper's Milk 1L", 4.0, 320.0, 1280.0),
            com.example.data.model.ReceiptItem("Dawn Bread Large", 2.0, 180.0, 360.0),
            com.example.data.model.ReceiptItem("Guard Super Basmati Rice 5kg", 1.0, 1850.0, 1850.0),
            com.example.data.model.ReceiptItem("Habib Canola Oil 5L", 1.0, 2750.0, 2750.0),
            com.example.data.model.ReceiptItem("Lipton Tea 950g", 1.0, 1450.0, 1450.0),
            com.example.data.model.ReceiptItem("Fresh Eggs (Dozen)", 2.0, 380.0, 760.0)
        )

        receiptDao.insertReceipt(
            ReceiptEntity(
                id = UUID.randomUUID().toString(),
                documentId = recDocId,
                storeName = "Metro Cash & Carry",
                receiptDate = "2026-10-07",
                total = 8450.0,
                tax = 0.0,
                currency = "PKR",
                receiptNumber = "MET-849102",
                paymentMethod = "Card",
                categoryId = "Grocery",
                itemsJson = ReceiptEngine.serializeItems(receiptItems),
                totalVerified = true,
                userEdited = false,
                notes = "Weekly family pantry restocking"
            )
        )

        // Seed another couple receipts for spending analytics
        receiptDao.insertReceipt(
            ReceiptEntity(
                id = UUID.randomUUID().toString(),
                documentId = "rec_imtiaz",
                storeName = "Imtiaz Super Market",
                receiptDate = "2026-10-05",
                total = 4280.0,
                currency = "PKR",
                categoryId = "Grocery",
                itemsJson = ReceiptEngine.serializeItems(listOf(com.example.data.model.ReceiptItem("Vegetables & Fruits", 1.0, 4280.0, 4280.0))),
                totalVerified = true
            )
        )
        receiptDao.insertReceipt(
            ReceiptEntity(
                id = UUID.randomUUID().toString(),
                documentId = "rec_alfatah",
                storeName = "Al-Fatah",
                receiptDate = "2026-10-02",
                total = 6120.0,
                currency = "PKR",
                categoryId = "Household",
                itemsJson = ReceiptEngine.serializeItems(listOf(com.example.data.model.ReceiptItem("Kitchenware & Detergents", 1.0, 6120.0, 6120.0))),
                totalVerified = true
            )
        )
        receiptDao.insertReceipt(
            ReceiptEntity(
                id = UUID.randomUUID().toString(),
                documentId = "rec_fuel",
                storeName = "PSO Fuel Station",
                receiptDate = "2026-09-28",
                total = 5500.0,
                currency = "PKR",
                categoryId = "Fuel",
                itemsJson = ReceiptEngine.serializeItems(listOf(com.example.data.model.ReceiptItem("Petrol Super", 20.0, 275.0, 5500.0))),
                totalVerified = true
            )
        )
    }

    suspend fun exportVaultToJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "DocAssist AI")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val docs = docDao.getAllDocuments().first()
        val docArray = JSONArray()
        for (d in docs) {
            val obj = JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("docType", d.docType)
                put("categoryId", d.categoryId)
                put("classificationConfidence", d.classificationConfidence)
                put("pageCount", d.pageCount)
                put("imagePath", d.imagePath)
                put("ocrText", d.ocrText)
                put("ocrConfidence", d.ocrConfidence.toDouble())
                put("extractedFieldsJson", d.extractedFieldsJson)
                put("aiExplanationJson", d.aiExplanationJson ?: "")
                put("userNotes", d.userNotes)
                put("tags", d.tags)
                put("isFavorite", d.isFavorite)
                put("isSensitive", d.isSensitive)
                put("processingStatus", d.processingStatus)
                put("syncStatus", d.syncStatus)
                put("localVersion", d.localVersion)
                put("createdAt", d.createdAt)
                put("modifiedAt", d.modifiedAt)
                put("lastOpenedAt", d.lastOpenedAt)
            }
            docArray.put(obj)
        }
        root.put("documents", docArray)

        val receipts = receiptDao.getAllReceipts().first()
        val recArray = JSONArray()
        for (r in receipts) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("documentId", r.documentId)
                put("storeName", r.storeName)
                put("receiptDate", r.receiptDate)
                put("total", r.total)
                put("tax", r.tax)
                put("currency", r.currency)
                put("receiptNumber", r.receiptNumber)
                put("paymentMethod", r.paymentMethod)
                put("categoryId", r.categoryId)
                put("itemsJson", r.itemsJson)
                put("totalVerified", r.totalVerified)
                put("userEdited", r.userEdited)
                put("notes", r.notes)
                put("createdAt", r.createdAt)
            }
            recArray.put(obj)
        }
        root.put("receipts", recArray)

        val bills = billDao.getAllBills().first()
        val billArray = JSONArray()
        for (b in bills) {
            val obj = JSONObject().apply {
                put("id", b.id)
                put("documentId", b.documentId)
                put("utilityType", b.utilityType)
                put("provider", b.provider)
                put("billingMonth", b.billingMonth)
                put("amount", b.amount)
                put("dueDate", b.dueDate)
                put("previousAmount", b.previousAmount)
                put("unitsConsumed", b.unitsConsumed)
                put("meterPrevious", b.meterPrevious)
                put("meterCurrent", b.meterCurrent)
                put("taxes", b.taxes)
                put("previousBalance", b.previousBalance)
                put("adjustments", b.adjustments)
                put("tariff", b.tariff)
            }
            billArray.put(obj)
        }
        root.put("bills", billArray)

        root.toString(2)
    }

    suspend fun importVaultFromJson(jsonStr: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonStr)
        var count = 0

        val docArray = root.optJSONArray("documents")
        if (docArray != null) {
            for (i in 0 until docArray.length()) {
                val obj = docArray.getJSONObject(i)
                val doc = DocumentEntity(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    docType = obj.optString("docType", DocType.OTHER.name),
                    categoryId = obj.optString("categoryId", "General"),
                    classificationConfidence = obj.optString("classificationConfidence", "HIGH"),
                    pageCount = obj.optInt("pageCount", 1),
                    imagePath = obj.optString("imagePath", ""),
                    ocrText = obj.optString("ocrText", ""),
                    ocrConfidence = obj.optDouble("ocrConfidence", 0.9).toFloat(),
                    extractedFieldsJson = obj.optString("extractedFieldsJson", "{}"),
                    aiExplanationJson = obj.optString("aiExplanationJson").ifEmpty { null },
                    userNotes = obj.optString("userNotes", ""),
                    tags = obj.optString("tags", ""),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    isSensitive = obj.optBoolean("isSensitive", false),
                    processingStatus = obj.optString("processingStatus", ProcessingStatus.SAVED.name),
                    syncStatus = obj.optString("syncStatus", SyncStatus.LOCAL_ONLY.name),
                    localVersion = obj.optInt("localVersion", 1),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    modifiedAt = obj.optLong("modifiedAt", System.currentTimeMillis()),
                    lastOpenedAt = obj.optLong("lastOpenedAt", System.currentTimeMillis())
                )
                docDao.insertDocument(doc)
                count++
            }
        }

        val recArray = root.optJSONArray("receipts")
        if (recArray != null) {
            for (i in 0 until recArray.length()) {
                val obj = recArray.getJSONObject(i)
                val rec = ReceiptEntity(
                    id = obj.getString("id"),
                    documentId = obj.getString("documentId"),
                    storeName = obj.optString("storeName", "Store"),
                    receiptDate = obj.optString("receiptDate", "2026-01-01"),
                    total = obj.optDouble("total", 0.0),
                    tax = obj.optDouble("tax", 0.0),
                    currency = obj.optString("currency", "PKR"),
                    receiptNumber = obj.optString("receiptNumber", ""),
                    paymentMethod = obj.optString("paymentMethod", "Cash"),
                    categoryId = obj.optString("categoryId", "General"),
                    itemsJson = obj.optString("itemsJson", "[]"),
                    totalVerified = obj.optBoolean("totalVerified", true),
                    userEdited = obj.optBoolean("userEdited", false),
                    notes = obj.optString("notes", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
                receiptDao.insertReceipt(rec)
                count++
            }
        }

        val billArray = root.optJSONArray("bills")
        if (billArray != null) {
            for (i in 0 until billArray.length()) {
                val obj = billArray.getJSONObject(i)
                val bill = BillEntity(
                    id = obj.getString("id"),
                    documentId = obj.getString("documentId"),
                    utilityType = obj.optString("utilityType", "electricity"),
                    provider = obj.optString("provider", ""),
                    billingMonth = obj.optString("billingMonth", ""),
                    amount = obj.optDouble("amount", 0.0),
                    dueDate = obj.optString("dueDate", ""),
                    previousAmount = obj.optDouble("previousAmount", 0.0),
                    unitsConsumed = obj.optDouble("unitsConsumed", 0.0),
                    meterPrevious = obj.optDouble("meterPrevious", 0.0),
                    meterCurrent = obj.optDouble("meterCurrent", 0.0),
                    taxes = obj.optDouble("taxes", 0.0),
                    previousBalance = obj.optDouble("previousBalance", 0.0),
                    adjustments = obj.optDouble("adjustments", 0.0),
                    tariff = obj.optString("tariff", "")
                )
                billDao.insertBill(bill)
                count++
            }
        }

        count
    }

    suspend fun createEncryptedBackup(passphrase: String): String = withContext(Dispatchers.IO) {
        val jsonStr = exportVaultToJson()
        val plainBytes = jsonStr.toByteArray(Charsets.UTF_8)

        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)

        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 600000, 256)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        val totalBytes = ByteArray(4 + 16 + 12 + ciphertext.size)
        System.arraycopy("DABK".toByteArray(Charsets.US_ASCII), 0, totalBytes, 0, 4)
        System.arraycopy(salt, 0, totalBytes, 4, 16)
        System.arraycopy(iv, 0, totalBytes, 20, 12)
        System.arraycopy(ciphertext, 0, totalBytes, 32, ciphertext.size)

        Base64.encodeToString(totalBytes, Base64.NO_WRAP)
    }

    suspend fun restoreFromEncryptedBackup(passphrase: String, base64Payload: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = Base64.decode(base64Payload.trim(), Base64.NO_WRAP)
            if (rawBytes.size < 32) {
                return@withContext Result.failure(IllegalArgumentException("Backup payload is too short or corrupted."))
            }

            val magic = String(rawBytes.copyOfRange(0, 4), Charsets.US_ASCII)
            if (magic != "DABK") {
                return@withContext Result.failure(IllegalArgumentException("Invalid file header: not a valid DocAssist backup."))
            }

            val salt = rawBytes.copyOfRange(4, 20)
            val iv = rawBytes.copyOfRange(20, 32)
            val ciphertext = rawBytes.copyOfRange(32, rawBytes.size)

            val spec = PBEKeySpec(passphrase.toCharArray(), salt, 600000, 256)
            val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val plainBytes = cipher.doFinal(ciphertext)

            val jsonStr = String(plainBytes, Charsets.UTF_8)
            val count = importVaultFromJson(jsonStr)
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushToGoogleDrive(passphrase: String, accessToken: String?): Result<String> = withContext(Dispatchers.IO) {
        try {
            val base64Payload = createEncryptedBackup(passphrase)
            val driveManager = GoogleDriveSyncManager(context)
            val uploadRes = driveManager.uploadToGoogleDrive(base64Payload, accessToken)
            if (uploadRes.isSuccess) {
                syncManager.lastBackupTime = System.currentTimeMillis()
            }
            uploadRes
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromGoogleDrive(passphrase: String, accessToken: String?): Result<Int> = withContext(Dispatchers.IO) {
        val driveManager = GoogleDriveSyncManager(context)
        val downloadRes = driveManager.downloadFromGoogleDrive(accessToken)
        if (downloadRes.isFailure) {
            return@withContext Result.failure(downloadRes.exceptionOrNull() ?: Exception("Failed to download from Drive"))
        }
        val base64Payload = downloadRes.getOrThrow()
        val restoreRes = restoreFromEncryptedBackup(passphrase, base64Payload)
        if (restoreRes.isSuccess) {
            syncManager.lastBackupTime = System.currentTimeMillis()
        }
        restoreRes
    }
}
