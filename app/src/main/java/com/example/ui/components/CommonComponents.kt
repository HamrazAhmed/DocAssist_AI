package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocType
import com.example.engine.MedicalSafetyEngine
import com.example.ui.theme.ColorBill
import com.example.ui.theme.ColorDanger
import com.example.ui.theme.ColorInfo
import com.example.ui.theme.ColorMedical
import com.example.ui.theme.ColorReceipt
import com.example.ui.theme.ColorSuccess
import com.example.ui.theme.ColorWarning

@Composable
fun StatusChip(
    text: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.12f),
        contentColor = color
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ProcessingStatusChip(status: String) {
    when (status) {
        "EXPLAINED" -> StatusChip("Explained", Icons.Default.AutoAwesome, Color(0xFF12A594))
        "SAVED" -> StatusChip("Saved", Icons.Default.CheckCircle, ColorSuccess)
        "OCR_DONE" -> StatusChip("OCR Done", Icons.Default.CheckCircle, ColorInfo)
        "OCR_PENDING" -> StatusChip("Reading…", Icons.Default.HourglassEmpty, ColorInfo)
        "AI_PENDING" -> StatusChip("Waiting for AI", Icons.Default.HourglassEmpty, ColorWarning)
        "OCR_FAILED" -> StatusChip("OCR Failed", Icons.Default.Warning, ColorDanger)
        "AI_FAILED" -> StatusChip("Needs Retry", Icons.Default.Warning, ColorWarning)
        else -> StatusChip("Saved", Icons.Default.CheckCircle, ColorSuccess)
    }
}

@Composable
fun SyncStatusChip(status: String) {
    when (status) {
        "SYNCED" -> StatusChip("Backed Up", Icons.Default.CloudDone, ColorSuccess)
        "PENDING", "SYNCING" -> StatusChip("Waiting for Backup", Icons.Default.CloudQueue, ColorWarning)
        "FAILED" -> StatusChip("Will Retry", Icons.Default.CloudOff, ColorWarning)
        "CONFLICT" -> StatusChip("Conflict", Icons.Default.Warning, ColorDanger)
        else -> StatusChip("Local Vault", Icons.Default.Lock, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun OfflineBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF374151),
        contentColor = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = Color(0xFFF9FAFB)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "You're offline. Saved documents are available.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun MedicalDisclaimerBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ColorMedical.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ColorMedical.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.LocalHospital,
                contentDescription = "Medical Notice",
                tint = ColorMedical,
                modifier = Modifier.size(20.dp).padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = MedicalSafetyEngine.MANDATORY_DISCLAIMER,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@Composable
fun HighlightCard(
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = accentColor.copy(alpha = 0.08f)
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxWidth()
                    .background(accentColor)
            )
            Box(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = title.uppercase(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.5.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

fun getDocTypeIcon(docType: DocType): ImageVector {
    return when (docType) {
        DocType.UTILITY_BILL -> Icons.Default.ElectricBolt
        DocType.MEDICAL_REPORT, DocType.PRESCRIPTION -> Icons.Default.LocalHospital
        DocType.RECEIPT, DocType.INVOICE -> Icons.Default.Receipt
        else -> Icons.Default.Description
    }
}

fun getDocTypeColor(docType: DocType): Color {
    return when (docType) {
        DocType.UTILITY_BILL -> ColorBill
        DocType.MEDICAL_REPORT, DocType.PRESCRIPTION -> ColorMedical
        DocType.RECEIPT, DocType.INVOICE -> ColorReceipt
        else -> ColorInfo
    }
}
