package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.SupplierEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SupplierCatalog
import com.example.export.SalesPdfCategory
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardInkMuted
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardMint
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBackgroundDeep
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.NegativeCoral
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun FloatingMetricCard(
    title: String,
    primaryValue: String,
    containerColor: Color,
    icon: ImageVector,
    line1: String,
    line2: String,
    modifier: Modifier = Modifier,
    secondaryIcon: ImageVector? = null,
    secondaryValue: String? = null,
    pagerDotCount: Int = 0,
    activePagerDot: Int = 0,
    testTagName: String = "",
    onClick: (() -> Unit)? = null
) {
    val cardModifier = modifier
        .shadow(
            elevation = 10.dp,
            shape = RoundedCornerShape(24.dp),
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = Color.Black.copy(alpha = 0.45f)
        )
        .clip(RoundedCornerShape(24.dp))
        .background(containerColor)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .padding(16.dp)

    Column(
        modifier = cardModifier,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = CardInkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = CardInk,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineMedium,
                color = CardInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (secondaryIcon != null && secondaryValue != null) {
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = secondaryIcon,
                        contentDescription = null,
                        tint = CardInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = secondaryValue,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CardInk
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = line1,
            style = MaterialTheme.typography.bodySmall,
            color = CardInkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = line2,
            style = MaterialTheme.typography.bodySmall,
            color = CardInkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (pagerDotCount > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pagerDotCount) { idx ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (idx == activePagerDot) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx == activePagerDot) CardInk else CardInk.copy(alpha = 0.25f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun ReportSummaryListCard(
    reportWithItems: DailyReportWithItems,
    branch: BranchEntity,
    mtdCentavos: Long,
    onViewClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = when (branch.code) {
        BranchCatalog.BRANCH_ROBINSON_CODE -> CardLime
        BranchCatalog.BRANCH_SM_PUERTO_CODE -> CardYellow
        else -> CardPink
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onViewClick),
        shape = RoundedCornerShape(20.dp),
        color = NavySurface
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = branch.code,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = accent
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Formatters.formatDisplayDate(reportWithItems.report.reportDate),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (reportWithItems.items.isEmpty()) {
                        "${branch.shortName} • No sold item (0 PCS)"
                    } else {
                        "${branch.shortName} • ${reportWithItems.items.size} items (${reportWithItems.report.totalQuantity} PCS)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "MTD: ${Formatters.formatPeso(mtdCentavos)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatPeso(reportWithItems.report.totalAmountCentavos),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit report",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onDeleteClick != null) {
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete report",
                                tint = NegativeCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportOutputBottomSheet(
    reportWithItems: DailyReportWithItems,
    branch: BranchEntity,
    mtdCentavos: Long,
    onDismiss: () -> Unit,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formattedText = remember(reportWithItems, branch, mtdCentavos) {
        Formatters.generateDailyReportText(reportWithItems, branch, mtdCentavos)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavySurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Sales Report Output",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${branch.code} ${branch.shortName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = TextSecondary
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = NavyBackgroundDeep,
                border = androidx.compose.foundation.BorderStroke(1.dp, NavyBorder)
            ) {
                Text(
                    text = formattedText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = TextPrimary,
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("formatted_report_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCopyText,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_report_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardLime,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Report", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onShareText,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_report_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardYellow,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Text", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSavePdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CardPink.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        tint = CardPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF", color = CardPink)
                }

                OutlinedButton(
                    onClick = onSharePdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyBorder)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF", color = TextPrimary)
                }
            }

            HorizontalDivider(color = NavyBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Report", color = TextSecondary)
                }
                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = NegativeCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete", color = NegativeCoral)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataToolsBottomSheet(
    availableMonths: List<String>,
    branches: List<BranchEntity>,
    onDismiss: () -> Unit,
    onExportCategoryPdf: (category: SalesPdfCategory, yearMonth: String, exactDateIso: String?, branchCode: String?, shareDirectly: Boolean) -> Unit,
    onExportCsv: (shareDirectly: Boolean) -> Unit,
    onSaveBackupJson: () -> Unit,
    onShareBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf(SalesPdfCategory.MTD) }
    var selectedMonth by remember(availableMonths) {
        mutableStateOf(availableMonths.firstOrNull() ?: Formatters.yearMonthOf(Formatters.todayIsoManila()))
    }
    var selectedBranchCode by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavySurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Exports, PDF & Data Backup",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            // Category PDF Reports section (MTD, Daily Sales, Bestseller, Most Sold Qty)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavySurfaceElevated
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = CardYellow
                        )
                        Text(
                            text = "Export Report by Category (PDF)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    // Category selector chips (2 rows x 2)
                    SalesPdfCategory.entries.chunked(2).forEach { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCats.forEach { cat ->
                                val selected = selectedCategory == cat
                                val catAccent = when (cat) {
                                    SalesPdfCategory.MTD -> CardYellow
                                    SalesPdfCategory.DAILY_SALES -> CardLime
                                    SalesPdfCategory.BESTSELLER -> CardPink
                                    SalesPdfCategory.MOST_SOLD_QUANTITY -> CardMint
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCategory = cat },
                                    color = if (selected) catAccent else NavySurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) CardInk else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Month chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableMonths.take(6).forEach { ym ->
                            val selected = ym == selectedMonth
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedMonth = ym },
                                color = if (selected) CardYellow else NavySurface,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = Formatters.formatShortMonth(ym),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CardInk else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Branch scope chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val scopes: List<Pair<String?, String>> = listOf(null to "All Branches") +
                            branches.map { it.code to it.code }
                        scopes.forEach { (code, label) ->
                            val selected = selectedBranchCode == code
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedBranchCode = code },
                                color = if (selected) CardLime else NavySurface,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CardInk else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onExportCategoryPdf(selectedCategory, selectedMonth, null, selectedBranchCode, false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CardYellow,
                                contentColor = CardInk
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save PDF", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                onExportCategoryPdf(selectedCategory, selectedMonth, null, selectedBranchCode, true)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Share PDF", color = TextPrimary)
                        }
                    }
                }
            }

            // CSV Export
            ToolActionRow(
                icon = Icons.Outlined.TableChart,
                iconTint = CardLime,
                title = "Export Sales Data (CSV)",
                subtitle = "Spreadsheet-compatible sales & item breakdown",
                primaryButtonLabel = "Save CSV",
                secondaryButtonLabel = "Share",
                onPrimaryClick = {
                    onExportCsv(false)
                    onDismiss()
                },
                onSecondaryClick = {
                    onExportCsv(true)
                    onDismiss()
                }
            )

            // JSON Backup & Restore
            ToolActionRow(
                icon = Icons.Outlined.Backup,
                iconTint = CardPink,
                title = "JSON Backup & Restore",
                subtitle = "Safely back up or restore all branch sales records",
                primaryButtonLabel = "Backup JSON",
                secondaryButtonLabel = "Restore",
                onPrimaryClick = {
                    onSaveBackupJson()
                    onDismiss()
                },
                onSecondaryClick = {
                    onRestoreBackupJson()
                    onDismiss()
                }
            )

            TextButton(
                onClick = {
                    onShareBackupJson()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share JSON Backup File", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun ToolActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    primaryButtonLabel: String,
    secondaryButtonLabel: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavySurfaceElevated
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint)
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPrimaryClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = iconTint,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(primaryButtonLabel, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(secondaryButtonLabel, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
fun DeleteReportConfirmDialog(
    reportWithItems: DailyReportWithItems,
    branch: BranchEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Delete Daily Report?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                "Permanently delete the ${Formatters.formatDisplayDate(reportWithItems.report.reportDate)} report for ${branch.code} ${branch.shortName} (${Formatters.formatPeso(reportWithItems.report.totalAmountCentavos)})? Dashboard and MTD totals will recalculate automatically."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NegativeCoral,
                    contentColor = CardInk
                )
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun DeleteInventoryConfirmDialog(
    record: com.example.data.local.InventoryRecordEntity,
    branch: BranchEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Delete Inventory Record?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                "Delete inventory entry for ${record.productCode} on ${Formatters.formatDisplayDate(record.recordedDate)} (${branch.code} ${branch.shortName}: Past ${record.pastInventory} -> Actual ${record.newInventory}, Sold ${record.soldPcs} pcs)?"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NegativeCoral,
                    contentColor = CardInk
                )
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun DeleteProductConfirmDialog(
    product: com.example.data.local.ProductMasterEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Remove From Masterlist?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                "Remove ${product.productCode} (${product.description.ifBlank { "No description" }}) from the shared Product Masterlist? Existing historical sales and inventory logs will remain preserved."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NegativeCoral,
                    contentColor = CardInk
                )
            ) {
                Text("Remove", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector = Icons.Outlined.Description,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = NavySurface
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(NavySurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CardLime,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onActionClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardLime,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MandatorySupplierSelector(
    suppliers: List<SupplierEntity>,
    selectedSupplier: String,
    onSelectSupplier: (String) -> Unit,
    onAddSupplierClick: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SUPPLIER (REQUIRED) *",
                style = MaterialTheme.typography.labelSmall,
                color = if (selectedSupplier.isBlank()) CardYellow else TextSecondary,
                fontWeight = FontWeight.Bold
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddSupplierClick)
                    .testTag("${testTagPrefix}_add_supplier"),
                shape = RoundedCornerShape(8.dp),
                color = NavySurfaceElevated,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add supplier",
                        tint = CardLime,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Add Supplier",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardLime
                    )
                }
            }
        }

        val listToRender = suppliers.ifEmpty { SupplierCatalog.initialSuppliers() }
        listToRender.chunked(2).forEach { rowSuppliers ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowSuppliers.forEach { supplier ->
                    val normalizedName = SupplierCatalog.normalize(supplier.name)
                    val selected = SupplierCatalog.normalize(selectedSupplier) == normalizedName
                    val chipAccent = when (normalizedName) {
                        SupplierCatalog.SOHO_CONSOLIDATED_CORP -> CardMint
                        SupplierCatalog.ACCUPOINT_SYSTEM_INC -> CardPink
                        else -> CardYellow
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectSupplier(normalizedName) }
                            .testTag("${testTagPrefix}_${SupplierCatalog.shortLabel(normalizedName).lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) chipAccent else NavySurfaceElevated,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = CardInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = normalizedName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) CardInk else TextPrimary,
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowSuppliers.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AddSupplierDialog(
    onDismiss: () -> Unit,
    onConfirmAdd: (rawName: String, onError: (String) -> Unit, onSuccess: (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Add Custom Supplier", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Add another supplier company in addition to ACCUPOINT SYSTEM INC and SOHO CONSOLIDATED CORP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.uppercase()
                        errorText = null
                    },
                    label = { Text("Supplier Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CardLime,
                        unfocusedBorderColor = NavyBorder,
                        focusedLabelColor = CardLime,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_supplier_name_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = NegativeCoral
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmAdd(name, { err -> errorText = err }, { onDismiss() })
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardLime,
                    contentColor = CardInk
                ),
                modifier = Modifier.testTag("confirm_add_supplier_button")
            ) {
                Text("Add Supplier", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun DeleteDeliveryConfirmDialog(
    delivery: DeliveryRecordEntity,
    branch: BranchEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Delete Delivery (DR) Entry?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                "Delete DR ${delivery.drNumber} for ${delivery.productCode} (+${delivery.quantity} PCS) in ${branch.code} ${branch.shortName}? Deleting will subtract ${delivery.quantity} PCS back from branch stock."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NegativeCoral,
                    contentColor = CardInk
                )
            ) {
                Text("Delete & Revert", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
