package ir.hse.system.ui.documents

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hse.system.core.data.db.DocumentEntity
import ir.hse.system.core.data.model.Categories
import ir.hse.system.core.data.model.DocStatus
import ir.hse.system.core.designsystem.*
import ir.hse.system.core.sync.FileSync
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.ui.common.DocumentsViewModel
import ir.hse.system.ui.common.SectionScaffold
import ir.hse.system.ui.common.appContainer
import ir.hse.system.ui.hse.InfoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** کنترل اسناد: شماره‌گذاری، نسخه، تاریخ صدور/بازنگری، وضعیت و جستجو */
@Composable
fun DocumentsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm: DocumentsViewModel = viewModel(initializer = { DocumentsViewModel(container) })
    val documents by vm.documents.collectAsState()
    val query by vm.query.collectAsState()
    val canEdit by vm.canEditFlow.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<DocumentEntity?>(null) }
    var statusFilter by remember { mutableStateOf<DocStatus?>(null) }
    var attachmentMessage by remember { mutableStateOf("") }

    fun openAttachment(doc: DocumentEntity) {
        attachmentMessage = ""
        scope.launch {
            val local = withContext(Dispatchers.IO) {
                when {
                    doc.filePath.isNotBlank() && File(doc.filePath).exists() -> File(doc.filePath)
                    doc.fileUrl.isNotBlank() -> {
                        val name = File(doc.filePath).name.ifBlank { "document-${doc.docNumber}.pdf" }
                        FileSync.fetchToCache(context, doc.fileUrl, name)
                    }
                    else -> null
                }
            }
            if (local == null) {
                attachmentMessage = "فایل پیوست در دسترس نیست؛ اتصال اینترنت را بررسی کنید"
                return@launch
            }
            val mime = mimeOf(local.extension)
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", local)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "مشاهده پیوست"))
            }.onFailure {
                attachmentMessage = "برنامه‌ای برای نمایش این نوع فایل روی دستگاه نصب نیست"
            }
        }
    }

    val filtered = documents
        .filter { statusFilter == null || DocStatus.from(it.status) == statusFilter }
        .filter { query.isBlank() || it.title.contains(query) || it.docNumber.contains(query) || it.category.contains(query) }

    SectionScaffold(
        title = "کنترل اسناد",
        onBack = onBack,
        actions = {
            if (canEdit) {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Rounded.Add, "ثبت سند")
                }
            }
        }
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { vm.search(it) },
            label = { Text("جستجوی عنوان، شماره یا دسته") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()
        )

        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("همه") })
            DocStatus.entries.forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = if (statusFilter == st) null else st },
                    label = { Text(st.fa) }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyState("سندی یافت نشد", icon = Icons.Rounded.Folder)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { doc ->
                    ListItemCard(
                        title = "${doc.docNumber} — ${doc.title}",
                        subtitle = "${doc.category} • نسخه ${doc.docVersion} • صدور: ${JalaliDate.short(doc.issueDate)}",
                        icon = Icons.Rounded.Description,
                        iconColor = docStatusColor(doc.status),
                        trailing = { StatusChip(DocStatus.from(doc.status).fa, docStatusColor(doc.status)) },
                        onClick = { detail = doc }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddDocumentDialog(
            nextNumber = suggestedNumber(documents.size + 1),
            onDismiss = { showAdd = false },
            onSubmit = { number, title, category, version, issue, review, status, notes, attachmentUri ->
                vm.add(number, title, category, version, issue, review, status, notes, attachmentUri)
                showAdd = false
            }
        )
    }

    detail?.let { doc ->
        AlertDialog(
            onDismissRequest = { detail = null; attachmentMessage = "" },
            title = { Text(doc.title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(DocStatus.from(doc.status).fa, docStatusColor(doc.status))
                    InfoRow("شماره سند", doc.docNumber)
                    InfoRow("دسته‌بندی", doc.category)
                    InfoRow("نسخه", doc.docVersion)
                    InfoRow("تاریخ صدور", JalaliDate.short(doc.issueDate))
                    if (doc.reviewDate > 0) InfoRow("تاریخ بازنگری", JalaliDate.short(doc.reviewDate))
                    if (doc.notes.isNotBlank()) InfoRow("توضیحات", doc.notes)
                    InfoRow("آخرین تغییر", JalaliDate.dateTime(doc.updatedAt))
                    if (doc.filePath.isNotBlank() || doc.fileUrl.isNotBlank()) {
                        OutlinedButton(onClick = { openAttachment(doc) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاهده پیوست")
                        }
                    }
                    if (attachmentMessage.isNotBlank()) {
                        Text(
                            attachmentMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Row {
                    if (canEdit) {
                        TextButton(
                            onClick = { vm.delete(doc); detail = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("حذف") }
                    }
                    Button(onClick = { detail = null; attachmentMessage = "" }) { Text("بستن") }
                }
            },
            dismissButton = {}
        )
    }
}

private fun suggestedNumber(count: Int): String = "DOC-%04d".format(count)

private fun mimeOf(extension: String): String = when (extension.lowercase()) {
    "pdf" -> "application/pdf"
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "txt" -> "text/plain"
    else -> "application/octet-stream"
}

private fun displayName(context: android.content.Context, uri: Uri): String {
    val queried = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return queried?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "فایل انتخاب‌شده"
}

@Composable
private fun AddDocumentDialog(
    nextNumber: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, Long, Long, DocStatus, String, Uri?) -> Unit
) {
    val context = LocalContext.current
    var number by remember { mutableStateOf(nextNumber) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Categories.document.first()) }
    var version by remember { mutableStateOf("1.0") }
    var issueDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var reviewDate by remember { mutableStateOf(0L) }
    var status by remember { mutableStateOf(DocStatus.DRAFT) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf<Uri?>(null) }
    var attachmentName by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            attachmentUri = uri
            attachmentName = displayName(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت سند جدید") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HseTextField(value = number, onValueChange = { number = it }, label = "شماره سند")
                HseTextField(value = title, onValueChange = { title = it }, label = "عنوان سند")
                DropdownField(
                    label = "دسته‌بندی", options = Categories.document,
                    selected = category, display = { it }, onSelect = { category = it },
                    leading = Icons.Rounded.Category
                )
                HseTextField(value = version, onValueChange = { version = it }, label = "نسخه")
                JalaliDateField(value = issueDate, onChange = { issueDate = it }, label = "تاریخ صدور")
                JalaliDateField(value = reviewDate, onChange = { reviewDate = it }, label = "تاریخ بازنگری (اختیاری)")
                DropdownField(
                    label = "وضعیت", options = DocStatus.entries.toList(),
                    selected = status, display = { it.fa }, onSelect = { status = it }
                )
                HseTextField(value = notes, onValueChange = { notes = it }, label = "توضیحات", minLines = 2, singleLine = false)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (attachmentName.isBlank()) "انتخاب فایل پیوست (اختیاری)" else attachmentName,
                            maxLines = 1
                        )
                    }
                    if (attachmentUri != null) {
                        IconButton(onClick = { attachmentUri = null; attachmentName = "" }) {
                            Icon(Icons.Rounded.Close, "حذف پیوست", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank() || number.isBlank()) { error = "شماره و عنوان سند الزامی است"; return@Button }
                onSubmit(number.trim(), title.trim(), category, version.trim(), issueDate, reviewDate, status, notes.trim(), attachmentUri)
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
