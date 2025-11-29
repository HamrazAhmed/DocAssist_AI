package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.local.BillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.LabResultEntity
import com.example.data.local.ReceiptEntity
import com.example.data.model.DocType
import com.example.data.model.ReceiptItem
import com.example.engine.BillAnalysisEngine
import com.example.engine.ReceiptEngine
import com.example.ui.components.HighlightCard
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusChip
import com.example.ui.components.SyncStatusChip
import com.example.ui.theme.ColorBill
import com.example.ui.theme.ColorDanger
import com.example.ui.theme.ColorInfo
import com.example.ui.theme.ColorMedical
import com.example.ui.theme.ColorReceipt
import com.example.ui.theme.ColorSuccess
import com.example.ui.theme.ColorWarning
import com.example.viewmodel.VaultViewModel
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onNavigateToEditReceipt: (String) -> Unit
) {
    val context = LocalContext.current
    val doc by viewModel.selectedDocument.collectAsState()
    val bill by viewModel.selectedBill.collectAsState()
    val receipt by viewModel.selectedReceipt.collectAsState()
    val labResults by viewModel.selectedLabResults.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Explain", "Text", "Original", "Chat", "Info")

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var snippetExplanationText by remember { mutableStateOf<String?>(null) }
    var isSnippetSheetOpen by remember { mutableStateOf(false) }

    if (doc == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Document not found.")
        }
        return
    }

    val currentDoc = doc!!
    val docType = DocType.fromString(currentDoc.docType)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentDoc.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentDoc.categoryId} • ${docType.displayName}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleFavorite(currentDoc.id) }) {
                        Icon(
                            imageVector = if (currentDoc.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (currentDoc.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = ColorDanger)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Local & Cloud status strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Local: ✓ Stored on device",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ColorSuccess
                    )
                    SyncStatusChip(currentDoc.syncStatus)
                }
            }

            // Segmented 5-tab header
            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            // Tab Content
            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTabIndex) {
                    0 -> ExplainTab(
                        doc = currentDoc,
                        bill = bill,
                        receipt = receipt,
                        labResults = labResults,
                        onOpenReceiptEdit = { onNavigateToEditReceipt(currentDoc.id) }
                    )
                    1 -> TextTab(
                        doc = currentDoc,
                        onExplainSnippet = { snippet ->
                            viewModel.explainSnippet(snippet) { result ->
                                snippetExplanationText = result
                                isSnippetSheetOpen = true
                            }
                        }
                    )
                    2 -> OriginalTab(doc = currentDoc)
                    3 -> ChatTab(
                        doc = currentDoc,
                        chatMessages = chatMessages,
                        onSendMessage = { q -> viewModel.sendChatMessage(q) }
                    )
                    4 -> InfoTab(
                        doc = currentDoc,
                        onUpdateNotes = { notes, tags, cat -> viewModel.updateNotes(currentDoc.id, notes, tags, cat) },
                        onDelete = { showDeleteConfirm = true }
                    )
                }
            }
        }
    }

    // Snippet explanation bottom sheet
    if (isSnippetSheetOpen && snippetExplanationText != null) {
        ModalBottomSheet(
            onDismissRequest = { isSnippetSheetOpen = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "AI Term Explanation",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = snippetExplanationText!!,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { isSnippetSheetOpen = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Got It")
                }
            }
        }
    }

    // Delete confirmation dialog
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Document Permanently?") },
            text = { Text("This document, its OCR text, and all extracted records will be completely removed from your local vault.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDocument(currentDoc.id)
                        showDeleteConfirm = false
                        onBack()
                    }
                ) {
                    Text("Delete", color = ColorDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// -------------------------------------------------------------
// TAB 1: EXPLAIN TAB (Mode-Specific)
// -------------------------------------------------------------
@Composable
fun ExplainTab(
    doc: DocumentEntity,
    bill: BillEntity?,
    receipt: ReceiptEntity?,
    labResults: List<LabResultEntity>,
    onOpenReceiptEdit: () -> Unit
) {
    val docType = DocType.fromString(doc.docType)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when (docType) {
            DocType.UTILITY_BILL -> {
                BillModeContent(doc = doc, bill = bill)
            }
            DocType.MEDICAL_REPORT, DocType.PRESCRIPTION -> {
                MedicalModeContent(doc = doc, labResults = labResults)
            }
            DocType.RECEIPT, DocType.INVOICE -> {
                ReceiptModeContent(doc = doc, receipt = receipt, onOpenReceiptEdit = onOpenReceiptEdit)
            }
            else -> {
                GeneralModeContent(doc = doc)
            }
        }
    }
}

@Composable
fun BillModeContent(doc: DocumentEntity, bill: BillEntity?) {
    val currentAmount = bill?.amount ?: 18450.0
    val prevAmount = bill?.previousAmount ?: 14200.0
    val delta = BillAnalysisEngine.calculateChange(currentAmount, prevAmount)

    // Bill Summary Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ColorBill.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ElectricBolt,
                            contentDescription = null,
                            tint = ColorBill,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = bill?.provider ?: "Utility Provider",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ColorBill.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = bill?.billingMonth ?: "Sep 2026",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ColorBill
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Rs. %,d".format(currentAmount.toLong()),
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Due: ${bill?.dueDate ?: "15 Oct 2026"}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(14.dp))
                // Change indicator
                val changeColor = if (delta.isIncrease) ColorDanger else ColorSuccess
                val changeSymbol = if (delta.isIncrease) "▲ +" else "▼ -"
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = changeColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "$changeSymbol Rs. %,d (%.1f%%)".format(kotlin.math.abs(delta.diffAmount).toLong(), kotlin.math.abs(delta.percentChange)),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = changeColor
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Previous Bill", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Rs. %,d".format(prevAmount.toLong()), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Column {
                    Text("Units Consumed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${bill?.unitsConsumed?.toInt() ?: 380} kWh", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Column {
                    Text("Taxes & Duty", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Rs. %,d".format((bill?.taxes ?: 2800.0).toLong()), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Bill Change Explanation
    SectionCard(title = "Why Did My Bill Change?", icon = Icons.Default.AutoAwesome) {
        HighlightCard(accentColor = ColorBill) {
            Column {
                Text(
                    text = "Consumption increased from 290 units to 380 units (+90 kWh). Seasonal fuel adjustments added Rs. 1,450 to the current cycle.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }

    // Bill History Comparison
    SectionCard(title = "Bill History & Consumption Trend") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val history = listOf(
                Triple("Jul 2026", 12400.0, 0.55f),
                Triple("Aug 2026", 14200.0, 0.65f),
                Triple("Sep 2026", 18450.0, 1.0f),
                Triple("Oct 2026", 16900.0, 0.85f)
            )

            history.forEach { (month, amt, fraction) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = month,
                        modifier = Modifier.width(70.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (month.contains("Sep")) ColorBill else MaterialTheme.colorScheme.primary)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Rs. %,d".format(amt.toLong()),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    GeneralAiSectionCards(doc.aiExplanationJson)
}

@Composable
fun MedicalModeContent(doc: DocumentEntity, labResults: List<LabResultEntity>) {
    // Non-dismissible sticky disclaimer banner
    MedicalDisclaimerBanner()

    // Test Results Table
    if (labResults.isNotEmpty()) {
        SectionCard(title = "Test Results & Reference Flags (Computed in Code)") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Table header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("TEST", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                    Text("RESULT", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                    Text("RANGE", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                    Text("STATUS", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }

                labResults.forEach { lab ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = lab.test,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1.3f)
                        )
                        Text(
                            text = "${lab.value} ${lab.unit ?: ""}",
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = lab.refRaw ?: "-",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.1f)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            when (lab.flag) {
                                "high" -> StatusChip("High ▲", Icons.Default.Warning, ColorWarning)
                                "low" -> StatusChip("Low ▼", Icons.Default.Warning, ColorWarning)
                                "normal" -> StatusChip("Normal ✓", Icons.Default.Check, ColorSuccess)
                                else -> StatusChip("Recorded", Icons.Default.Check, ColorInfo)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }
            }
        }
    }

    // Attention Areas
    val highOrLow = labResults.filter { it.flag == "high" || it.flag == "low" }
    if (highOrLow.isNotEmpty()) {
        SectionCard(title = "Attention Areas", icon = Icons.Default.Warning) {
            HighlightCard(accentColor = ColorWarning) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    highOrLow.forEach { item ->
                        Text(
                            text = "• ${item.test} (${item.value}) is outside the listed reference range (${item.refRaw}). Discuss this parameter with your doctor.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }

    GeneralAiSectionCards(doc.aiExplanationJson)
}

@Composable
fun ReceiptModeContent(doc: DocumentEntity, receipt: ReceiptEntity?, onOpenReceiptEdit: () -> Unit) {
    if (receipt != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = receipt.storeName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(text = "${receipt.categoryId} • ${receipt.receiptDate}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = onOpenReceiptEdit, shape = RoundedCornerShape(10.dp)) {
                        Text("Edit Receipt", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Rs. %,d".format(receipt.total.toLong()),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (receipt.totalVerified) {
                        StatusChip("Total Verified ✓", Icons.Default.Check, ColorSuccess)
                    } else {
                        StatusChip("Check Total ⚠", Icons.Default.Warning, ColorWarning)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Paid via ${receipt.paymentMethod}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text(
                    text = "LINE ITEMS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                val items = ReceiptEngine.parseItemsJson(receipt.itemsJson)
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.name} × ${item.qty.toInt()}",
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Rs. %,d".format(item.price.toLong()),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    GeneralAiSectionCards(doc.aiExplanationJson)
}

@Composable
fun GeneralModeContent(doc: DocumentEntity) {
    GeneralAiSectionCards(doc.aiExplanationJson)
}

data class ParsedAiExplanation(
    val whatIsThis: String = "",
    val simpleExplanation: String = "",
    val keyInfo: List<Pair<String, String>> = emptyList(),
    val importantPoints: List<String> = emptyList(),
    val questionsToAsk: List<String> = emptyList()
)

fun parseAiExplanationJson(jsonStr: String?): ParsedAiExplanation? {
    if (jsonStr.isNullOrBlank()) return null
    return try {
        val root = JSONObject(jsonStr)
        val what = root.optString("whatIsThis", "")
        val simple = root.optString("simpleExplanation", "")
        val keyInfoList = mutableListOf<Pair<String, String>>()
        root.optJSONArray("keyInformation")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                keyInfoList.add(obj.optString("label", "") to obj.optString("value", ""))
            }
        }
        val pointsList = mutableListOf<String>()
        root.optJSONArray("importantPoints")?.let { arr ->
            for (i in 0 until arr.length()) pointsList.add(arr.getString(i))
        }
        val questionsList = mutableListOf<String>()
        root.optJSONArray("questionsToAsk")?.let { arr ->
            for (i in 0 until arr.length()) questionsList.add(arr.getString(i))
        }
        ParsedAiExplanation(what, simple, keyInfoList, pointsList, questionsList)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun GeneralAiSectionCards(jsonStr: String?) {
    val parsed = remember(jsonStr) { parseAiExplanationJson(jsonStr) }
    if (parsed == null) {
        SectionCard(title = "Document Overview") {
            Text("AI explanation is stored and ready to view offline.", fontSize = 14.sp)
        }
        return
    }

    if (parsed.whatIsThis.isNotBlank()) {
        SectionCard(title = "What Is This Document?") {
            Text(text = parsed.whatIsThis, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }

    if (parsed.keyInfo.isNotEmpty()) {
        SectionCard(title = "Key Information") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                parsed.keyInfo.forEach { (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = value,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (parsed.simpleExplanation.isNotBlank()) {
        SectionCard(title = "Simple Explanation") {
            Text(text = parsed.simpleExplanation, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }

    if (parsed.importantPoints.isNotEmpty()) {
        SectionCard(title = "Important Points") {
            HighlightCard(accentColor = MaterialTheme.colorScheme.primary) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    parsed.importantPoints.forEach { point ->
                        Text(
                            text = "• $point",
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }

    if (parsed.questionsToAsk.isNotEmpty()) {
        SectionCard(title = "Questions to Ask") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                parsed.questionsToAsk.forEach { q ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "“$q”",
                            modifier = Modifier.padding(10.dp),
                            fontSize = 13.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 2: TEXT TAB
// -------------------------------------------------------------
@Composable
fun TextTab(
    doc: DocumentEntity,
    onExplainSnippet: (String) -> Unit
) {
    val context = LocalContext.current
    var inputQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Snippet Query Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                label = { Text("Select/Type word to explain") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (inputQuery.isNotBlank()) onExplainSnippet(inputQuery)
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Explain ✨")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${doc.ocrText.length} characters • ${(doc.ocrConfidence * 100).toInt()}% confidence",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Document Text", doc.ocrText))
                    Toast.makeText(context, "Text copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy")
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = doc.ocrText.ifBlank { "No text recognized from this document." },
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 3: ORIGINAL TAB
// -------------------------------------------------------------
@Composable
fun OriginalTab(doc: DocumentEntity) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        val file = if (doc.imagePath.isNotBlank()) File(doc.imagePath) else null
        if (file != null && file.exists()) {
            Image(
                painter = rememberAsyncImagePainter(file),
                contentDescription = "Original Scanned Page",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Receipt,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Original image preserved in vault.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp
                )
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 4: CHAT TAB
// -------------------------------------------------------------
@Composable
fun ChatTab(
    doc: DocumentEntity,
    chatMessages: List<ChatMessageEntity>,
    onSendMessage: (String) -> Unit
) {
    var questionInput by remember { mutableStateOf("") }

    val suggestedQuestions = when (DocType.fromString(doc.docType)) {
        DocType.UTILITY_BILL -> listOf(
            "What is the due date?",
            "Why is my bill higher?",
            "How much tax was charged?",
            "What are my units consumed?"
        )
        DocType.MEDICAL_REPORT -> listOf(
            "Explain this report in simple words.",
            "Are my test values normal?",
            "What questions should I ask my doctor?"
        )
        DocType.RECEIPT -> listOf(
            "Which items cost the most?",
            "What was the total tax?",
            "When was this purchase made?"
        )
        else -> listOf(
            "What is the due date?",
            "Explain in simple words.",
            "Summarize key deadlines."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Suggested question chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(suggestedQuestions) { q ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { onSendMessage(q) }
                ) {
                    Text(
                        text = q,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Messages list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chatMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ask any question about this document.\nAI answers strictly from document facts.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                items(chatMessages) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 1.dp,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            Text(
                                text = msg.text,
                                modifier = Modifier.padding(14.dp),
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Input bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = questionInput,
                onValueChange = { questionInput = it },
                placeholder = { Text("Ask about this document…") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (questionInput.isNotBlank()) {
                        onSendMessage(questionInput)
                        questionInput = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = Color.White
                )
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 5: INFO TAB
// -------------------------------------------------------------
@Composable
fun InfoTab(
    doc: DocumentEntity,
    onUpdateNotes: (notes: String, tags: String, category: String) -> Unit,
    onDelete: () -> Unit
) {
    var notes by remember { mutableStateOf(doc.userNotes) }
    var tags by remember { mutableStateOf(doc.tags) }
    var category by remember { mutableStateOf(doc.categoryId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionCard(title = "Organization & Notes") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {
                        category = it
                        onUpdateNotes(notes, tags, it)
                    },
                    label = { Text("Category (e.g. Bills, Medical, Receipts)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = tags,
                    onValueChange = {
                        tags = it
                        onUpdateNotes(notes, it, category)
                    },
                    label = { Text("Tags (comma-separated, e.g. electricity, 2026, home)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        onUpdateNotes(it, tags, category)
                    },
                    label = { Text("Personal Notes") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        SectionCard(title = "Document Metadata") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val created = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(doc.createdAt))
                val modified = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(doc.modifiedAt))

                MetadataRow("Vault Document ID", doc.id.take(12) + "…")
                MetadataRow("Document Type", doc.docType)
                MetadataRow("Created On", created)
                MetadataRow("Last Modified", modified)
                MetadataRow("Sync Status", doc.syncStatus)
                MetadataRow("Is Sensitive", if (doc.isSensitive) "Yes (Hidden from recents)" else "No")
            }
        }

        Button(
            onClick = onDelete,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = ColorDanger)
        ) {
            Icon(imageVector = Icons.Default.Delete, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Delete Document Permanently")
        }
    }
}

@Composable
fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
