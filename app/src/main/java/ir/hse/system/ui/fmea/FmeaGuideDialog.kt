package ir.hse.system.ui.fmea

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.fmea.FmeaReference
import ir.hse.system.core.fmea.FmeaScales
import ir.hse.system.core.fmea.ScaleLevel
import ir.hse.system.core.util.PersianText

/** راهنمای استاندارد FMEA: گام‌های هفت‌گانه AIAG-VDA، جدول AP، مقیاس‌های ۱–۱۰ و استانداردهای مرجع */
@Composable
fun FmeaGuideDialog(onDismiss: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("شدت (S)" to HseColors.DangerRed, "وقوع (O)" to HseColors.WarningOrange, "کشف (D)" to HseColors.OrgBlue)
    val levels: List<ScaleLevel> = when (tab) {
        0 -> FmeaScales.severity
        1 -> FmeaScales.occurrence
        else -> FmeaScales.detection
    }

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
                    Icon(Icons.Rounded.MenuBook, null, tint = HseColors.OrgBlue)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("راهنمای استاندارد ارزیابی ریسک FMEA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "AIAG-VDA 2019 · IEC 60812:2018 · ISO 31000 · ISO 45001 · ISO 14001",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "بستن") }
                }
                HorizontalDivider(color = HseColors.FieldBorder)
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // اولویت اقدام (AP)
                    GuideCard("اولویت اقدام (AP) — جایگزین RPN برای اولویت‌بندی", Icons.Rounded.FactCheck) {
                        Text(
                            "در استاندارد AIAG-VDA ملاک اصلی تصمیم‌گیری و اولویت‌بندی اقدامات، جدول AP بر پایه ترکیب شدت (S)، وقوع (O) و کشف (D) است؛ RPN = S×O×D صرفاً شاخص مکمل برای روند و مقایسه است.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        FmeaReference.apSummaryLines.forEach { line ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("•", color = HseColors.OrgBlue, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Text(line, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        ActionPriority.entries.forEach { ap ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ApBadge(ap, size = 34)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(FmeaReference.apLabel(ap), color = apColor(ap), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    Text(FmeaReference.apGuidance(ap), style = MaterialTheme.typography.bodySmall, color = HseColors.TextSecondary)
                                }
                            }
                        }
                    }

                    // گام‌های هفت‌گانه
                    GuideCard("گام‌های هفت‌گانه AIAG-VDA", Icons.Rounded.MenuBook) {
                        FmeaReference.steps.forEach { step ->
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(HseColors.OrgBlue.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(step.number, color = HseColors.OrgBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = Vazirmatn)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(step.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = HseColors.DarkBlue)
                                    Text(step.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // مقیاس‌های امتیازدهی
                    GuideCard("مقیاس‌های امتیازدهی ۱ تا ۱۰ (۱۰ = بدترین/بیشترین وضعیت)", Icons.Rounded.MenuBook) {
                        TabRow(
                            selectedTabIndex = tab,
                            containerColor = HseColors.SurfaceSoft,
                            contentColor = HseColors.OrgBlue
                        ) {
                            tabs.forEachIndexed { i, (title, _) ->
                                Tab(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    text = { Text(title, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) }
                                )
                            }
                        }
                        val color = tabs[tab].second
                        levels.forEach { level ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(HseColors.SurfaceSoft).padding(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(color),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(PersianText.fa(level.value), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = Vazirmatn)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(level.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = HseColors.DarkBlue)
                                    Text(level.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // جنبه‌های زیست‌محیطی
                    GuideCard("جنبه‌های زیست‌محیطی و اهمیت آن‌ها (ISO 14001:2015)", Icons.Rounded.Eco) {
                        Text(
                            "هر فعالیت، محصول یا خدمت که با محیط زیست تعامل دارد یک «جنبه زیست‌محیطی» است و تغییر حاصل از آن «پیامد زیست‌محیطی» نام دارد. سازمان باید جنبه‌ها را با معیارهای مستند ارزیابی و جنبه‌های «مهم» را تحت کنترل عملیاتی و پایش قرار دهد (بند ۶.۱.۲).",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "معیار پیش‌فرض این سامانه: S ≥ ۷ (شدت بالا) یا (S ≥ ۴ و O ≥ ۶) ← جنبه مهم؛ نتیجه در فرم قابل بازنویسی دستی و مستندسازی است.",
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = HseColors.SafetyGreen
                        )
                        Text("دسته‌های جنبه زیست‌محیطی:", style = MaterialTheme.typography.labelMedium, color = HseColors.OrgBlue)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FmeaReference.environmentalAspectCategories.forEach { cat ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.dp)).background(HseColors.SafetyGreen))
                                    Spacer(Modifier.width(6.dp))
                                    Text(cat, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // استانداردهای مرجع
                    GuideCard("استانداردها و مراجع", Icons.Rounded.FactCheck) {
                        FmeaReference.standards.forEach { std ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(std.code, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = HseColors.OrgBlue)
                                Text(std.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(std.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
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
