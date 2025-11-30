package com.example

import com.example.data.local.ReceiptEntity
import com.example.data.model.DocType
import com.example.data.model.ReceiptItem
import com.example.engine.AmountOp
import com.example.engine.BillAnalysisEngine
import com.example.engine.ClassificationEngine
import com.example.engine.MedicalSafetyEngine
import com.example.engine.ReceiptEngine
import com.example.engine.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testClassificationEngine() {
        val billText = "K-Electric billing month September 2026 units consumed 380 kWh amount due Rs. 18,450"
        val billResult = ClassificationEngine.classifyAndExtract(billText)
        assertEquals(DocType.UTILITY_BILL, billResult.docType)
        assertEquals("18450", billResult.extractedFields["Amount"])

        val medText = "Chughtai Lab Report Hemoglobin 13.4 g/dL reference range 12.0 - 16.0 WBC 7200"
        val medResult = ClassificationEngine.classifyAndExtract(medText)
        assertEquals(DocType.MEDICAL_REPORT, medResult.docType)

        val recText = "Metro Cash & Carry Qty 2 Total Rs. 8450 Cashier Alex Subtotal Rs. 8450"
        val recResult = ClassificationEngine.classifyAndExtract(recText)
        assertEquals(DocType.RECEIPT, recResult.docType)
    }

    @Test
    fun testMedicalSafetyEngineRangeAndFlags() {
        val range1 = MedicalSafetyEngine.parseReferenceRange("12.0 - 16.0")
        assertEquals(12.0, range1.low)
        assertEquals(16.0, range1.high)
        assertEquals("normal", MedicalSafetyEngine.computeFlag(13.4, range1))
        assertEquals("low", MedicalSafetyEngine.computeFlag(10.5, range1))
        assertEquals("high", MedicalSafetyEngine.computeFlag(18.0, range1))

        val rangeLess = MedicalSafetyEngine.parseReferenceRange("< 200")
        assertEquals(200.0, rangeLess.high)
        assertEquals("normal", MedicalSafetyEngine.computeFlag(175.0, rangeLess))
        assertEquals("high", MedicalSafetyEngine.computeFlag(215.0, rangeLess))

        val filtered = MedicalSafetyEngine.filterAiSafety("You have Diabetes. Stop taking your current pills.")
        assertFalse(filtered.contains("You have Diabetes"))
        assertFalse(filtered.contains("Stop taking your"))
        assertTrue(filtered.contains(MedicalSafetyEngine.MANDATORY_DISCLAIMER))
    }

    @Test
    fun testBillAnalysisEngineDelta() {
        val change = BillAnalysisEngine.calculateChange(18450.0, 14200.0)
        assertEquals(4250.0, change.diffAmount, 0.01)
        assertTrue(change.isIncrease)
        assertTrue(change.percentChange > 29.0)
    }

    @Test
    fun testReceiptEngineVerificationAndAnalytics() {
        val items = listOf(
            ReceiptItem(name = "Milk", qty = 1.0, price = 320.0),
            ReceiptItem(name = "Bread", qty = 1.0, price = 180.0),
            ReceiptItem(name = "Rice", qty = 1.0, price = 1850.0)
        )
        // Sum is 2350
        assertTrue(ReceiptEngine.verifyTotal(2350.0, 0.0, items))
        assertFalse(ReceiptEngine.verifyTotal(5000.0, 0.0, items))

        val receipts = listOf(
            ReceiptEntity(
                id = "1", documentId = "doc1", storeName = "Metro", receiptDate = "2026-10-07",
                total = 8450.0, categoryId = "Grocery", itemsJson = "[]"
            ),
            ReceiptEntity(
                id = "2", documentId = "doc2", storeName = "Imtiaz", receiptDate = "2026-10-05",
                total = 4280.0, categoryId = "Grocery", itemsJson = "[]"
            )
        )
        val analytics = ReceiptEngine.computeAnalytics(receipts, "2026-10")
        assertEquals(2, analytics.totalReceiptsCount)
        assertEquals(12730.0, analytics.totalSpending, 0.01)
        assertEquals(12730.0, analytics.categoryBreakdown["Grocery"] ?: 0.0, 0.01)
    }

    @Test
    fun testSearchEngineQueryParsing() {
        val query1 = SearchEngine.parseQuery("Rs 5000 groceries September")
        assertEquals("09", query1.targetMonth)
        assertEquals("Grocery", query1.targetCategory)
        assertEquals(5000.0, query1.targetAmount)

        val query2 = SearchEngine.parseQuery("> 2000 Metro")
        assertEquals(2000.0, query2.targetAmount)
        assertEquals(AmountOp.GREATER_THAN, query2.amountOperator)
        assertTrue(query2.textTokens.contains("metro"))
    }
}
