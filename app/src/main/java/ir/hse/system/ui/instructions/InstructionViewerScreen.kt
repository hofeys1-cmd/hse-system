package ir.hse.system.ui.instructions

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.core.data.db.InstructionEntity
import ir.hse.system.core.data.model.InstructionStatus
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.util.InstructionPdfBuilder
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.hse.InfoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * نمایش دستورالعمل در قالب PDF (رندر با PdfRenderer در حافظه خصوصی برنامه).
 * هیچ دکمه یا مسیر دانلود، چاپ، کپی یا اشتراک‌گذاری فایل وجود ندارد.
 */
@Composable
fun InstructionViewerScreen(
    instruction: InstructionEntity,
    canEdit: Boolean,
    canApprove: Boolean,
    read: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onApprove: () -> Unit,
    onSubmit: () -> Unit,
    onReturnToDraft: () -> Unit,
    onMarkRead: () -> Unit
) {
    val context = LocalContext.current
    var pages by remember { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val status = InstructionStatus.from(instruction.approvalStatus)
    val approved = instruction.isApproved
    val versionKey = "${instruction.id}|${instruction.updatedAt}|${instruction.approvalStatus}|${instruction.approvedAt}"

    LaunchedEffect(versionKey) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val file = InstructionPdfBuilder.build(context, instruction)
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                try {
                    val scale = 1.5f
                    val matrix = Matrix().apply { setScale(scale, scale) }
                    val list = ArrayList<androidx.compose.ui.graphics.ImageBitmap>(renderer.pageCount)
                    for (i in 0 until renderer.pageCount) {
                        val page = renderer.openPage(i)
                        try {
                            val w = (page.width * scale).toInt().coerceAtLeast(1)
                            val h = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            list.add(bmp.asImageBitmap())
                        } finally {
                            page.close()
                        }
                    }
                    list
                } finally {
                    renderer.close()
                    pfd.close()
                }
            }
        }
        result.onSuccess {
            pages = it
            loading = false
        }.onFailure {
            error = it.message ?: "خطا در ساخت نسخه PDF"
            loading = false
        }
    }

    SectionScaffold(
        title = "نمایش دستورالعمل",
        onBack = onBack,
        actions = {
            if (canEdit && !approved) {
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "ویرایش دستورالعمل") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "حذف دستورالعمل") }
            }
        },
        bottomBar = {
            ViewerBottomBar(
                status = status, canEdit = canEdit, canApprove = canApprove, read = read,
                onApprove = onApprove, onSubmit = onSubmit, onReturnToDraft = onReturnToDraft, onMarkRead = onMarkRead
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HseColors.Background)
        ) {
            ViewerMetaCard(instruction = instruction, status = status, approved = approved, pageCount = pages.size, loading = loading)

            when {
                loading -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = HseColors.OrgBlue)
                    Spacer(Modifier.height(14.dp))
                    Text("در حال آماده‌سازی نسخه PDF…", color = HseColors.TextSecondary, fontSize = 13.sp, fontFamily = Vazirmatn)
                }
                error != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = HseColors.DangerRed, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("نمایش نسخه PDF ممکن نشد.", color = HseColors.TextPrimary, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn)
                    Text(error ?: "", color = HseColors.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, fontFamily = Vazirmatn)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(pages) { index, page ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Image(
                                bitmap = page,
                                contentDescription = "صفحه ${PersianText.fa(index + 1)} از ${PersianText.fa(pages.size)}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(595f / 842f),
                                contentScale = ContentScale.FillBounds
                            )
                        }
                    }
                    item {
                        Text(
                            "پایان دستورالعمل • ${PersianText.fa(pages.size)} صفحه • نسخه ${PersianText.normalize(instruction.docVersion)}",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            color = HseColors.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, fontFamily = Vazirmatn
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerMetaCard(
    instruction: InstructionEntity,
    status: InstructionStatus,
    approved: Boolean,
    pageCount: Int,
    loading: Boolean
) {
    val chipColor = when (status) {
        InstructionStatus.DRAFT -> HseColors.WarningOrange
        InstructionStatus.PENDING -> HseColors.SkyBlue
        InstructionStatus.APPROVED -> HseColors.SafetyGreen
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            (if (approved) HseColors.SafetyGreen else chipColor).copy(alpha = 0.13f),
                            RoundedCornerShape(11.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (approved) Icons.Rounded.Verified else Icons.Rounded.Description,
                        null, tint = if (approved) HseColors.SafetyGreen else chipColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(instruction.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HseColors.TextPrimary, fontFamily = Vazirmatn, maxLines = 2)
                    Text(
                        "${instruction.code} • ${instruction.category} • نسخه ${PersianText.normalize(instruction.docVersion)}",
                        fontSize = 11.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn
                    )
                }
                StatusChip(if (approved) "تأیید شده" else status.fa, chipColor)
            }

            if (approved) {
                Surface(
                    color = HseColors.SafetyGreen.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Verified, null, tint = HseColors.SafetyGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("این دستورالعمل دارای مهر تأیید سبز در صفحه اول است", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = HseColors.SafetyGreen, fontFamily = Vazirmatn)
                            Text(
                                "تأییدکننده: ${instruction.approvedBy} • تاریخ تأیید: ${JalaliDate.short(instruction.approvedAt)}",
                                fontSize = 10.5.sp, color = HseColors.TextPrimary, fontFamily = Vazirmatn
                            )
                        }
                    }
                }
            } else if (status == InstructionStatus.PENDING) {
                Text(
                    "این پیش‌نویس برای تأیید به مدیر ارسال شده و پس از تأیید، مهر تأیید سبز روی صفحه اول آن درج می‌شود.",
                    fontSize = 11.sp, color = HseColors.SkyBlue, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                )
            } else {
                Text(
                    "این نسخه پیش‌نویس است و فاقد اعتبار اجرایی و مهر تأیید است. پس از تأیید مدیر، مهر تأیید سبز روی صفحه اول درج می‌شود.",
                    fontSize = 11.sp, color = HseColors.WarningOrange, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn
                )
            }

            InfoRow("قالب فایل", if (loading) "PDF — در حال ساخت" else "PDF • ${PersianText.fa(pageCount)} صفحه")
            if (instruction.validUntil > 0) InfoRow("اعتبار تا", JalaliDate.short(instruction.validUntil))
            InfoRow("آخرین ویرایش", JalaliDate.dateTime(instruction.updatedAt))

            Surface(
                color = HseColors.LightBlue,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = HseColors.OrgBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "این دستورالعمل فقط در قالب PDF و برای مطالعه در برنامه ارائه می‌شود؛ امکان دانلود، چاپ، کپی یا اشتراک‌گذاری فایل وجود ندارد.",
                        fontSize = 10.5.sp, color = HseColors.DarkBlue, fontFamily = Vazirmatn, lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerBottomBar(
    status: InstructionStatus,
    canEdit: Boolean,
    canApprove: Boolean,
    read: Boolean,
    onApprove: () -> Unit,
    onSubmit: () -> Unit,
    onReturnToDraft: () -> Unit,
    onMarkRead: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 10.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canApprove) {
                when (status) {
                    InstructionStatus.DRAFT, InstructionStatus.PENDING -> Button(
                        onClick = onApprove,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HseColors.SafetyGreen)
                    ) {
                        Icon(Icons.Rounded.Verified, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تأیید و انتشار (درج مهر تأیید سبز)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    InstructionStatus.APPROVED -> OutlinedButton(
                        onClick = onReturnToDraft,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Replay, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("بازگرداندن به پیش‌نویس")
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canEdit && status != InstructionStatus.APPROVED) {
                    OutlinedButton(
                        onClick = onSubmit,
                        enabled = status == InstructionStatus.DRAFT,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (status == InstructionStatus.PENDING) "در انتظار تأیید" else "ارسال برای تأیید", fontSize = 12.5.sp)
                    }
                }
                Button(
                    onClick = onMarkRead,
                    enabled = !read,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (read) "مطالعه شد" else "مطالعه کردم", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
