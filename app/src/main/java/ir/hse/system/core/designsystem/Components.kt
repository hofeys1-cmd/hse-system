package ir.hse.system.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.R
import ir.hse.system.core.data.model.*
import ir.hse.system.core.util.JalaliDate

/** لوگوی سامانه: سپر + کلاه ایمنی + برگ (وکتور اختصاصی) */
@Composable
fun HseLogo(size: Int = 64) {
    Image(
        painter = painterResource(R.drawable.ic_hse_shield),
        contentDescription = "لوگوی HSE",
        modifier = Modifier.size(size.dp)
    )
}

/** نشان رسمی مجتمع فولاد بافق (MISCO) روی زمینه سفید برای هدرهای تیره */
@Composable
fun MiscoLogoBadge(modifier: Modifier = Modifier, logoHeight: Dp = 40.dp, corner: Dp = 14.dp) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.misco_logo_large),
            contentDescription = "لوگوی مجتمع فولاد بافق",
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.height(logoHeight).aspectRatio(709f / 226f)
        )
    }
}

/** کارت آمار داشبورد */
@Composable
fun StatCard(
    icon: ImageVector, value: String, label: String,
    color: Color, modifier: Modifier = Modifier, badge: String? = null, badgeColor: Color = HseColors.SafetyGreen
) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = color, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (badge != null) {
                Text(badge, color = badgeColor, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** برچسب وضعیت رنگی */
@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
    }
}

fun severityColor(severity: String): Color = when (Severity.from(severity)) {
    Severity.LOW -> HseColors.SafetyGreen
    Severity.MEDIUM -> HseColors.WarningOrange
    Severity.HIGH -> Color(0xFFE76F00)
    Severity.CRITICAL -> HseColors.DangerRed
}

fun statusColor(status: String): Color = when (HseStatus.from(status)) {
    HseStatus.OPEN -> HseColors.DangerRed
    HseStatus.IN_PROGRESS -> HseColors.WarningOrange
    HseStatus.CLOSED -> HseColors.SafetyGreen
}

fun docStatusColor(status: String): Color = when (DocStatus.from(status)) {
    DocStatus.DRAFT -> HseColors.WarningOrange
    DocStatus.APPROVED -> HseColors.SafetyGreen
    DocStatus.OBSOLETE -> HseColors.TextSecondary
}

fun approvalColor(status: String): Color = when (ApprovalStatus.from(status)) {
    ApprovalStatus.PENDING -> HseColors.WarningOrange
    ApprovalStatus.APPROVED -> HseColors.SafetyGreen
    ApprovalStatus.REJECTED -> HseColors.DangerRed
}

/** حالت خالی لیست */
@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Inbox) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** دیالوگ تأیید عملیات */
@Composable
fun ConfirmDialog(
    title: String, message: String, confirmText: String = "تأیید",
    danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (danger) HseColors.DangerRed else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** فیلد ورودی استاندارد */
@Composable
fun HseTextField(
    value: String, onValueChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, leading: ImageVector? = null,
    singleLine: Boolean = true, minLines: Int = 1, trailing: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        leadingIcon = if (leading != null) {{ Icon(leading, null) }} else null,
        trailingIcon = trailing,
        singleLine = singleLine, minLines = minLines,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

/** انتخابگر تاریخ شمسی (ورود متنی 1404/09/21 با راهنما) */
@Composable
fun JalaliDateField(value: Long, onChange: (Long) -> Unit, label: String, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(if (value > 0) jalaliText(value) else "") }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            JalaliDate.parseFa(it)?.let(onChange) ?: if (it.isBlank()) onChange(0) else Unit
        },
        label = { Text(label) },
        placeholder = { Text("۱۴۰۴/۰۱/۰۱", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null) },
        trailingIcon = { Icon(Icons.Rounded.Event, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}

fun jalaliText(millis: Long): String {
    val j = JalaliDate.fromMillis(millis)
    return "%04d/%02d/%02d".format(j.year, j.month, j.day)
}

/** انتخابگر ساده (منوی کشویی) */
@Composable
fun <T> DropdownField(
    label: String, options: List<T>, selected: T?,
    display: (T) -> String, onSelect: (T) -> Unit,
    modifier: Modifier = Modifier, leading: ImageVector? = null
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected?.let(display) ?: "",
            onValueChange = {}, readOnly = true,
            label = { Text(label) },
            leadingIcon = if (leading != null) {{ Icon(leading, null) }} else null,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Box(Modifier.matchParentSize().clickable { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(display(option)) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

/** هدر گرادیان با موج */
@Composable
fun GradientHeader(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(HseColors.DarkBlue, HseColors.OrgBlue)),
                RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
            .padding(20.dp),
        content = content
    )
}

/** نوار وضعیت اتصال و همگام‌سازی (دو بخشی؛ مطابق طرح داشبورد) */
@Composable
fun SyncStatusBanner(
    online: Boolean, syncing: Boolean, pendingOps: Int, cloudMode: Boolean, lastSyncAt: Long,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null
) {
    val connected = online
    val syncOk = cloudMode && !syncing && pendingOps == 0 && lastSyncAt > 0
    val syncText = when {
        !cloudMode -> "ذخیره محلی"
        syncing -> "در حال همگام‌سازی…"
        pendingOps > 0 -> "${JalaliDate.toFa(pendingOps)} مورد در صف"
        lastSyncAt <= 0 -> "در انتظار همگام‌سازی"
        System.currentTimeMillis() - lastSyncAt < 60_000 -> "همین الان"
        else -> JalaliDate.relative(lastSyncAt)
    }
    Card(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = HseColors.DarkBlue)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // وضعیت اتصال (سمت راست)
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (connected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    null, tint = if (connected) HseColors.BrightGreenSoft else HseColors.RedBright,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("وضعیت اتصال:", color = Color.White.copy(alpha = 0.78f), fontSize = 10.5.sp, fontFamily = Vazirmatn)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected) HseColors.BrightGreenSoft else HseColors.RedBright))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (connected) "آنلاین" else "آفلاین",
                            color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                        )
                    }
                }
            }
            Box(Modifier.width(1.dp).height(38.dp).background(Color.White.copy(alpha = 0.18f)))
            // آخرین همگام‌سازی (سمت چپ)
            Row(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CloudSync, null,
                    tint = when {
                        syncing || pendingOps > 0 -> HseColors.WarningOrange
                        else -> HseColors.BrightGreenSoft
                    },
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("آخرین همگام‌سازی:", color = Color.White.copy(alpha = 0.78f), fontSize = 10.5.sp, fontFamily = Vazirmatn)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            syncText, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                            fontFamily = Vazirmatn, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (syncOk) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.CheckCircle, null, tint = HseColors.BrightGreenSoft, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/** کارت آیتم لیست‌ها */
@Composable
fun ListItemCard(
    title: String, subtitle: String, icon: ImageVector, iconColor: Color,
    modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null,
    titleMaxLines: Int = 1,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = iconColor, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = titleMaxLines, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(
                    subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            trailing?.invoke(this)
        }
    }
}

/** عنوان بخش */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}
