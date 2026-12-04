package com.amozeshyar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amozeshyar.app.data.Appointment
import com.amozeshyar.app.data.statusLabel
import com.amozeshyar.app.data.uid
import com.amozeshyar.app.sync.CloudSync
import com.amozeshyar.app.util.Jalali
import com.amozeshyar.app.util.toFa
import kotlinx.coroutines.launch

@Composable
fun AppointmentsScreen(
    role: String,
    myName: String,
    appointments: List<Appointment>,
    connectCode: String,
    lastSync: Long,
    onSetCode: (String) -> Unit,
    onUpsert: (Appointment) -> Unit,
    onMergeRemote: (List<Appointment>, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCodeDialog by remember { mutableStateOf(false) }
    var editingCode by remember { mutableStateOf(connectCode) }
    var showAddDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var appointmentToDelete by remember { mutableStateOf<Appointment?>(null) }

    val sorted = remember(appointments) {
        appointments.sortedWith(compareBy({ it.date }, { it.time }))
    }

    fun publish(appointment: Appointment) {
        if (!CloudSync.isValidCode(connectCode)) return
        scope.launch {
            try {
                CloudSync.publish(connectCode, appointment)
            } catch (_: Exception) {
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OnlineCard(
                connectCode = connectCode,
                lastSync = lastSync,
                busy = busy,
                notice = notice,
                onEditCode = {
                    editingCode = connectCode
                    showCodeDialog = true
                },
                onSync = {
                    if (!CloudSync.isValidCode(connectCode)) return@OnlineCard
                    scope.launch {
                        busy = true
                        notice = ""
                        try {
                            val result = CloudSync.fetch(connectCode, lastSync)
                            onMergeRemote(result.appointments, result.newestSeconds)
                            notice = "همگام‌سازی انجام شد ✓"
                        } catch (e: Exception) {
                            notice = e.message ?: "خطا در ارتباط با سرور"
                        } finally {
                            busy = false
                        }
                    }
                },
                onShare = {
                    shareText(
                        context,
                        "کد اتصال آموزشیار ۴۴۳: $connectCode\nاین کد را در نسخه دیگر برنامه وارد کنید تا قرارها آنلاین همگام شوند."
                    )
                },
                onCopy = { copyText(context, connectCode) }
            )
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (role == "manager") "قرارهای مدیر" else "قرارهای من",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("قرار جدید")
                }
            }
        }

        if (sorted.isEmpty()) {
            item {
                EmptyState(
                    "🗓",
                    "هنوز قراری ثبت نشده",
                    "با دکمه «قرار جدید» یک جلسه یا قرار بسازید؛ پس از اتصال آنلاین، طرف مقابل آن را می‌بیند."
                )
            }
        } else {
            items(sorted, key = { it.id }) { appointment ->
                AppointmentCard(
                    appointment = appointment,
                    role = role,
                    onAccept = {
                        val updated = appointment.copy(
                            status = "accepted",
                            updatedAt = System.currentTimeMillis()
                        )
                        onUpsert(updated)
                        publish(updated)
                    },
                    onDecline = {
                        val updated = appointment.copy(
                            status = "declined",
                            updatedAt = System.currentTimeMillis()
                        )
                        onUpsert(updated)
                        publish(updated)
                    },
                    onDelete = { appointmentToDelete = appointment }
                )
            }
        }
    }

    if (showCodeDialog) {
        FormDialog(
            title = "اتصال آنلاین",
            confirmText = "ذخیره کد",
            confirmEnabled = editingCode.trim().length >= 6,
            onDismiss = { showCodeDialog = false },
            onConfirm = {
                onSetCode(CloudSync.normalize(editingCode))
                showCodeDialog = false
                notice = "کد اتصال ذخیره شد"
            }
        ) {
            AppTextField(
                value = editingCode,
                onValueChange = { editingCode = it.uppercase() },
                label = "کد اتصال مشترک",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { editingCode = CloudSync.generateCode() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("🎲 ساخت کد جدید")
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "این کد باید در هر دو دستگاه (استاد و مدیر) یکسان باشد. قرارها با رمزنگاری AES روی یک کانال مشترک رد و بدل می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (connectCode.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        editingCode = ""
                        onSetCode("")
                        showCodeDialog = false
                    }
                ) {
                    Text("قطع اتصال و پاک کردن کد", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showAddDialog) {
        AddAppointmentDialog(
            role = role,
            myName = myName,
            onDismiss = { showAddDialog = false },
            onCreate = { appointment ->
                onUpsert(appointment)
                publish(appointment)
                showAddDialog = false
                notice = "قرار ثبت شد"
            }
        )
    }

    val deleteTarget = appointmentToDelete
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "حذف قرار",
            message = "قرار «${deleteTarget.title}» حذف شود؟",
            onConfirm = {
                val deleted = deleteTarget.copy(
                    deleted = true,
                    updatedAt = System.currentTimeMillis()
                )
                onUpsert(deleted)
                publish(deleted)
            },
            onDismiss = { appointmentToDelete = null }
        )
    }
}

@Composable
private fun OnlineCard(
    connectCode: String,
    lastSync: Long,
    busy: Boolean,
    notice: String,
    onEditCode: () -> Unit,
    onSync: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🔗", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("ارتباط آنلاین قرارها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (CloudSync.isValidCode(connectCode)) "متصل با کد مشترک" else "هنوز به کانال آنلاین وصل نیست",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }

            if (CloudSync.isValidCode(connectCode)) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("کد اتصال", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                connectCode,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "کپی", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Filled.Share, contentDescription = "اشتراک", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "آخرین همگام‌سازی: ${if (lastSync <= 0) "—" else relativeTime(lastSync * 1000L)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    Button(
                        onClick = onSync,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        enabled = !busy
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("همگام‌سازی")
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onEditCode,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("تغییر کد")
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    "برای اتصال، یک کد مشترک بسازید و همان کد را در نسخه استاد و مدیر وارد کنید. "
                        + "با این روش قرارها بدون نیاز به سرور اختصاصی، آنلاین و رمزنگاری‌شده همگام می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onEditCode,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("اتصال / ساخت کد اتصال")
                }
            }

            if (notice.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun AppointmentCard(
    appointment: Appointment,
    role: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (appointment.status) {
        "accepted" -> Color(0xFF15803D)
        "declined" -> Color(0xFFB91C1C)
        else -> Color(0xFFB45309)
    }
    val mine = appointment.createdBy.startsWith(role + ":")
    val targetLabel = when (appointment.target) {
        "teacher" -> "برای استاد"
        "manager" -> "برای مدیر"
        else -> "برای هر دو"
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        appointment.title.ifBlank { "قرار بدون عنوان" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        toFa(Jalali.faJalali(appointment.date)) + " • " + toFa(appointment.time) + " • " + targetLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Pill(statusLabel(appointment.status), statusColor)
            }

            if (appointment.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    appointment.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "سازنده: " + appointment.createdBy.substringAfter(":", "").ifBlank { "—" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (appointment.status == "pending" && !mine) {
                Spacer(Modifier.height(2.dp))
                Row {
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تأیید")
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("رد")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddAppointmentDialog(
    role: String,
    myName: String,
    onDismiss: () -> Unit,
    onCreate: (Appointment) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Jalali.todayIso()) }
    var time by remember { mutableStateOf("10:00") }
    var target by remember { mutableStateOf("both") }

    FormDialog(
        title = "قرار جدید",
        confirmText = "ثبت قرار",
        confirmEnabled = title.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            onCreate(
                Appointment(
                    id = uid(),
                    title = title.trim(),
                    note = note.trim(),
                    date = date,
                    time = time,
                    createdBy = "$role:${myName.ifBlank { if (role == "manager") "مدیر" else "استاد" }}",
                    target = target,
                    status = "pending",
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    ) {
        AppTextField(title, { title = it }, "عنوان قرار")
        Spacer(Modifier.height(10.dp))
        AppTextField(note, { note = it }, "توضیحات (اختیاری)", singleLine = false)
        Spacer(Modifier.height(10.dp))
        JalaliDateField("تاریخ", date, { date = it })
        Spacer(Modifier.height(10.dp))
        TimeField("ساعت", time, { time = it })
        Spacer(Modifier.height(10.dp))
        DropdownSelector(
            label = "مخاطب",
            options = listOf("both", "teacher", "manager"),
            selected = target,
            display = {
                when (it) {
                    "teacher" -> "استاد"
                    "manager" -> "مدیر"
                    else -> "هر دو"
                }
            },
            onSelect = { target = it }
        )
    }
}
