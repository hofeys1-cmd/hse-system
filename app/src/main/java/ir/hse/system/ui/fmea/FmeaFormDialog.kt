package ir.hse.system.ui.fmea

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaActionStatus
import ir.hse.system.core.data.model.FmeaRiskType
import ir.hse.system.core.data.model.SyncState
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.fmea.FmeaAiConfig
import ir.hse.system.core.fmea.FmeaAiInput
import ir.hse.system.core.fmea.FmeaAiMode
import ir.hse.system.core.fmea.FmeaAiSuggestion
import ir.hse.system.core.fmea.FmeaReference
import ir.hse.system.core.fmea.FmeaScoring
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText

/** حالت فرم ردیف FMEA (امتیاز صفر یعنی انتخاب نشده) */
data class FmeaForm(
    val worksheetNo: String = "",
    val processStep: String = "",
    val equipment: String = "",
    val function: String = "",
    val failureMode: String = "",
    val failureEffect: String = "",
    val riskTypes: Set<FmeaRiskType> = setOf(FmeaRiskType.SAFETY),
    val severity: Int = 0,
    val failureCause: String = "",
    val occurrence: Int = 0,
    val preventionControl: String = "",
    val detectionControl: String = "",
    val detection: Int = 0,
    val aspectCategory: String = "",
    val environmentalAspect: String = "",
    val environmentalImpact: String = "",
    val envSignificantManual: Boolean? = null,
    val environmentalCriteria: String = "",
    val recommendedAction: String = "",
    val responsiblePerson: String = "",
    val targetDate: Long = 0L,
    val actionStatus: FmeaActionStatus = FmeaActionStatus.OPEN,
    val actionTaken: String = "",
    val residualSeverity: Int = 0,
    val residualOccurrence: Int = 0,
    val residualDetection: Int = 0,
    val remarks: String = "",
    val assessorName: String = "",
    val teamMembers: String = "",
    val assessmentDate: Long = System.currentTimeMillis()
)

fun FmeaRiskEntity.toForm(): FmeaForm {
    val types = riskTypeList.mapNotNull { FmeaRiskType.from(it) }.toSet().ifEmpty { setOf(FmeaRiskType.SAFETY) }
    val hasEnv = FmeaRiskType.ENVIRONMENT in types
    val autoSig = FmeaScoring.suggestedEnvironmentalSignificance(riskTypeList, severity, occurrence)
    val manual = if (hasEnv && environmentalSignificant != autoSig) environmentalSignificant else null
    val autoCriteria = if (hasEnv) {
        FmeaScoring.environmentalCriteriaText(riskTypeList, severity, occurrence, environmentalSignificant)
    } else ""
    return FmeaForm(
        worksheetNo = worksheetNo, processStep = processStep, equipment = equipment, function = function,
        failureMode = failureMode, failureEffect = failureEffect, riskTypes = types,
        severity = severity, failureCause = failureCause, occurrence = occurrence,
        preventionControl = preventionControl, detectionControl = detectionControl, detection = detection,
        aspectCategory = aspectCategory, environmentalAspect = environmentalAspect,
        environmentalImpact = environmentalImpact, envSignificantManual = manual,
        environmentalCriteria = if (environmentalCriteria == autoCriteria) "" else environmentalCriteria,
        recommendedAction = recommendedAction, responsiblePerson = responsiblePerson,
        targetDate = targetDate, actionStatus = FmeaActionStatus.from(actionStatus), actionTaken = actionTaken,
        residualSeverity = residualSeverity.takeIf { it in 1..10 } ?: 0,
        residualOccurrence = residualOccurrence.takeIf { it in 1..10 } ?: 0,
        residualDetection = residualDetection.takeIf { it in 1..10 } ?: 0,
        remarks = remarks, assessorName = assessorName, teamMembers = teamMembers,
        assessmentDate = assessmentDate.takeIf { it > 0 } ?: System.currentTimeMillis()
    )
}

fun FmeaForm.validate(): String? {
    if (failureMode.isBlank()) return "حالت خرابی الزامی است."
    if (riskTypes.isEmpty()) return "حداقل یک حوزه ریسک (ایمنی، بهداشت یا محیط زیست) انتخاب کنید."
    if (!FmeaScoring.isValidRating(severity) || !FmeaScoring.isValidRating(occurrence) || !FmeaScoring.isValidRating(detection)) {
        return "امتیاز شدت (S)، وقوع (O) و کشف (D) باید هر سه بین ۱ تا ۱۰ انتخاب شوند."
    }
    val residualAny = residualSeverity > 0 || residualOccurrence > 0 || residualDetection > 0
    if (residualAny && !(FmeaScoring.isValidRating(residualSeverity) &&
            FmeaScoring.isValidRating(residualOccurrence) && FmeaScoring.isValidRating(residualDetection))
    ) {
        return "برای ریسک باقیمانده، هر سه امتیاز S′/O′/D′ را کامل انتخاب کنید یا همه را خالی بگذارید."
    }
    if (FmeaRiskType.ENVIRONMENT in riskTypes && environmentalAspect.isBlank()) {
        return "برای حوزه محیط زیست، جنبه زیست‌محیطی را وارد کنید."
    }
    return null
}

fun FmeaForm.toEntity(existing: FmeaRiskEntity?): FmeaRiskEntity {
    val types = riskTypes.map { it.name }
    val hasEnv = FmeaRiskType.ENVIRONMENT in riskTypes
    val s = severity.coerceIn(1, 10)
    val o = occurrence.coerceIn(1, 10)
    val d = detection.coerceIn(1, 10)
    val significant = if (hasEnv) {
        envSignificantManual ?: FmeaScoring.suggestedEnvironmentalSignificance(types, s, o)
    } else false
    val autoCriteria = if (hasEnv) FmeaScoring.environmentalCriteriaText(types, s, o, significant) else ""
    val customCriteria = environmentalCriteria.trim()
    val criteria = if (!hasEnv) "" else customCriteria.ifBlank { autoCriteria }
    return FmeaRiskEntity(
        id = existing?.id.orEmpty(),
        worksheetNo = worksheetNo.trim(),
        processStep = processStep.trim(),
        equipment = equipment.trim(),
        function = function.trim(),
        failureMode = failureMode.trim(),
        failureEffect = failureEffect.trim(),
        severity = s,
        failureCause = failureCause.trim(),
        occurrence = o,
        preventionControl = preventionControl.trim(),
        detectionControl = detectionControl.trim(),
        detection = d,
        riskTypes = types.joinToString(","),
        aspectCategory = if (hasEnv) aspectCategory.trim() else "",
        environmentalAspect = if (hasEnv) environmentalAspect.trim() else "",
        environmentalImpact = if (hasEnv) environmentalImpact.trim() else "",
        environmentalSignificant = significant,
        environmentalCriteria = criteria,
        recommendedAction = recommendedAction.trim(),
        responsiblePerson = responsiblePerson.trim(),
        targetDate = targetDate,
        actionStatus = actionStatus.name,
        actionTaken = actionTaken.trim(),
        residualSeverity = residualSeverity.takeIf { it in 1..10 } ?: 0,
        residualOccurrence = residualOccurrence.takeIf { it in 1..10 } ?: 0,
        residualDetection = residualDetection.takeIf { it in 1..10 } ?: 0,
        remarks = remarks.trim(),
        assessorName = assessorName.trim(),
        teamMembers = teamMembers.trim(),
        assessmentDate = assessmentDate,
        createdAt = existing?.createdAt ?: 0L,
        updatedAt = System.currentTimeMillis(),
        createdBy = existing?.createdBy.orEmpty(),
        syncState = existing?.syncState ?: SyncState.PENDING.name,
        version = existing?.version ?: 1
    )
}

fun FmeaForm.toAiInput(): FmeaAiInput = FmeaAiInput(
    worksheetNo = worksheetNo, processStep = processStep, equipment = equipment, function = function,
    failureMode = failureMode, failureEffect = failureEffect, failureCause = failureCause,
    riskTypes = riskTypes.map { it.name }, severity = severity, occurrence = occurrence, detection = detection,
    preventionControl = preventionControl, detectionControl = detectionControl,
    aspectCategory = aspectCategory, environmentalAspect = environmentalAspect,
    environmentalImpact = environmentalImpact, remarks = remarks
)

/** اعمال پیشنهاد همیار در فرم (فقط پس از تأیید صریح کاربر فراخوانی می‌شود) */
fun FmeaForm.applySuggestion(s: FmeaAiSuggestion): FmeaForm {
    val newTypes = s.riskTypes.mapNotNull { FmeaRiskType.from(it) }.toSet().ifEmpty { riskTypes }
    val hasEnv = FmeaRiskType.ENVIRONMENT in newTypes
    return copy(
        riskTypes = newTypes,
        failureMode = s.failureMode.ifBlank { failureMode },
        failureEffect = s.failureEffect.ifBlank { failureEffect },
        failureCause = s.failureCause.ifBlank { failureCause },
        severity = s.severity.takeIf { it in 1..10 } ?: severity,
        occurrence = s.occurrence.takeIf { it in 1..10 } ?: occurrence,
        detection = s.detection.takeIf { it in 1..10 } ?: detection,
        preventionControl = s.preventionControl.ifBlank { preventionControl },
        detectionControl = s.detectionControl.ifBlank { detectionControl },
        recommendedAction = s.recommendedAction.ifBlank { recommendedAction },
        responsiblePerson = s.responsibleRole.ifBlank { responsiblePerson },
        targetDate = if (targetDate == 0L && s.targetDays > 0) {
            System.currentTimeMillis() + s.targetDays.toLong() * 24L * 60L * 60L * 1000L
        } else targetDate,
        aspectCategory = if (hasEnv) s.aspectCategory.ifBlank { aspectCategory } else aspectCategory,
        environmentalAspect = if (hasEnv) s.environmentalAspect.ifBlank { environmentalAspect } else environmentalAspect,
        environmentalImpact = if (hasEnv) s.environmentalImpact.ifBlank { environmentalImpact } else environmentalImpact,
        envSignificantManual = if (hasEnv) s.environmentalSignificant else envSignificantManual
    )
}

@Composable
fun FmeaFormDialog(
    existing: FmeaRiskEntity?,
    suggestedWorksheetNo: String,
    existingWorksheetNos: List<String>,
    defaultAssessor: String,
    aiConfig: FmeaAiConfig,
    aiState: FmeaAiUiState,
    onRequestAi: (FmeaAiInput) -> Unit,
    onResetAi: () -> Unit,
    onSetAiMode: (FmeaAiMode) -> Unit,
    onSave: (FmeaRiskEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var form by remember(existing?.id) {
        mutableStateOf(
            existing?.toForm() ?: FmeaForm(
                worksheetNo = suggestedWorksheetNo,
                assessorName = defaultAssessor,
                assessmentDate = System.currentTimeMillis()
            )
        )
    }
    var error by remember { mutableStateOf("") }
    var showAssistant by remember { mutableStateOf(false) }

    val hasAiText = listOf(
        form.processStep, form.equipment, form.function, form.failureMode, form.failureEffect, form.failureCause
    ).any { it.isNotBlank() }
    val ratingsReady = FmeaScoring.isValidRating(form.severity) &&
        FmeaScoring.isValidRating(form.occurrence) && FmeaScoring.isValidRating(form.detection)
    val ap = if (ratingsReady) FmeaScoring.actionPriority(form.severity, form.occurrence, form.detection) else null
    val rpn = if (ratingsReady) FmeaScoring.rpn(form.severity, form.occurrence, form.detection) else null
    val hasEnv = FmeaRiskType.ENVIRONMENT in form.riskTypes
    val typeNames = form.riskTypes.map { it.name }
    val sForEnv = form.severity.coerceIn(1, 10)
    val oForEnv = form.occurrence.coerceIn(1, 10)
    val autoSig = FmeaScoring.suggestedEnvironmentalSignificance(typeNames, sForEnv, oForEnv)
    val envSig = if (hasEnv) (form.envSignificantManual ?: autoSig) else false
    val autoCriteria = if (hasEnv) FmeaScoring.environmentalCriteriaText(typeNames, sForEnv, oForEnv, envSig) else ""
    val residualReady = FmeaScoring.isValidRating(form.residualSeverity) &&
        FmeaScoring.isValidRating(form.residualOccurrence) && FmeaScoring.isValidRating(form.residualDetection)
    val residualAny = form.residualSeverity > 0 || form.residualOccurrence > 0 || form.residualDetection > 0

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "بستن") }
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (existing == null) "افزودن ردیف FMEA" else "ویرایش ردیف FMEA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "کاربرگ رسمی AIAG-VDA — ایمنی، بهداشت و محیط زیست",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showAssistant = true }) {
                            Icon(Icons.Rounded.AutoAwesome, "همیار هوشمند FMEA", tint = HseColors.SafetyGreen)
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // کارت همیار هوشمند
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = HseColors.DarkBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(CircleShape).background(HseColors.BrightGreen.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.AutoAwesome, null, tint = HseColors.BrightGreenSoft, modifier = Modifier.size(22.dp)) }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("همیار هوشمند FMEA", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "حالت فعلی: ${aiConfig.modeEnum.fa}",
                                        color = Color.White.copy(alpha = 0.82f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        "پیشنهادها فقط با تأیید شما در فرم اعمال می‌شوند.",
                                        color = Color.White.copy(alpha = 0.68f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Button(
                                onClick = { showAssistant = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = HseColors.BrightGreen, contentColor = HseColors.DarkBlue)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("دریافت پیشنهاد از همیار ارزیابی ریسک", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // ۱. شناسایی و ساختار
                    FormSection("۱. شناسایی و ساختار", Icons.Rounded.AccountTree) {
                        HseTextField(
                            value = form.worksheetNo,
                            onValueChange = { form = form.copy(worksheetNo = it) },
                            label = "شماره کاربرگ",
                            leading = Icons.Rounded.Tag
                        )
                        if (existingWorksheetNos.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("کاربرگ‌های موجود:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                existingWorksheetNos.forEach { no ->
                                    AssistChip(onClick = { form = form.copy(worksheetNo = no) }, label = { Text(no) })
                                }
                            }
                        }
                        HseTextField(
                            value = form.processStep,
                            onValueChange = { form = form.copy(processStep = it) },
                            label = "گام فرایند / واحد (مثال: کوره قوس الکتریکی)"
                        )
                        HseTextField(
                            value = form.equipment,
                            onValueChange = { form = form.copy(equipment = it) },
                            label = "تجهیز / خط (مثال: EAF، جرثقیل سقفی)"
                        )
                        HseTextField(
                            value = form.function,
                            onValueChange = { form = form.copy(function = it) },
                            label = "وظیفه / کارکرد (مثال: ذوب و تصفیه مذاب)"
                        )
                    }

                    // ۲. تحلیل خرابی و امتیازدهی
                    FormSection("۲. تحلیل خرابی و امتیازدهی", Icons.Rounded.ReportProblem) {
                        HseTextField(
                            value = form.failureMode,
                            onValueChange = { form = form.copy(failureMode = it) },
                            label = "حالت خرابی * (چه چیزی می‌تواند خراب شود؟)",
                            minLines = 2, singleLine = false
                        )
                        HseTextField(
                            value = form.failureEffect,
                            onValueChange = { form = form.copy(failureEffect = it) },
                            label = "اثر خرابی (پیامد بر ایمنی، بهداشت، محیط زیست و تولید)",
                            minLines = 2, singleLine = false
                        )
                        RatingSelector(
                            label = "شدت پیامد (S)",
                            hint = "بدترین پیامد قابل تصور را از ۱ (ناچیز) تا ۱۰ (فاجعه‌بار) انتخاب کنید.",
                            value = form.severity,
                            color = HseColors.DangerRed,
                            titles = { FmeaReference.severityTitle(it) },
                            descriptions = { level -> FmeaReference.severityTitle(level) },
                            onChange = { form = form.copy(severity = it) }
                        )
                        HseTextField(
                            value = form.failureCause,
                            onValueChange = { form = form.copy(failureCause = it) },
                            label = "علت خرابی (چرا ممکن است رخ دهد؟)",
                            minLines = 2, singleLine = false
                        )
                        RatingSelector(
                            label = "وقوع (O)",
                            hint = "بسامد/احتمال رخداد علت خرابی را از ۱ (عملاً غیرممکن) تا ۱۰ (بسیار بالا) انتخاب کنید.",
                            value = form.occurrence,
                            color = HseColors.WarningOrange,
                            titles = { FmeaReference.occurrenceTitle(it) },
                            descriptions = { level -> FmeaReference.occurrenceTitle(level) },
                            onChange = { form = form.copy(occurrence = it) }
                        )
                        HseTextField(
                            value = form.preventionControl,
                            onValueChange = { form = form.copy(preventionControl = it) },
                            label = "کنترل پیشگیرانه فعلی (اقدامات جلوگیری از وقوع علت)",
                            minLines = 2, singleLine = false
                        )
                        HseTextField(
                            value = form.detectionControl,
                            onValueChange = { form = form.copy(detectionControl = it) },
                            label = "کنترل کشفی فعلی (چگونه پیش از بروز پیامد کشف می‌شود؟)",
                            minLines = 2, singleLine = false
                        )
                        RatingSelector(
                            label = "کشف (D)",
                            hint = "توان کنترل‌های فعلی در کشف را از ۱ (تقریباً مطمئن) تا ۱۰ (عدم کشف) انتخاب کنید.",
                            value = form.detection,
                            color = HseColors.OrgBlue,
                            titles = { FmeaReference.detectionTitle(it) },
                            descriptions = { level -> FmeaReference.detectionTitle(level) },
                            onChange = { form = form.copy(detection = it) }
                        )
                        if (ap != null && rpn != null) {
                            Surface(color = apBg(ap), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ApBadge(ap, size = 44)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(FmeaReference.apLabel(ap), color = apColor(ap), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "RPN = ${PersianText.fa(form.severity)}×${PersianText.fa(form.occurrence)}×${PersianText.fa(form.detection)} = ${PersianText.fa(rpn)}",
                                            style = MaterialTheme.typography.bodySmall, color = HseColors.TextPrimary
                                        )
                                        Text(FmeaReference.apGuidance(ap), style = MaterialTheme.typography.labelSmall, color = HseColors.TextSecondary)
                                    }
                                }
                            }
                        } else {
                            Surface(color = HseColors.SurfaceSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "برای محاسبه اولویت اقدام (AP) و RPN، امتیازهای شدت، وقوع و کشف را انتخاب کنید.",
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // ۳. حوزه‌های ریسک و جنبه زیست‌محیطی
                    FormSection("۳. حوزه‌های ریسک و جنبه زیست‌محیطی", Icons.Rounded.Category) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FmeaRiskType.entries.forEach { t ->
                                val selected = t in form.riskTypes
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        form = form.copy(
                                            riskTypes = if (selected) form.riskTypes - t else form.riskTypes + t
                                        )
                                    },
                                    label = { Text(t.fa) },
                                    leadingIcon = {
                                        Icon(
                                            when (t) {
                                                FmeaRiskType.SAFETY -> Icons.Rounded.Shield
                                                FmeaRiskType.HEALTH -> Icons.Rounded.MedicalServices
                                                FmeaRiskType.ENVIRONMENT -> Icons.Rounded.Eco
                                            },
                                            null, Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                        if (hasEnv) {
                            HorizontalDivider(color = HseColors.FieldBorder)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Eco, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "جنبه زیست‌محیطی و ارزیابی اهمیت (ISO 14001)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = HseColors.SafetyGreen
                                )
                            }
                            DropdownField(
                                label = "دسته جنبه زیست‌محیطی",
                                options = FmeaReference.environmentalAspectCategories,
                                selected = form.aspectCategory.takeIf { it.isNotBlank() && it in FmeaReference.environmentalAspectCategories },
                                display = { it },
                                onSelect = { form = form.copy(aspectCategory = it) },
                                leading = Icons.Rounded.Eco
                            )
                            HseTextField(
                                value = form.environmentalAspect,
                                onValueChange = { form = form.copy(environmentalAspect = it) },
                                label = "جنبه زیست‌محیطی * (فعالیت در تعامل با محیط؛ مثال: انتشار گردوغبار از هود کوره)",
                                minLines = 2, singleLine = false
                            )
                            HseTextField(
                                value = form.environmentalImpact,
                                onValueChange = { form = form.copy(environmentalImpact = it) },
                                label = "پیامد زیست‌محیطی (مثال: آلودگی هوا و افزایش ذرات معلق)",
                                minLines = 2, singleLine = false
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("جنبه زیست‌محیطی مهم است؟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (form.envSignificantManual == null) "محاسبه خودکار با معیار ISO 14001" else "تعیین دستی توسط ارزیاب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (form.envSignificantManual != null) {
                                    TextButton(onClick = { form = form.copy(envSignificantManual = null) }) { Text("خودکار") }
                                }
                                Switch(
                                    checked = envSig,
                                    onCheckedChange = { form = form.copy(envSignificantManual = it) }
                                )
                            }
                            Surface(
                                color = if (envSig) HseColors.DangerRed.copy(alpha = 0.08f) else HseColors.SafetyGreen.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (envSig) "نتیجه: جنبه مهم زیست‌محیطی — نیازمند کنترل عملیاتی و پایش" else "نتیجه: جنبه غیرمهم",
                                        color = if (envSig) HseColors.DangerRed else HseColors.SafetyGreen,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text("معیار: $autoCriteria", style = MaterialTheme.typography.bodySmall, color = HseColors.TextSecondary)
                                }
                            }
                            HseTextField(
                                value = form.environmentalCriteria,
                                onValueChange = { form = form.copy(environmentalCriteria = it) },
                                label = "توضیح تکمیلی معیار اهمیت (اختیاری — خالی = معیار خودکار)",
                                minLines = 2, singleLine = false
                            )
                        }
                    }

                    // ۴. برنامه اقدام و بهینه‌سازی
                    FormSection("۴. برنامه اقدام و بهینه‌سازی", Icons.Rounded.Build) {
                        HseTextField(
                            value = form.recommendedAction,
                            onValueChange = { form = form.copy(recommendedAction = it) },
                            label = "اقدام اصلاحی پیشنهادی (حذف، جایگزینی، کنترل مهندسی، اداری، PPE)",
                            minLines = 2, singleLine = false
                        )
                        HseTextField(
                            value = form.responsiblePerson,
                            onValueChange = { form = form.copy(responsiblePerson = it) },
                            label = "مسئول اقدام",
                            leading = Icons.Rounded.Person
                        )
                        JalaliDateField(
                            value = form.targetDate,
                            onChange = { form = form.copy(targetDate = it) },
                            label = "مهلت اقدام"
                        )
                        DropdownField(
                            label = "وضعیت اقدام",
                            options = FmeaActionStatus.entries.toList(),
                            selected = form.actionStatus,
                            display = { it.fa },
                            onSelect = { form = form.copy(actionStatus = it) }
                        )
                        HseTextField(
                            value = form.actionTaken,
                            onValueChange = { form = form.copy(actionTaken = it) },
                            label = "اقدام انجام‌شده و شواهد اثربخشی",
                            minLines = 2, singleLine = false
                        )
                    }

                    // ۵. ریسک باقیمانده
                    FormSection("۵. ریسک باقیمانده (پس از اقدام)", Icons.Rounded.TrendingDown) {
                        Text(
                            "پس از اجرای اقدامات، امتیازهای شدت، وقوع و کشف مجدداً ارزیابی می‌شوند (اختیاری).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CompactRating("S′", form.residualSeverity, HseColors.DangerRed) { form = form.copy(residualSeverity = it) }
                        CompactRating("O′", form.residualOccurrence, HseColors.WarningOrange) { form = form.copy(residualOccurrence = it) }
                        CompactRating("D′", form.residualDetection, HseColors.OrgBlue) { form = form.copy(residualDetection = it) }
                        if (residualReady) {
                            val rap = FmeaScoring.residualActionPriority(form.residualSeverity, form.residualOccurrence, form.residualDetection)
                            val rrpn = FmeaScoring.residualRpn(form.residualSeverity, form.residualOccurrence, form.residualDetection)
                            if (rap != null && rrpn != null) {
                                Surface(color = apBg(rap), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "RPN باقیمانده: ${PersianText.fa(rrpn)} — ${FmeaReference.apLabel(rap)}",
                                        modifier = Modifier.padding(10.dp),
                                        color = apColor(rap),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                            }
                        } else {
                            Text(
                                "در صورت ثبت هر سه امتیاز S′/O′/D′، RPN و اولویت اقدام باقیمانده محاسبه و در کاربرگ رسمی درج می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (residualAny) {
                            TextButton(onClick = {
                                form = form.copy(residualSeverity = 0, residualOccurrence = 0, residualDetection = 0)
                            }) { Text("پاک کردن امتیازهای باقیمانده") }
                        }
                    }

                    // ۶. اطلاعات سند
                    FormSection("۶. اطلاعات سند", Icons.Rounded.Badge) {
                        HseTextField(
                            value = form.assessorName,
                            onValueChange = { form = form.copy(assessorName = it) },
                            label = "ارزیاب",
                            leading = Icons.Rounded.Person
                        )
                        HseTextField(
                            value = form.teamMembers,
                            onValueChange = { form = form.copy(teamMembers = it) },
                            label = "تیم ارزیابی (اعضا با کاما جدا شوند)",
                            leading = Icons.Rounded.Groups
                        )
                        JalaliDateField(
                            value = form.assessmentDate,
                            onChange = { form = form.copy(assessmentDate = it) },
                            label = "تاریخ ارزیابی"
                        )
                        HseTextField(
                            value = form.remarks,
                            onValueChange = { form = form.copy(remarks = it) },
                            label = "ملاحظات",
                            minLines = 2, singleLine = false
                        )
                    }
                }

                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) {
                        if (error.isNotBlank()) {
                            Text(
                                error,
                                color = HseColors.DangerRed,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                            Button(
                                onClick = {
                                    val err = form.validate()
                                    if (err != null) {
                                        error = err
                                    } else {
                                        onSave(form.toEntity(existing))
                                        Toast.makeText(context, "ردیف FMEA ذخیره شد", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ذخیره در کاربرگ")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAssistant) {
        FmeaAssistantDialog(
            form = form,
            aiConfig = aiConfig,
            aiState = aiState,
            canRequest = hasAiText,
            onRequest = onRequestAi,
            onSetMode = onSetAiMode,
            onApply = { s ->
                form = form.applySuggestion(s)
                showAssistant = false
                error = ""
                Toast.makeText(context, "پیشنهاد همیار در فرم اعمال شد؛ پس از بازبینی ذخیره کنید.", Toast.LENGTH_LONG).show()
            },
            onDismiss = {
                showAssistant = false
                onResetAi()
            }
        )
    }
}

@Composable
private fun FormSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
private fun RatingSelector(
    label: String, hint: String, value: Int, color: Color,
    titles: (Int) -> String, descriptions: (Int) -> String,
    onChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            StatusChip(
                if (value in 1..10) "${PersianText.fa(value)} — ${titles(value)}" else "انتخاب نشده",
                if (value in 1..10) color else HseColors.TextSecondary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (i in 1..10) {
                FilterChip(
                    selected = value == i,
                    onClick = { onChange(if (value == i) 0 else i) },
                    label = { Text(PersianText.fa(i)) }
                )
            }
        }
        Text(
            if (value in 1..10) "${titles(value)} — ${descriptions(value)}" else hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactRating(label: String, value: Int, color: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(34.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            for (i in 1..10) {
                val selected = value == i
                Box(
                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (selected) color else HseColors.SurfaceSoft)
                        .clickable { onChange(if (selected) 0 else i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        PersianText.fa(i),
                        fontSize = 11.sp,
                        fontFamily = Vazirmatn,
                        color = if (selected) Color.White else HseColors.TextPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun FmeaAssistantDialog(
    form: FmeaForm,
    aiConfig: FmeaAiConfig,
    aiState: FmeaAiUiState,
    canRequest: Boolean,
    onRequest: (FmeaAiInput) -> Unit,
    onSetMode: (FmeaAiMode) -> Unit,
    onApply: (FmeaAiSuggestion) -> Unit,
    onDismiss: () -> Unit
) {
    val mode = aiConfig.modeEnum
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.9f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = HseColors.SafetyGreen)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("همیار ارزیابی ریسک FMEA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "پیشنهاد هوشمند تحلیل خرابی، امتیازدهی و اقدام اصلاحی",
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
                    Text("حالت همیار:", style = MaterialTheme.typography.labelMedium, color = HseColors.OrgBlue)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FmeaAiMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { onSetMode(m) },
                                label = { Text(m.fa) }
                            )
                        }
                    }
                    Surface(color = HseColors.LightBlue, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (mode) {
                                FmeaAiMode.OFFLINE ->
                                    "همیار آفلاین داخلی: بدون نیاز به اینترنت، با دانشنامه تخصصی صنعت فولاد (کوره قوس، احیا مستقیم، ریخته‌گری، نورد، گاز، آب خنک‌کننده، غبارگیر، پساب، پسماند، مواد شیمیایی و ...) و چارچوب AIAG-VDA پیشنهاد ارائه می‌دهد."
                                FmeaAiMode.FREE_ONLINE ->
                                    "هوش مصنوعی رایگان آنلاین: متن واردشده در فرم (فرایند، تجهیز، حالت/اثر/علت خرابی و ...) برای تحلیل به سرویس رایگان شخص ثالث Pollinations ارسال می‌شود؛ نیازی به کلید یا ثبت‌نام نیست. در صورت قطعی اینترنت، همیار آفلاین به‌صورت خودکار جایگزین می‌شود."
                                FmeaAiMode.CUSTOM ->
                                    "سرویس دلخواه (سازگار با OpenAI): متن واردشده به آدرس سرویس شما ارسال می‌شود. آدرس، مدل و کلید را در «تنظیمات ← همیار هوشمند FMEA» تعیین کنید؛ این تنظیمات فقط روی همین دستگاه ذخیره می‌شود و هرگز همگام‌سازی نمی‌شود."
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = HseColors.DarkBlue
                        )
                    }
                    when (val st = aiState) {
                        FmeaAiUiState.Idle -> {
                            Text(
                                if (canRequest)
                                    "بر پایه اطلاعات فعلی فرم، پیشنهاد کامل (حوزه ریسک، اثر، علت، امتیازهای S/O/D با دلیل، کنترل‌ها، اقدام اصلاحی و جنبه زیست‌محیطی) دریافت کنید. هیچ تغییری بدون تأیید شما اعمال نمی‌شود."
                                else
                                    "ابتدا در فرم، فرایند/تجهیز یا حالت خرابی را وارد کنید تا همیار بتواند تحلیل کند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onRequest(form.toAiInput()) },
                                enabled = canRequest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("دریافت پیشنهاد همیار")
                            }
                        }
                        FmeaAiUiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("در حال تحلیل توسط همیار...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is FmeaAiUiState.Error -> {
                            Text(st.message, color = HseColors.DangerRed, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { onRequest(form.toAiInput()) }, modifier = Modifier.fillMaxWidth()) { Text("تلاش مجدد") }
                        }
                        is FmeaAiUiState.Result -> {
                            AssistantResult(
                                suggestion = st.suggestion,
                                form = form,
                                onApply = { onApply(st.suggestion) },
                                onRetry = { onRequest(form.toAiInput()) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantResult(
    suggestion: FmeaAiSuggestion,
    form: FmeaForm,
    onApply: () -> Unit,
    onRetry: () -> Unit
) {
    val ap = suggestion.actionPriority
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StatusChip(suggestion.sourceLabel, if (suggestion.source == "AI") HseColors.SkyBlue else HseColors.SafetyGreen)
        StatusChip("${FmeaReference.apLabel(ap)} · RPN ${PersianText.fa(suggestion.rpn)}", apColor(ap))
    }
    val currentTypes = form.riskTypes.map { it.fa }.joinToString("، ")
    val suggestedTypes = suggestion.riskTypes.mapNotNull { FmeaRiskType.from(it)?.fa }.joinToString("، ")
    SuggestionRow("حوزه‌های ریسک", currentTypes, suggestedTypes)
    SuggestionRow("حالت خرابی", form.failureMode, suggestion.failureMode)
    SuggestionRow("اثر خرابی", form.failureEffect, suggestion.failureEffect)
    SuggestionRow("علت خرابی", form.failureCause, suggestion.failureCause)
    SuggestionRow(
        "شدت (S)",
        form.severity.takeIf { it in 1..10 }?.let { PersianText.fa(it) }.orEmpty(),
        "${PersianText.fa(suggestion.severity)}${if (suggestion.severityRationale.isNotBlank()) " — ${suggestion.severityRationale}" else ""}"
    )
    SuggestionRow(
        "وقوع (O)",
        form.occurrence.takeIf { it in 1..10 }?.let { PersianText.fa(it) }.orEmpty(),
        "${PersianText.fa(suggestion.occurrence)}${if (suggestion.occurrenceRationale.isNotBlank()) " — ${suggestion.occurrenceRationale}" else ""}"
    )
    SuggestionRow(
        "کشف (D)",
        form.detection.takeIf { it in 1..10 }?.let { PersianText.fa(it) }.orEmpty(),
        "${PersianText.fa(suggestion.detection)}${if (suggestion.detectionRationale.isNotBlank()) " — ${suggestion.detectionRationale}" else ""}"
    )
    SuggestionRow("کنترل پیشگیرانه", form.preventionControl, suggestion.preventionControl)
    SuggestionRow("کنترل کشفی", form.detectionControl, suggestion.detectionControl)
    SuggestionRow("اقدام اصلاحی پیشنهادی", form.recommendedAction, suggestion.recommendedAction)
    SuggestionRow(
        "مسئول و مهلت پیشنهادی",
        form.responsiblePerson,
        suggestion.responsibleRole + if (suggestion.targetDays > 0) " — مهلت ${PersianText.fa(suggestion.targetDays)} روز" else ""
    )
    if (FmeaRiskType.ENVIRONMENT.name in suggestion.riskTypes) {
        SuggestionRow("دسته جنبه زیست‌محیطی", form.aspectCategory, suggestion.aspectCategory)
        SuggestionRow("جنبه زیست‌محیطی", form.environmentalAspect, suggestion.environmentalAspect)
        SuggestionRow("پیامد زیست‌محیطی", form.environmentalImpact, suggestion.environmentalImpact)
        SuggestionRow(
            "جنبه مهم؟",
            form.envSignificantManual?.let { if (it) "مهم" else "غیرمهم" }.orEmpty(),
            if (suggestion.environmentalSignificant) {
                "بله — مهم${if (suggestion.environmentalCriteria.isNotBlank()) " (${suggestion.environmentalCriteria})" else ""}"
            } else {
                "خیر — غیرمهم${if (suggestion.environmentalCriteria.isNotBlank()) " (${suggestion.environmentalCriteria})" else ""}"
            }
        )
    }
    if (suggestion.note.isNotBlank()) {
        Surface(color = HseColors.SurfaceSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                "یادداشت همیار: ${suggestion.note}",
                modifier = Modifier.padding(10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = HseColors.TextSecondary
            )
        }
    }
    Button(onClick = onApply, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("اعمال پیشنهادها در فرم")
    }
    OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("دریافت مجدد پیشنهاد")
    }
}

@Composable
private fun SuggestionRow(label: String, current: String, suggested: String) {
    if (suggested.isBlank()) return
    val changed = suggested.trim() != current.trim()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (changed) HseColors.SafetyGreen.copy(alpha = 0.07f) else HseColors.SurfaceSoft)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = HseColors.OrgBlue, modifier = Modifier.weight(1f))
            if (changed) StatusChip("پیشنهاد جدید", HseColors.SafetyGreen)
        }
        if (changed && current.isNotBlank()) {
            Text("فعلی: $current", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            if (changed) "پیشنهاد: $suggested" else suggested,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
