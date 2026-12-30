package ir.hse.system.ui.instructions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.core.designsystem.HseColors
import ir.hse.system.core.designsystem.Vazirmatn
import ir.hse.system.core.util.PersianText
import ir.hse.system.ui.common.SectionScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * نمایش قالب رسمی دستورالعمل به‌صورت PDF (همان قالب مصوب Word که با لوگوی MISCO به PDF تبدیل شده است).
 * فایل فقط از دارایی‌های برنامه در حافظه خصوصی رونوشت و با PdfRenderer نمایش داده می‌شود؛
 * هیچ دکمه یا مسیر دانلود، چاپ، کپی یا اشتراک‌گذاری وجود ندارد.
 */
@Composable
fun InstructionTemplateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var pages by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "instructions_pdf").apply { mkdirs() }
                val file = File(dir, "instruction-template.pdf")
                if (!file.exists() || file.length() < 1024) {
                    context.assets.open("instruction-template.pdf").use { input ->
                        FileOutputStream(file).use { out -> input.copyTo(out) }
                    }
                }
                renderPdfPages(file)
            }
        }
        result.onSuccess { pages = it; loading = false }
            .onFailure { error = it.message ?: "خطا در بازکردن قالب PDF"; loading = false }
    }

    SectionScaffold(title = "قالب دستورالعمل", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HseColors.Background)
        ) {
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
                                .background(HseColors.LightBlue, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, null, tint = HseColors.OrgBlue, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("قالب رسمی دستورالعمل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HseColors.TextPrimary, fontFamily = Vazirmatn)
                            Text(
                                if (loading) "PDF — در حال ساخت" else "PDF • ${PersianText.fa(pages.size)} صفحه",
                                fontSize = 11.sp, color = HseColors.TextSecondary, fontFamily = Vazirmatn
                            )
                        }
                    }
                    Text(
                        "این قالب مطابق فایل مصوب سازمان است: لوگوی MISCO، کادر دولخت صفحه، سربرگ سه‌ستونی کنترل مدارک، جدول مشخصات مدرک، کادر مهر مدیریت کیفیت، صفحه وضعیت ویرایش و فهرست مطالب. همه دستورالعمل‌های تأییدشده در همین قالب به‌صورت PDF تولید می‌شوند.",
                        fontSize = 11.sp, color = HseColors.TextPrimary, fontFamily = Vazirmatn, lineHeight = 17.sp
                    )
                    Surface(
                        color = HseColors.LightBlue,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = HseColors.OrgBlue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "این قالب فقط در قالب PDF و برای مطالعه در برنامه ارائه می‌شود؛ امکان دانلود، چاپ، کپی یا اشتراک‌گذاری فایل وجود ندارد.",
                                fontSize = 10.5.sp, color = HseColors.DarkBlue, fontFamily = Vazirmatn, lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            PdfLoadingOrPages(
                pages = pages,
                loading = loading,
                error = error,
                footerText = if (pages.isNotEmpty()) "پایان قالب دستورالعمل • ${PersianText.fa(pages.size)} صفحه" else "قالب دستورالعمل"
            )
        }
    }
}
