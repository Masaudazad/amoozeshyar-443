package com.amozeshyar.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amozeshyar.app.data.Appointment
import com.amozeshyar.app.data.JsonStore
import com.amozeshyar.app.data.ManagerState
import com.amozeshyar.app.data.TeacherSummary
import com.amozeshyar.app.data.UiPrefs
import com.amozeshyar.app.data.statusLabel
import com.amozeshyar.app.data.uid
import com.amozeshyar.app.sync.CloudSync
import com.amozeshyar.app.util.Jalali
import com.amozeshyar.app.util.toFa
import com.google.gson.Gson
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ManagerApp(store: JsonStore<ManagerState>) {
    val state = store.value
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var showTeacherDialog by remember { mutableStateOf(false) }
    var editingTeacher by remember { mutableStateOf<TeacherSummary?>(null) }
    var deletingTeacher by remember { mutableStateOf<TeacherSummary?>(null) }

    val online = CloudSync.isValidCode(state.connectCode)

    LaunchedEffect(state.connectCode) {
        val code = state.connectCode
        if (CloudSync.isValidCode(code)) {
            while (true) {
                try {
                    val result = CloudSync.fetch(code, store.value.lastSync)
                    if (result.appointments.isNotEmpty() || result.newestSeconds > store.value.lastSync) {
                        store.update { s ->
                            CloudSync.mergeInto(s.appointments, result.appointments)
                            if (result.newestSeconds > s.lastSync) s.lastSync = result.newestSeconds
                        }
                    }
                } catch (_: Exception) {
                }
                delay(12000L)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = state.managerName.ifBlank { "آموزشیار مدیر" },
                subtitle = state.schoolName.ifBlank { "پنل مدیر • نسخه Native" },
                avatarName = state.managerName,
                online = online,
                onAction = { tab = 4 }
            )
        },
        bottomBar = {
            ManagerBottomBar(tab) { tab = it }
        },
        floatingActionButton = {
            if (tab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingTeacher = null
                        showTeacherDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "استاد جدید")
                }
            }
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (tab) {
                0 -> ManagerHome(
                    state = state,
                    onOpenTeachers = { tab = 1 },
                    onOpenAppointments = { tab = 2 }
                )
                1 -> ManagerTeachers(
                    state = state,
                    onAdd = {
                        editingTeacher = null
                        showTeacherDialog = true
                    },
                    onEdit = {
                        editingTeacher = it
                        showTeacherDialog = true
                    },
                    onDelete = { deletingTeacher = it },
                    onOpenAppointments = { tab = 2 }
                )
                2 -> AppointmentsScreen(
                    role = "manager",
                    myName = state.managerName,
                    appointments = state.appointments.toList(),
                    connectCode = state.connectCode,
                    lastSync = state.lastSync,
                    onSetCode = { code ->
                        store.update { it.connectCode = code; it.lastSync = 0L }
                    },
                    onUpsert = { appointment ->
                        store.update { s ->
                            val index = s.appointments.indexOfFirst { it.id == appointment.id }
                            if (appointment.deleted) {
                                if (index >= 0) s.appointments.removeAt(index)
                            } else if (index >= 0) {
                                s.appointments[index] = appointment
                            } else {
                                s.appointments.add(appointment)
                            }
                        }
                    },
                    onMergeRemote = { remote, newest ->
                        store.update { s ->
                            CloudSync.mergeInto(s.appointments, remote)
                            if (newest > s.lastSync) s.lastSync = newest
                        }
                    }
                )
                3 -> ManagerReports(state)
                else -> ManagerMore(
                    store = store,
                    state = state,
                    onOpenAppointments = { tab = 2 }
                )
            }
        }
    }

    if (showTeacherDialog) {
        TeacherFormDialog(
            existing = editingTeacher,
            onDismiss = { showTeacherDialog = false },
            onSave = { teacher ->
                store.update { s ->
                    val index = s.teachers.indexOfFirst { it.id == teacher.id }
                    if (index >= 0) s.teachers[index] = teacher else s.teachers.add(teacher)
                }
                showTeacherDialog = false
            }
        )
    }

    val deleteTarget = deletingTeacher
    if (deleteTarget != null) {
        ConfirmDialog(
            title = "حذف استاد",
            message = "استاد «${deleteTarget.name}» از فهرست حذف شود؟",
            onConfirm = {
                store.update { s -> s.teachers.removeAll { it.id == deleteTarget.id } }
            },
            onDismiss = { deletingTeacher = null }
        )
    }
}

@Composable
private fun ManagerBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        val items = listOf(
            Triple("خانه", Icons.Filled.Home, 0),
            Triple("اساتید", Icons.Filled.List, 1),
            Triple("قرارها", Icons.Filled.Notifications, 2),
            Triple("گزارش", Icons.Filled.Assessment, 3),
            Triple("بیشتر", Icons.Filled.Person, 4)
        )
        items.forEach { (label, icon, index) ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun ManagerHome(
    state: ManagerState,
    onOpenTeachers: () -> Unit,
    onOpenAppointments: () -> Unit
) {
    val teachers = state.teachers.toList()
    val today = Jalali.todayIso()
    val pending = state.appointments.count { it.status == "pending" }
    val todayAppointments = state.appointments.filter { it.date == today }
    val upcoming = state.appointments
        .filter { it.date >= today }
        .sortedWith(compareBy({ it.date }, { it.time }))
        .take(3)
    val totalStudents = teachers.sumOf { it.studentsCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GradientHeader(
                title = "سلام، ${state.managerName.ifBlank { "مدیر" }} 👋",
                subtitle = Jalali.faJalali(today) + " • " + Jalali.faWeekday(today),
                badge = state.schoolName.ifBlank { "مدیریت" }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        toFa(teachers.size),
                        "استاد",
                        Icons.Filled.Person,
                        Color(0xFF4F46E5),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        toFa(totalStudents),
                        "دانش‌آموز",
                        Icons.Filled.School,
                        Color(0xFF0891B2),
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        toFa(todayAppointments.size),
                        "قرار امروز",
                        Icons.Filled.DateRange,
                        Color(0xFFD97706),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        toFa(pending),
                        "در انتظار تأیید",
                        Icons.Filled.Notifications,
                        Color(0xFFDB2777),
                        Modifier.weight(1f)
                    )
                }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ManagerQuickAction(
                    title = "افزودن استاد",
                    emoji = "👨‍🏫",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTeachers
                )
                ManagerQuickAction(
                    title = "قرار جدید",
                    emoji = "🗓",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAppointments
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("وضعیت اتصال")
            }
        }
        item {
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onOpenAppointments),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (CloudSync.isValidCode(state.connectCode)) "🔗" else "📡", fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (CloudSync.isValidCode(state.connectCode)) "قرارها آنلاین همگام می‌شوند"
                            else "اتصال آنلاین قرارها برقرار نیست",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (CloudSync.isValidCode(state.connectCode)) "کد مشترک: ${state.connectCode}"
                            else "یک کد مشترک بسازید و به استاد بدهید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text("مدیریت", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("قرارهای پیش رو") {
                    TextButton(onClick = onOpenAppointments) { Text("همه") }
                }
            }
        }
        if (upcoming.isEmpty()) {
            item { EmptyState("🗓", "قرار پیش رو ندارید", "برای هماهنگی با استادها یک قرار بسازید.") }
        } else {
            items(upcoming, key = { it.id }) { appointment ->
                ManagerMiniAppointment(appointment)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("اساتید") {
                    TextButton(onClick = onOpenTeachers) { Text("مدیریت") }
                }
            }
        }
        if (teachers.isEmpty()) {
            item {
                EmptyState("👨‍🏫", "هنوز استادی ثبت نشده", "از تب اساتید با دکمه + اولین استاد را اضافه کنید.")
            }
        } else {
            items(teachers, key = { it.id }) { teacher ->
                TeacherSummaryCard(
                    teacher = teacher,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun ManagerQuickAction(title: String, emoji: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ManagerTeachers(
    state: ManagerState,
    onAdd: () -> Unit,
    onEdit: (TeacherSummary) -> Unit,
    onDelete: (TeacherSummary) -> Unit,
    onOpenAppointments: () -> Unit
) {
    val teachers = state.teachers.toList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("اساتید", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${toFa(teachers.size)} استاد • ${toFa(teachers.sumOf { it.studentsCount })} دانش‌آموز",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("استاد")
                }
            }
        }
        item {
            Card(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAppointments),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔗", fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("کد اتصال قرارها", fontWeight = FontWeight.Bold)
                        Text(
                            if (CloudSync.isValidCode(state.connectCode)) state.connectCode
                            else "هنوز کدی ساخته نشده",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    TextButton(onClick = onOpenAppointments) { Text("مدیریت") }
                }
            }
        }
        if (teachers.isEmpty()) {
            item {
                EmptyState("👨‍🏫", "استادی وجود ندارد", "با دکمه + اولین استاد را اضافه کنید.")
            }
        } else {
            items(teachers, key = { it.id }) { teacher ->
                TeacherSummaryCard(
                    teacher = teacher,
                    onEdit = { onEdit(teacher) },
                    onDelete = { onDelete(teacher) }
                )
            }
        }
    }
}

@Composable
private fun TeacherSummaryCard(
    teacher: TeacherSummary,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(teacher.name.ifBlank { "استاد" }, 50.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    teacher.name.ifBlank { "استاد بدون نام" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(teacher.subject, teacher.phone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "بدون جزئیات" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("${toFa(teacher.classesCount)} کلاس", Color(0xFF4F46E5))
                    Pill("${toFa(teacher.studentsCount)} دانش‌آموز", Color(0xFF0891B2))
                }
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "ویرایش",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ManagerMiniAppointment(appointment: Appointment) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFEF3C7)),
                contentAlignment = Alignment.Center
            ) {
                Text("🗓", fontSize = 20.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    appointment.title.ifBlank { "قرار" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    Jalali.faJalali(appointment.date) + " • " + toFa(appointment.time),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val color = when (appointment.status) {
                "accepted" -> Color(0xFF15803D)
                "declined" -> Color(0xFFB91C1C)
                else -> Color(0xFFB45309)
            }
            Pill(statusLabel(appointment.status), color)
        }
    }
}

@Composable
private fun TeacherFormDialog(
    existing: TeacherSummary?,
    onDismiss: () -> Unit,
    onSave: (TeacherSummary) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var subject by remember { mutableStateOf(existing?.subject ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var classesCount by remember { mutableStateOf((existing?.classesCount ?: 0).toString()) }
    var studentsCount by remember { mutableStateOf((existing?.studentsCount ?: 0).toString()) }

    FormDialog(
        title = if (existing == null) "استاد جدید" else "ویرایش استاد",
        confirmText = if (existing == null) "افزودن" else "ذخیره",
        confirmEnabled = name.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            val base = existing ?: TeacherSummary(id = uid(), lastActive = System.currentTimeMillis())
            onSave(
                base.copy(
                    name = name.trim(),
                    subject = subject.trim(),
                    phone = phone.trim(),
                    note = note.trim(),
                    classesCount = classesCount.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    studentsCount = studentsCount.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    lastActive = System.currentTimeMillis()
                )
            )
        }
    ) {
        AppTextField(name, { name = it }, "نام و نام خانوادگی")
        Spacer(Modifier.height(10.dp))
        AppTextField(subject, { subject = it }, "درس")
        Spacer(Modifier.height(10.dp))
        AppTextField(phone, { phone = it }, "شماره تماس", keyboardType = KeyboardType.Phone)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(classesCount, { classesCount = it }, "تعداد کلاس", Modifier.weight(1f), keyboardType = KeyboardType.Number)
            AppTextField(studentsCount, { studentsCount = it }, "تعداد دانش‌آموز", Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        Spacer(Modifier.height(10.dp))
        AppTextField(note, { note = it }, "یادداشت", singleLine = false)
    }
}

@Composable
private fun ManagerReports(state: ManagerState) {
    val appointments = state.appointments
    val pending = appointments.count { it.status == "pending" }
    val accepted = appointments.count { it.status == "accepted" }
    val declined = appointments.count { it.status == "declined" }
    val teachers = state.teachers.sortedByDescending { it.studentsCount }
    val maxStudents = teachers.maxOfOrNull { it.studentsCount }?.coerceAtLeast(1) ?: 1
    val maxAppointments = maxOf(pending, accepted, declined, 1)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("گزارش‌ها", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "نمای کلی از اساتید و قرارهای آموزشگاه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    toFa(teachers.size),
                    "استاد",
                    Icons.Filled.Person,
                    Color(0xFF4F46E5),
                    Modifier.weight(1f)
                )
                StatCard(
                    toFa(teachers.sumOf { it.classesCount }),
                    "کلاس",
                    Icons.Filled.School,
                    Color(0xFF0891B2),
                    Modifier.weight(1f)
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("وضعیت قرارها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    ReportBar("در انتظار", pending, maxAppointments, Color(0xFFD97706))
                    ReportBar("تأییدشده", accepted, maxAppointments, Color(0xFF15803D))
                    ReportBar("ردشده", declined, maxAppointments, Color(0xFFB91C1C))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "مجموع: ${toFa(appointments.size)} قرار",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            SectionTitle("گزارش اساتید")
        }
        if (teachers.isEmpty()) {
            item { EmptyState("📊", "داده‌ای برای گزارش نیست", "ابتدا استادها را در تب اساتید ثبت کنید.") }
        } else {
            items(teachers, key = { it.id }) { teacher ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(teacher.name.ifBlank { "استاد" }, 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    teacher.name.ifBlank { "استاد بدون نام" },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    listOf(teacher.subject, "${toFa(teacher.classesCount)} کلاس", "${toFa(teacher.studentsCount)} دانش‌آموز")
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Pill("${toFa(teacher.studentsCount)}", Color(0xFF0891B2))
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(
                                        (teacher.studentsCount.toFloat() / maxStudents.toFloat()).coerceIn(0f, 1f)
                                    )
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF0891B2))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportBar(label: String, count: Int, max: Int, color: Color) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(72.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth((count.toFloat() / max.toFloat()).coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(toFa(count), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ManagerMore(
    store: JsonStore<ManagerState>,
    state: ManagerState,
    onOpenAppointments: () -> Unit
) {
    val context = LocalContext.current
    var showProfile by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val text = Gson().toJson(store.value)
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "پشتیبان ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ذخیره پشتیبان", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                val parsed = Gson().fromJson(text, ManagerState::class.java)
                if (parsed != null) {
                    store.set(parsed)
                    Toast.makeText(context, "پشتیبان بازگردانی شد", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "فایل معتبر نیست", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در خواندن فایل", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(state.managerName.ifBlank { "مدیر" }, 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.managerName.ifBlank { "نام مدیر" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            state.schoolName.ifBlank { "نام آموزشگاه ثبت نشده" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showProfile = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش پروفایل")
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    MoreRow(
                        Icons.Filled.Notifications,
                        "اتصال آنلاین و قرارها",
                        if (CloudSync.isValidCode(state.connectCode)) "کد: ${state.connectCode}" else "هنوز وصل نشده",
                        onOpenAppointments
                    )
                    MoreRow(Icons.Filled.Refresh, "پشتیبان‌گیری از اطلاعات", "ذخیره فایل JSON", { exportLauncher.launch("amoozeshyar-manager-backup.json") })
                    MoreRow(Icons.Filled.Email, "بازگردانی پشتیبان", "انتخاب فایل JSON", { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) })
                    MoreRow(Icons.Filled.Phone, "درباره برنامه", "آموزشیار مدیر • نسخه Native 5.0", {
                        Toast.makeText(context, "آموزشیار مدیر — بازنویسی Native با Jetpack Compose", Toast.LENGTH_LONG).show()
                    })
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("حالت نمایش", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "خودکار", 1 to "روشن", 2 to "تیره").forEach { (mode, label) ->
                            FilterChip(
                                selected = UiPrefs.themeMode == mode,
                                onClick = { UiPrefs.setTheme(context, mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "رهنمود سریع",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "کد اتصال قرارها را با استاد به اشتراک بگذارید. هر دو طرف باید همان کد را وارد کنند تا قرارها "
                            + "به‌صورت آنلاین و رمزنگاری‌شده همگام شوند. نیازی به سرور اختصاصی نیست.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    if (showProfile) {
        ProfileDialog(
            name = state.managerName,
            school = state.schoolName,
            onDismiss = { showProfile = false },
            onSave = { name, school ->
                store.update {
                    it.managerName = name
                    it.schoolName = school
                }
                showProfile = false
            }
        )
    }
}
