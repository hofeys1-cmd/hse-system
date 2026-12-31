package ir.hse.system.ui.fmea

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaActionStatus
import ir.hse.system.core.data.model.FmeaRiskType
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.fmea.FmeaReference
import ir.hse.system.core.fmea.FmeaScoring
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import java.io.File

fun apColor(ap: ActionPriority): Color = when (ap) {
    ActionPriority.HIGH -> HseColors.DangerRed
    ActionPriority.MEDIUM -> HseColors.WarningOrange
    ActionPriority.LOW -> HseColors.SafetyGreen
}

fun apBg(ap: ActionPriority): Color = apColor(ap).copy(alpha = 0.12f)

fun fmeaStatusColor(status: FmeaActionStatus): Color = when (status) {
    FmeaActionStatus.OPEN -> HseColors.DangerRed
    FmeaActionStatus.IN_PROGRESS -> HseColors.WarningOrange
    FmeaActionStatus.DONE -> HseColors.SafetyGreen
}

fun riskTypeColor(type: FmeaRiskType): Color = when (type) {
    FmeaRiskType.SAFETY -> HseColors.OrgBlue
    FmeaRiskType.HEALTH -> HseColors.Violet
    FmeaRiskType.ENVIRONMENT -> HseColors.SafetyGreen
}

/** اشتراک‌گذاری فایل خروجی از طریق FileProvider */
fun shareFmeaFile(context: Context, file: File, mime: String, title: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }.onFailure {
        Toast.makeText(context, "فایل در حافظه برنامه ساخته شد: ${file.name}", Toast.LENGTH_LONG).show()
    }
}

/** صفحه ارزیابی ریسک FMEA: فهرست کاربرگ‌ها، شاخص‌ها، جستجو/فیلتر، جزئیات، خروجی رسمی PDF/CSV */
@Composable
fun FmeaScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: FmeaViewModel = viewModel(initializer = { FmeaViewModel(container) })
    val risks by vm.risks.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var filterAp by remember { mutableStateOf<ActionPriority?>(null) }
    var filterType by remember { mutableStateOf<FmeaRiskType?>(null) }
    var onlyOpenActions by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<FmeaRiskEntity?>(null) }
    var detailTarget by remember { mutableStateOf<FmeaRiskEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<FmeaRiskEntity?>(null) }
    var exporting by remember { mutableStateOf(false) }

    val filtered = remember(risks, query, filterAp, filterType, onlyOpenActions) {
        val q = PersianText.normalize(query.trim())
        risks.filter { r ->
            val okQuery = q.isEmpty() || PersianText.normalize(
                listOf(
                    r.worksheetNo, r.processStep, r.equipment, r.function, r.failureMode, r.failureEffect,
                    r.failureCause, r.environmentalAspect, r.environmentalImpact, r.responsiblePerson, r.assessorName
                ).joinToString(" ")
            ).contains(q)
            val ap = FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection)
            val okAp = filterAp == null || ap == filterAp
            val okType = filterType == null || filterType!!.name in r.riskTypeList
            val okOpen = !onlyOpenActions || FmeaActionStatus.from(r.actionStatus) != FmeaActionStatus.DONE
            okQuery && okAp && okType && okOpen
        }
    }
    val groups = remember(filtered) {
        filtered.groupBy { it.worksheetNo.trim() }.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    val highCount = risks.count { FmeaScoring.actionPriority(it.severity, it.occurrence, it.detection) == ActionPriority.HIGH }
    val significantCount = risks.count {
        FmeaRiskType.ENVIRONMENT.name in it.riskTypeList &&
            FmeaScoring.isEnvironmentalSignificant(it.riskTypeList, it.severity, it.occurrence, it.environmentalSignificant)
    }
    val openActionCount = risks.count { FmeaActionStatus.from(it.actionStatus) != FmeaActionStatus.DONE }

    fun exportPdf(rows: List<FmeaRiskEntity>, worksheetNo: String) {
        if (exporting || rows.isEmpty()) return
        exporting = true
        vm.exportPdf(worksheetNo, rows) { file ->
            exporting = false
            if (file == null) {
                Toast.makeText(context, "خطا در ساخت کاربرگ PDF", Toast.LENGTH_SHORT).show()
            } else {
                shareFmeaFile(context, file, "application/pdf", "کاربرگ رسمی FMEA${if (worksheetNo.isBlank()) "" else " — $worksheetNo"}")
            }
        }
    }

    fun exportCsv(rows: List<FmeaRiskEntity>) {
        if (rows.isEmpty()) return
        vm.exportCsv(rows) { file ->
            if (file == null) {
                Toast.makeText(context, "خطا در ساخت خروجی CSV", Toast.LENGTH_SHORT).show()
            } else {
                shareFmeaFile(context, file, "text/csv", "خروجی Excel کاربرگ FMEA")
            }
        }
    }

    SectionScaffold(
        title = "ارزیابی ریسک FMEA",
        subtitle = "روش AIAG-VDA 2019 — ایمنی، بهداشت و محیط زیست",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showGuide = true }) {
                Icon(Icons.Rounded.MenuBook, "راهنمای استاندارد FMEA")
            }
            if (canEdit) {
                IconButton(onClick = { showCreate = true }) {
                    Icon(Icons.Rounded.Add, "افزودن ردیف FMEA")
                }
            }
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FmeaKpi("کل ردیف‌ها", risks.size, Icons.Rounded.FactCheck, HseColors.OrgBlue, Modifier.weight(1f))
                    FmeaKpi("اولویت بالا", highCount, Icons.Rounded.PriorityHigh, HseColors.DangerRed, Modifier.weight(1f))
                    FmeaKpi("جنبه مهم", significantCount, Icons.Rounded.Eco, HseColors.SafetyGreen, Modifier.weight(1f))
                    FmeaKpi("اقدام باز", openActionCount, Icons.Rounded.PendingActions, HseColors.WarningOrange, Modifier.weight(1f))
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("جستجو در کاربرگ، تجهیز، حالت خرابی...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, null) }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = filterAp == null, onClick = { filterAp = null }, label = { Text("همه اولویت‌ها") })
                    ActionPriority.entries.forEach { ap ->
                        FilterChip(
                            selected = filterAp == ap,
                            onClick = { filterAp = if (filterAp == ap) null else ap },
                            label = { Text("${ap.fa} (${ap.short})") }
                        )
                    }
                    FilterChip(
                        selected = onlyOpenActions,
                        onClick = { onlyOpenActions = !onlyOpenActions },
                        label = { Text("فقط اقدام باز") }
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("همه حوزه‌ها") })
                    FmeaRiskType.entries.forEach { t ->
                        FilterChip(
                            selected = filterType == t,
                            onClick = { filterType = if (filterType == t) null else t },
                            label = { Text(t.fa) }
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val nos = filtered.map { it.worksheetNo.trim() }.filter { it.isNotBlank() }.distinct()
                            exportPdf(filtered, if (nos.size == 1) nos.first() else "")
                        },
                        enabled = filtered.isNotEmpty() && !exporting,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("کاربرگ رسمی PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { exportCsv(filtered) },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.TableChart, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("خروجی Excel (CSV)", maxLines = 1)
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        if (risks.isEmpty())
                            "هنوز ردیف ارزیابی ریسکی ثبت نشده است.\nبا دکمه + ردیف جدید اضافه کنید یا از همیار هوشمند FMEA کمک بگیرید."
                        else "موردی با فیلترهای انتخاب‌شده یافت نشد.",
                        icon = Icons.Rounded.FactCheck
                    )
                }
            } else {
                groups.forEach { (no, rows) ->
                    item(key = "header_$no") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, null, tint = HseColors.OrgBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "کاربرگ ${no.ifBlank { "بدون شماره" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = HseColors.DarkBlue,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${PersianText.fa(rows.size)} ردیف",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { exportPdf(rows, no) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.PictureAsPdf, "خروجی PDF کاربرگ", tint = HseColors.DangerRed, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    items(rows, key = { it.id }) { r ->
                        RiskCard(r) { detailTarget = r }
                    }
                }
            }
            item {
                Text(
                    "مبنای روش: AIAG-VDA FMEA Handbook 2019 · IEC 60812:2018 · ISO 31000 · ISO 45001 · ISO 14001 — اولویت اقدام (AP) ملاک اصلی است و RPN شاخص مکمل است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showGuide) FmeaGuideDialog(onDismiss = { showGuide = false })

    if (showCreate || editTarget != null) {
        val aiConfig by vm.aiConfig.collectAsState()
        val aiState by vm.aiState.collectAsState()
        val editing = editTarget
        FmeaFormDialog(
            existing = editing,
            suggestedWorksheetNo = suggestWorksheetNo(risks),
            existingWorksheetNos = risks.map { it.worksheetNo.trim() }.filter { it.isNotBlank() }.distinct(),
            defaultAssessor = vm.user.value?.fullName.orEmpty(),
            aiConfig = aiConfig,
            aiState = aiState,
            onRequestAi = { vm.requestAi(it) },
            onResetAi = { vm.resetAi() },
            onSetAiMode = { vm.setAiMode(it) },
            onSave = { draft ->
                vm.save(draft, editing)
                editTarget = null
                showCreate = false
            },
            onDismiss = {
                vm.resetAi()
                editTarget = null
                showCreate = false
            }
        )
    }

    detailTarget?.let { risk ->
        FmeaDetailDialog(
            risk = risk,
            canEdit = canEdit,
            onDismiss = { detailTarget = null },
            onEdit = {
                detailTarget = null
                editTarget = risk
            },
            onDelete = {
                detailTarget = null
                deleteTarget = risk
            },
            onPdf = {
                val sameNo = risks.filter { it.worksheetNo.trim() == risk.worksheetNo.trim() }
                exportPdf(if (sameNo.isNotEmpty()) sameNo else listOf(risk), risk.worksheetNo.trim())
            },
            onCsv = { exportCsv(listOf(risk)) }
        )
    }

    deleteTarget?.let { risk ->
        ConfirmDialog(
            title = "حذف ردیف FMEA",
            message = "ردیف «${risk.failureMode}» از کاربرگ ${risk.worksheetNo.ifBlank { "بدون شماره" }} حذف شود؟ این مورد به سطل بازیافت منتقل می‌شود و تا ۳۰ روز قابل بازیابی است.",
            confirmText = "حذف",
            danger = true,
            onConfirm = {
                vm.delete(risk)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

/** پیشنهاد شماره کاربرگ بعدی برای سال جاری */
fun suggestWorksheetNo(risks: List<FmeaRiskEntity>): String {
    val year = JalaliDate.fromMillis(System.currentTimeMillis()).year
    val prefix = "FMEA-$year-"
    val maxSeq = risks.mapNotNull { it.worksheetNo.trim().removePrefix(prefix).toIntOrNull() }.maxOrNull() ?: 0
    return prefix + (maxSeq + 1).toString().padStart(2, '0')
}

@Composable
private fun FmeaKpi(label: String, value: Int, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.height(4.dp))
            Text(
                PersianText.fa(value), color = HseColors.DarkBlue, fontSize = 17.sp,
                fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
            )
            Text(
                label, color = HseColors.TextSecondary, fontSize = 10.sp,
                fontFamily = Vazirmatn, maxLines = 1, softWrap = false
            )
        }
    }
}

@Composable
fun ApBadge(ap: ActionPriority, modifier: Modifier = Modifier, size: Int = 42) {
    Box(
        modifier = modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(apBg(ap)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ap.short, color = apColor(ap), fontWeight = FontWeight.Bold, fontSize = if (size >= 42) 18.sp else 14.sp, fontFamily = Vazirmatn)
        }
    }
}

@Composable
private fun RiskCard(risk: FmeaRiskEntity, onClick: () -> Unit) {
    val ap = FmeaScoring.actionPriority(risk.severity, risk.occurrence, risk.detection)
    val types = risk.riskTypeList.mapNotNull { FmeaRiskType.from(it) }
    val hasEnv = FmeaRiskType.ENVIRONMENT in types
    val envSig = hasEnv && FmeaScoring.isEnvironmentalSignificant(risk.riskTypeList, risk.severity, risk.occurrence, risk.environmentalSignificant)
    val status = FmeaActionStatus.from(risk.actionStatus)
    val residualAp = risk.residualActionPriority?.let { ActionPriority.from(it) }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                ApBadge(ap)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        risk.failureMode.ifBlank { "بدون عنوان" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOf(
                            if (risk.worksheetNo.isNotBlank()) "کاربرگ ${risk.worksheetNo}" else "",
                            risk.processStep, risk.equipment
                        ).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                types.forEach { t -> StatusChip(t.fa, riskTypeColor(t)) }
                if (envSig) StatusChip("جنبه مهم زیست‌محیطی", HseColors.DangerRed)
                StatusChip(status.fa, fmeaStatusColor(status))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RiskMetric("S", PersianText.fa(risk.severity), HseColors.TextPrimary, Modifier.weight(1f))
                RiskMetric("O", PersianText.fa(risk.occurrence), HseColors.TextPrimary, Modifier.weight(1f))
                RiskMetric("D", PersianText.fa(risk.detection), HseColors.TextPrimary, Modifier.weight(1f))
                RiskMetric("RPN", PersianText.fa(risk.rpn), HseColors.DarkBlue, Modifier.weight(1.1f))
                RiskMetric("اولویت ${ap.fa}", ap.short, apColor(ap), Modifier.weight(1.3f), bg = apBg(ap))
            }
            if (risk.recommendedAction.isNotBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.BuildCircle, null, tint = HseColors.OrgBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "اقدام: ${risk.recommendedAction}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            val meta = listOf(
                risk.responsiblePerson.takeIf { it.isNotBlank() }?.let { "مسئول: $it" } ?: "",
                if (risk.targetDate > 0) "مهلت: ${JalaliDate.short(risk.targetDate)}" else ""
            ).filter { it.isNotBlank() }.joinToString(" • ")
            if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val resRpn = risk.residualRpn
            if (resRpn != null && residualAp != null) {
                Text(
                    "ریسک باقیمانده: RPN ${PersianText.fa(risk.rpn)} ← ${PersianText.fa(resRpn)} • اولویت ${residualAp.fa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = apColor(residualAp),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RiskMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier, bg: Color = HseColors.SurfaceSoft) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = Vazirmatn, maxLines = 1)
        Text(label, color = HseColors.TextSecondary, fontSize = 9.sp, fontFamily = Vazirmatn, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun DetailSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = HseColors.OrgBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = HseColors.DarkBlue)
            }
            HorizontalDivider(color = HseColors.FieldBorder)
            content()
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    if (value.isBlank()) return
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = HseColors.OrgBlue)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FmeaDetailDialog(
    risk: FmeaRiskEntity,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPdf: () -> Unit,
    onCsv: () -> Unit
) {
    val ap = FmeaScoring.actionPriority(risk.severity, risk.occurrence, risk.detection)
    val types = risk.riskTypeList.mapNotNull { FmeaRiskType.from(it) }
    val hasEnv = FmeaRiskType.ENVIRONMENT in types
    val envSig = hasEnv && FmeaScoring.isEnvironmentalSignificant(risk.riskTypeList, risk.severity, risk.occurrence, risk.environmentalSignificant)
    val status = FmeaActionStatus.from(risk.actionStatus)
    val residualAp = risk.residualActionPriority?.let { ActionPriority.from(it) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Assignment, null, tint = HseColors.OrgBlue)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("کاربرگ رسمی FMEA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "شماره کاربرگ: ${risk.worksheetNo.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "بستن") }
                }
                HorizontalDivider(color = HseColors.FieldBorder)
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // کارت اولویت اقدام
                    Surface(color = apBg(ap), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            ApBadge(ap, size = 48)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    FmeaReference.apLabel(ap),
                                    color = apColor(ap), fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "RPN = S×O×D = ${PersianText.fa(risk.severity)}×${PersianText.fa(risk.occurrence)}×${PersianText.fa(risk.detection)} = ${PersianText.fa(risk.rpn)}",
                                    style = MaterialTheme.typography.bodySmall, color = HseColors.TextPrimary
                                )
                                Text(FmeaReference.apGuidance(ap), style = MaterialTheme.typography.bodySmall, color = HseColors.TextSecondary)
                            }
                        }
                    }

                    DetailSection("شناسایی و ساختار (گام‌های ۱ تا ۳)", Icons.Rounded.AccountTree) {
                        DetailField("گام فرایند / واحد", risk.processStep)
                        DetailField("تجهیز / خط", risk.equipment)
                        DetailField("وظیفه / کارکرد", risk.function)
                    }

                    DetailSection("تحلیل خرابی و امتیازدهی (گام‌های ۴ و ۵)", Icons.Rounded.ReportProblem) {
                        DetailField("حالت خرابی", risk.failureMode)
                        DetailField("اثر خرابی", risk.failureEffect)
                        DetailField(
                            "شدت (S)",
                            "${PersianText.fa(risk.severity)} — ${FmeaReference.severityTitle(risk.severity)}"
                        )
                        DetailField("علت خرابی", risk.failureCause)
                        DetailField(
                            "وقوع (O)",
                            "${PersianText.fa(risk.occurrence)} — ${FmeaReference.occurrenceTitle(risk.occurrence)}"
                        )
                        DetailField("کنترل پیشگیرانه فعلی", risk.preventionControl)
                        DetailField("کنترل کشفی فعلی", risk.detectionControl)
                        DetailField(
                            "کشف (D)",
                            "${PersianText.fa(risk.detection)} — ${FmeaReference.detectionTitle(risk.detection)}"
                        )
                    }

                    DetailSection("حوزه‌های ریسک", Icons.Rounded.Category) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            types.forEach { t -> StatusChip(t.fa, riskTypeColor(t)) }
                        }
                    }

                    if (hasEnv) {
                        DetailSection("جنبه زیست‌محیطی و ارزیابی اهمیت (ISO 14001)", Icons.Rounded.Eco) {
                            DetailField("دسته جنبه", risk.aspectCategory)
                            DetailField("جنبه زیست‌محیطی", risk.environmentalAspect)
                            DetailField("پیامد زیست‌محیطی", risk.environmentalImpact)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("جنبه مهم؟ ", style = MaterialTheme.typography.labelSmall, color = HseColors.OrgBlue)
                                StatusChip(if (envSig) "بله — جنبه مهم" else "خیر", if (envSig) HseColors.DangerRed else HseColors.SafetyGreen)
                            }
                            DetailField(
                                "معیار اهمیت",
                                risk.environmentalCriteria.ifBlank {
                                    FmeaScoring.environmentalCriteriaText(risk.riskTypeList, risk.severity, risk.occurrence, envSig)
                                }
                            )
                        }
                    }

                    DetailSection("برنامه اقدام و بهینه‌سازی (گام ۶)", Icons.Rounded.Build) {
                        DetailField("اقدام اصلاحی پیشنهادی", risk.recommendedAction)
                        DetailField("مسئول اقدام", risk.responsiblePerson)
                        DetailField("مهلت اقدام", if (risk.targetDate > 0) JalaliDate.numeric(risk.targetDate) else "")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("وضعیت اقدام: ", style = MaterialTheme.typography.labelSmall, color = HseColors.OrgBlue)
                            StatusChip(status.fa, fmeaStatusColor(status))
                        }
                        DetailField("اقدام انجام‌شده", risk.actionTaken)
                    }

                    DetailSection("ریسک باقیمانده پس از اقدام", Icons.Rounded.TrendingDown) {
                        val resRpn = risk.residualRpn
                        if (resRpn != null && residualAp != null) {
                            DetailField(
                                "امتیازدهی مجدد",
                                "S′=${PersianText.fa(risk.residualSeverity)} · O′=${PersianText.fa(risk.residualOccurrence)} · D′=${PersianText.fa(risk.residualDetection)}"
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("RPN باقیمانده: ${PersianText.fa(resRpn)}  ", style = MaterialTheme.typography.bodyMedium)
                                StatusChip("اولویت ${residualAp.fa} (${residualAp.short})", apColor(residualAp))
                            }
                            val drop = if (risk.rpn > 0) ((risk.rpn - resRpn) * 100) / risk.rpn else 0
                            Text(
                                "کاهش RPN: ${PersianText.fa(drop.coerceAtLeast(0))}٪",
                                style = MaterialTheme.typography.bodySmall, color = HseColors.SafetyGreen, fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                "امتیازهای ریسک باقیمانده (S′/O′/D′) هنوز ثبت نشده است.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DetailSection("اطلاعات سند (گام ۷)", Icons.Rounded.Badge) {
                        DetailField("ارزیاب", risk.assessorName)
                        DetailField("تیم ارزیابی", risk.teamMembers)
                        DetailField("تاریخ ارزیابی", if (risk.assessmentDate > 0) JalaliDate.numeric(risk.assessmentDate) else "")
                        DetailField("ثبت‌کننده", risk.createdBy)
                        DetailField("آخرین ویرایش", JalaliDate.dateTime(risk.updatedAt))
                        if (risk.remarks.isNotBlank()) DetailField("ملاحظات", risk.remarks)
                    }
                }
                HorizontalDivider(color = HseColors.FieldBorder)
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onPdf, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("کاربرگ رسمی PDF")
                        }
                        OutlinedButton(onClick = onCsv, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.TableChart, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروجی CSV")
                        }
                    }
                    if (canEdit) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ویرایش")
                            }
                            TextButton(
                                onClick = onDelete,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColors(contentColor = HseColors.DangerRed)
                            ) {
                                Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حذف")
                            }
                        }
                    }
                }
            }
        }
    }
}
