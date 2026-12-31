package ir.hse.system.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer

/** گزارش‌های مدیریتی: آمار بازه‌ای، روند، تفکیک نوع/شدت و خروجی PDF/Excel */
@Composable
fun ReportsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: ReportsViewModel = viewModel(initializer = { ReportsViewModel(container) })
    val summary by vm.summary.collectAsState()
    val selected by vm.selected.collectAsState()
    val busy by vm.busy.collectAsState()
    val message by vm.message.collectAsState()
    val canExport by vm.canExportFlow.collectAsState()
    val context = LocalContext.current

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.exportPdf(context, uri)
    }
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(context, uri)
    }

    SectionScaffold(title = "گزارش‌های مدیریتی", onBack = onBack) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // انتخاب بازه
            Text("بازه گزارش", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                vm.rangeLabels.take(3).forEach { label ->
                    FilterChip(
                        selected = selected?.label == label,
                        onClick = { vm.selectByLabel(label) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                vm.rangeLabels.drop(3).forEach { label ->
                    FilterChip(
                        selected = selected?.label == label,
                        onClick = { vm.selectByLabel(label) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            summary?.let { s ->
                // خلاصه آماری
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.InsertChart, null, tint = HseColors.OrgBlue)
                            Spacer(Modifier.width(8.dp))
                            Text("خلاصه: ${s.label}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            if (s.trend != 0) {
                                StatusChip(
                                    (if (s.trend > 0) "↑ " else "↓ ") + JalaliDate.toFa(kotlin.math.abs(s.trend)) + "٪ نسبت به بازه قبل",
                                    if (s.trend > 0) HseColors.DangerRed else HseColors.SafetyGreen
                                )
                            }
                        }
                        SummaryRow("گزارش‌های HSE", s.hseReports.size)
                        SummaryRow("حوادث و شبه‌حوادث", s.incidents)
                        SummaryRow("اقدامات باز", s.openActions)
                        SummaryRow("اقدامات بسته‌شده", s.closedActions)
                        SummaryRow("شدت زیاد/بحرانی", s.highSeverity)
                        SummaryRow("رکوردهای بهداری", s.medicalCount)
                        SummaryRow("رکوردهای پدافند", s.defenseCount)
                        SummaryRow("رکوردهای محیط زیست", s.envCount)
                        SummaryRow("موارد باز محیط زیست", s.envOpen)
                        SummaryRow("چک‌لیست‌های تکمیل‌شده", s.checklists)
                        SummaryRow("چک‌لیست‌های تأییدشده", s.checklistsApproved)
                        SummaryRow("بازدیدهای آتش‌نشانی", s.fireInspections)
                        SummaryRow("نقص‌های آتش‌نشانی", s.fireFailures)
                        SummaryRow("اسناد جدید", s.documents)
                        SummaryRow("دستورالعمل‌های جدید", s.instructions)
                        SummaryRow("ارزیابی‌های ریسک FMEA", s.fmeaRisks)
                        SummaryRow("ریسک‌های FMEA با اولویت بالا", s.fmeaHigh)
                        SummaryRow("اقدامات باز FMEA", s.fmeaOpen)
                        SummaryRow("فعالیت‌های کاربران", s.logs)
                    }
                }

                // تفکیک اولویت اقدام ریسک‌های FMEA
                if (s.fmeaByAp.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تفکیک اولویت اقدام FMEA (AP)", style = MaterialTheme.typography.titleMedium)
                            val maxAp = s.fmeaByAp.values.max()
                            s.fmeaByAp.forEach { (key, count) ->
                                val ap = ActionPriority.from(key) ?: return@forEach
                                val color = when (ap) {
                                    ActionPriority.HIGH -> HseColors.DangerRed
                                    ActionPriority.MEDIUM -> HseColors.WarningOrange
                                    ActionPriority.LOW -> HseColors.SafetyGreen
                                }
                                BarRow("${ap.fa} (${ap.short})", count, maxAp, color)
                            }
                        }
                    }
                }

                // تفکیک بر اساس نوع
                if (s.byType.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تفکیک بر اساس نوع گزارش", style = MaterialTheme.typography.titleMedium)
                            s.byType.forEach { (type, count) ->
                                val name = ir.hse.system.core.data.model.HseReportType.from(type).fa
                                val max = s.byType.values.max()
                                BarRow(name, count, max, HseColors.OrgBlue)
                            }
                        }
                    }
                }

                // تفکیک بر اساس شدت
                if (s.bySeverity.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تفکیک بر اساس شدت", style = MaterialTheme.typography.titleMedium)
                            s.bySeverity.forEach { (sev, count) ->
                                val name = ir.hse.system.core.data.model.Severity.from(sev).fa
                                val color = ir.hse.system.core.designsystem.severityColor(sev)
                                val max = s.bySeverity.values.max()
                                BarRow(name, count, max, color)
                            }
                        }
                    }
                }

                // خروجی‌ها
                Text("خروجی و اشتراک‌گذاری", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { pdfPicker.launch("گزارش-HSE-${selected?.label ?: ""}.pdf") },
                        enabled = !busy && canExport,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                    Button(
                        onClick = { csvPicker.launch("گزارش-HSE-${selected?.label ?: ""}.csv") },
                        enabled = !busy && canExport,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Excel")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.share(context, "pdf") },
                        enabled = !busy && canExport,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اشتراک PDF")
                    }
                    OutlinedButton(
                        onClick = { vm.share(context, "csv") },
                        enabled = !busy && canExport,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اشتراک Excel")
                    }
                }
                if (!canExport) {
                    Text(
                        "خروجی گرفتن فقط برای نقش‌های دارای مجوز گزارش‌گیری فعال است",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (message.isNotBlank()) {
                    Text(message, color = if (message.startsWith("خطا")) MaterialTheme.colorScheme.error else HseColors.SafetyGreen)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: Int) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(JalaliDate.toFa(value), style = MaterialTheme.typography.titleMedium, color = HseColors.OrgBlue)
    }
}

@Composable
private fun BarRow(label: String, value: Int, max: Int, color: Color) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(JalaliDate.toFa(value), style = MaterialTheme.typography.bodySmall, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (max > 0) (value.toFloat() / max).coerceIn(0.05f, 1f) else 0f)
                    .fillMaxHeight()
                    .background(color.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            )
        }
    }
}
