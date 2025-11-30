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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ReceiptEngine
import com.example.ui.components.SectionCard
import com.example.ui.theme.ColorBill
import com.example.ui.theme.ColorInfo
import com.example.ui.theme.ColorMedical
import com.example.ui.theme.ColorReceipt
import com.example.viewmodel.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptAnalyticsScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit
) {
    val receipts by viewModel.receipts.collectAsState()

    val months = remember(receipts) {
        receipts.map { it.receiptDate.take(7) }.distinct().sortedDescending()
    }
    var selectedMonth by remember(months) {
        mutableStateOf(months.firstOrNull() ?: "2026-10")
    }

    val analytics = remember(receipts, selectedMonth) {
        ReceiptEngine.computeAnalytics(receipts, selectedMonth)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spending Analytics", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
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
            // Month Selector
            if (months.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(months) { m ->
                        val isSelected = m == selectedMonth
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { selectedMonth = m }
                        ) {
                            Text(
                                text = formatMonthLabel(m),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Top Summary KPI Cards
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "TOTAL EXPENDITURE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Rs. %,d".format(analytics.totalSpending.toLong()),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ColorReceipt
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Receipts", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${analytics.totalReceiptsCount}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Average Ticket", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Rs. %,d".format(analytics.averageReceipt.toLong()), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Category Breakdown with bars
            SectionCard(title = "Category Breakdown", icon = Icons.Default.PieChart) {
                if (analytics.categoryBreakdown.isEmpty()) {
                    Text("No receipts in this cycle.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val colors = listOf(ColorReceipt, ColorBill, ColorMedical, ColorInfo, MaterialTheme.colorScheme.primary)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        analytics.categoryBreakdown.entries.sortedByDescending { it.value }.forEachIndexed { idx, entry ->
                            val color = colors[idx % colors.size]
                            val ratio = if (analytics.totalSpending > 0) (entry.value / analytics.totalSpending).toFloat() else 0f
                            val pct = (ratio * 100).toInt()

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(entry.key, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Rs. %,d (%d%%)".format(entry.value.toLong(), pct), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top Stores
            SectionCard(title = "Store Spending", icon = Icons.Default.Store) {
                if (analytics.storeSpending.isEmpty()) {
                    Text("No store records.", fontSize = 13.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        analytics.storeSpending.entries.sortedByDescending { it.value }.take(5).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(entry.key, fontSize = 13.sp)
                                Text("Rs. %,d".format(entry.value.toLong()), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Monthly Trend (6 months)
            SectionCard(title = "Monthly Trend (Last 6 Months)", icon = Icons.Default.BarChart) {
                if (analytics.monthlyTrend.isEmpty()) {
                    Text("No trend records.", fontSize = 13.sp)
                } else {
                    val maxVal = analytics.monthlyTrend.maxOfOrNull { it.second } ?: 1.0
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        analytics.monthlyTrend.forEach { (m, amt) ->
                            val fraction = (amt / maxVal).toFloat().coerceIn(0.05f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(formatMonthLabel(m), modifier = Modifier.width(72.dp), fontSize = 12.sp)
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
                                            .background(if (m == selectedMonth) ColorReceipt else MaterialTheme.colorScheme.primary)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Rs. %,d".format(amt.toLong()), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Footnote
            Text(
                text = "Based only on receipts saved in this app. Never sent to advertising trackers.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}
