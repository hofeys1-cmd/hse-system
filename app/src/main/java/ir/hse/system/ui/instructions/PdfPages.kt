package ir.hse.system.ui.instructions

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hse.system.core.designsystem.HseColors
import ir.hse.system.core.designsystem.Vazirmatn
import ir.hse.system.core.util.PersianText
import java.io.File

/** رندر همه صفحات PDF به تصویر در حافظه (باید روی Dispatchers.IO فراخوانی شود) */
internal fun renderPdfPages(file: File, scale: Float = 1.5f): List<ImageBitmap> {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(pfd)
    try {
        val matrix = Matrix().apply { setScale(scale, scale) }
        val list = ArrayList<ImageBitmap>(renderer.pageCount)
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
        return list
    } finally {
        renderer.close()
        pfd.close()
    }
}

/** نمایش وضعیت بارگذاری/خطا یا فهرست عمودی صفحات PDF (فقط مطالعه داخل برنامه) */
@Composable
internal fun PdfLoadingOrPages(
    pages: List<ImageBitmap>,
    loading: Boolean,
    error: String?,
    footerText: String,
    modifier: Modifier = Modifier
) {
    when {
        loading -> Column(
            modifier = modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(color = HseColors.OrgBlue)
            Spacer(Modifier.height(14.dp))
            Text("در حال آماده‌سازی نسخه PDF…", color = HseColors.TextSecondary, fontSize = 13.sp, fontFamily = Vazirmatn)
        }
        error != null -> Column(
            modifier = modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = HseColors.DangerRed, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(10.dp))
            Text("نمایش نسخه PDF ممکن نشد.", color = HseColors.TextPrimary, fontWeight = FontWeight.Bold, fontFamily = Vazirmatn)
            Text(error, color = HseColors.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, fontFamily = Vazirmatn)
        }
        else -> LazyColumn(
            modifier = modifier.fillMaxSize(),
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
                    footerText,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    color = HseColors.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, fontFamily = Vazirmatn
                )
            }
        }
    }
}
