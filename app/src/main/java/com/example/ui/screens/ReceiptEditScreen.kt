package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ReceiptEntity
import com.example.data.model.ReceiptItem
import com.example.engine.ReceiptEngine
import com.example.ui.theme.ColorDanger
import com.example.ui.theme.ColorSuccess
import com.example.ui.theme.ColorWarning
import com.example.viewmodel.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptEditScreen(
    viewModel: VaultViewModel,
    docId: String,
    onBack: () -> Unit
) {
    val receipt by viewModel.selectedReceipt.collectAsState()

    if (receipt == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Receipt not found")
        }
        return
    }

    val currentReceipt = receipt!!

    var storeName by remember { mutableStateOf(currentReceipt.storeName) }
    var receiptDate by remember { mutableStateOf(currentReceipt.receiptDate) }
    var categoryId by remember { mutableStateOf(currentReceipt.categoryId) }
    var paymentMethod by remember { mutableStateOf(currentReceipt.paymentMethod) }
    var totalText by remember { mutableStateOf(currentReceipt.total.toInt().toString()) }
    var taxText by remember { mutableStateOf(currentReceipt.tax.toInt().toString()) }
    var notes by remember { mutableStateOf(currentReceipt.notes) }

    val items = remember {
        mutableStateListOf<ReceiptItem>().apply {
            addAll(ReceiptEngine.parseItemsJson(currentReceipt.itemsJson))
        }
    }

    val totalVal = totalText.toDoubleOrNull() ?: 0.0
    val taxVal = taxText.toDoubleOrNull() ?: 0.0
    val isVerified = ReceiptEngine.verifyTotal(totalVal, taxVal, items)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Receipt Data", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Verification banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (isVerified) ColorSuccess.copy(alpha = 0.12f) else ColorWarning.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isVerified) Icons.Default.Check else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isVerified) ColorSuccess else ColorWarning,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isVerified) "Total Verified: Sum of items matches total."
                        else "Attention: Sum of items (${items.sumOf { it.price }.toInt()}) + tax (${taxVal.toInt()}) does not match Total ($totalVal).",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isVerified) ColorSuccess else ColorWarning
                    )
                }
            }

            // Basic Fields Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Store / Merchant Name") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = receiptDate,
                            onValueChange = { receiptDate = it },
                            label = { Text("Date (yyyy-MM-dd)") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = categoryId,
                            onValueChange = { categoryId = it },
                            label = { Text("Category") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = totalText,
                            onValueChange = { totalText = it },
                            label = { Text("Total Amount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = taxText,
                            onValueChange = { taxText = it },
                            label = { Text("Tax (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.8f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = { paymentMethod = it },
                        label = { Text("Payment Method (Cash, Card, Online)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Line Items Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PURCHASED ITEMS (${items.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                items.add(ReceiptItem(name = "New Item", qty = 1.0, price = 100.0))
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Item", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    items.forEachIndexed { index, item ->
                        ReceiptItemEditorRow(
                            item = item,
                            onUpdate = { updated -> items[index] = updated },
                            onDelete = { items.removeAt(index) }
                        )
                    }
                }
            }

            // Notes Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Personal Notes") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Save Button
            Button(
                onClick = {
                    val updated = currentReceipt.copy(
                        storeName = storeName,
                        receiptDate = receiptDate,
                        categoryId = categoryId,
                        total = totalVal,
                        tax = taxVal,
                        paymentMethod = paymentMethod,
                        itemsJson = ReceiptEngine.serializeItems(items),
                        totalVerified = isVerified,
                        userEdited = true,
                        notes = notes
                    )
                    viewModel.saveReceipt(updated)
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Changes", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ReceiptItemEditorRow(
    item: ReceiptItem,
    onUpdate: (ReceiptItem) -> Unit,
    onDelete: () -> Unit
) {
    var itemName by remember(item.name) { mutableStateOf(item.name) }
    var itemPrice by remember(item.price) { mutableStateOf(item.price.toInt().toString()) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = itemName,
            onValueChange = {
                itemName = it
                onUpdate(item.copy(name = it))
            },
            label = { Text("Item Name") },
            modifier = Modifier.weight(2f),
            shape = RoundedCornerShape(10.dp)
        )
        OutlinedTextField(
            value = itemPrice,
            onValueChange = {
                itemPrice = it
                onUpdate(item.copy(price = it.toDoubleOrNull() ?: 0.0))
            },
            label = { Text("Price (Rs.)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1.2f),
            shape = RoundedCornerShape(10.dp)
        )
        IconButton(onClick = onDelete) {
            Icon(imageVector = Icons.Default.Delete, contentDescription = "Remove", tint = ColorDanger)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
}
