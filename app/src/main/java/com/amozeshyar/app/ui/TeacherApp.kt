package com.amozeshyar.app.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.amozeshyar.app.data.AttendanceRecord
import com.amozeshyar.app.data.Behavior
import com.amozeshyar.app.data.ClassRoom
import com.amozeshyar.app.data.Exam
import com.amozeshyar.app.data.JsonStore
import com.amozeshyar.app.data.ScheduleSlot
import com.amozeshyar.app.data.Student
import com.amozeshyar.app.data.TeacherBackupIO
import com.amozeshyar.app.data.TeacherState
import com.amozeshyar.app.data.UiPrefs
import com.amozeshyar.app.data.WEEK_DAYS
import com.amozeshyar.app.data.attendanceLabel
import com.amozeshyar.app.data.statusLabel
import com.amozeshyar.app.data.uid
import com.amozeshyar.app.sync.CloudSync
import com.amozeshyar.app.util.Jalali
import com.amozeshyar.app.util.toFa
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun TeacherApp(store: JsonStore<TeacherState>) {
    val state = store.value
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var openClassId by remember { mutableStateOf<String?>(null) }
    var showClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<ClassRoom?>(null) }
    var deletingClass by remember { mutableStateOf<ClassRoom?>(null) }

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

    BackHandler(enabled = openClassId != null) {
        openClassId = null
    }

    val currentClassId = openClassId
    if (currentClassId != null) {
        ClassDetailScreen(store, currentClassId, onBack = { openClassId = null })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = state.teacherName.ifBlank { "آموزشیار" },
                subtitle = state.schoolName.ifBlank { "پنل استاد • نسخه Native" },
                avatarName = state.teacherName,
                online = online,
                onAction = { tab = 4 }
            )
        },
        bottomBar = {
            TeacherBottomBar(tab) { tab = it }
        },
        floatingActionButton = {
            if (tab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingClass = null
                        showClassDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "کلاس جدید")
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
                0 -> TeacherHome(
                    state = state,
                    onOpenClasses = { tab = 1 },
                    onOpenClass = { openClassId = it },
                    onOpenAppointments = { tab = 3 }
                )
                1 -> TeacherClasses(
                    state = state,
                    onOpenClass = { openClassId = it },
                    onAdd = {
                        editingClass = null
                        showClassDialog = true
                    },
                    onEdit = {
                        editingClass = it
                        showClassDialog = true
                    },
                    onDelete = { deletingClass = it }
                )
                2 -> TeacherSchedule(store, state)
                3 -> AppointmentsScreen(
                    role = "teacher",
                    myName = state.teacherName,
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
                else -> TeacherMore(
                    store = store,
                    state = state,
                    onOpenAppointments = { tab = 3 }
                )
            }
        }
    }

    if (showClassDialog) {
        ClassFormDialog(
            existing = editingClass,
            onDismiss = { showClassDialog = false },
            onSave = { newClass ->
                store.update { s ->
                    val index = s.classes.indexOfFirst { it.id == newClass.id }
                    if (index >= 0) s.classes[index] = newClass else s.classes.add(newClass)
                }
                showClassDialog = false
            }
        )
    }

    val deleteClass = deletingClass
    if (deleteClass != null) {
        ConfirmDialog(
            title = "حذف کلاس",
            message = "کلاس «${deleteClass.name}» و همه اطلاعات آن حذف شود؟",
            onConfirm = {
                store.update { s -> s.classes.removeAll { it.id == deleteClass.id } }
            },
            onDismiss = { deletingClass = null }
        )
    }
}

@Composable
private fun TeacherBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        val items = listOf(
            Triple("خانه", Icons.Filled.Home, 0),
            Triple("کلاس‌ها", Icons.Filled.List, 1),
            Triple("برنامه", Icons.Filled.DateRange, 2),
            Triple("قرارها", Icons.Filled.Notifications, 3),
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
private fun TeacherHome(
    state: TeacherState,
    onOpenClasses: () -> Unit,
    onOpenClass: (String) -> Unit,
    onOpenAppointments: () -> Unit
) {
    val classes = state.classes.toList()
    val studentsCount = classes.sumOf { it.students.size }
    val pending = state.appointments.count { it.status == "pending" }
    val today = Jalali.todayIso()
    val todayAppointments = state.appointments.filter { it.date == today }
    val upcoming = state.appointments
        .filter { it.date >= today }
        .sortedWith(compareBy({ it.date }, { it.time }))
        .take(3)
    val todaySlots = state.schedule.filter { it.day == currentWeekdayIndex() }.sortedBy { it.start }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GradientHeader(
                title = "سلام، ${state.teacherName.ifBlank { "استاد" }} 👋",
                subtitle = Jalali.faJalali(today) + " • " + Jalali.faWeekday(today),
                badge = state.schoolName.ifBlank { null }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        toFa(classes.size),
                        "کلاس",
                        Icons.Filled.School,
                        Color(0xFF4F46E5),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        toFa(studentsCount),
                        "دانش‌آموز",
                        Icons.Filled.Person,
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
                QuickAction(
                    title = "ثبت حضور",
                    emoji = "✅",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenClasses
                )
                QuickAction(
                    title = "قرار جدید",
                    emoji = "🗓",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAppointments
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("برنامه امروز") {
                    Text(
                        "${toFa(todaySlots.size)} زنگ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (todaySlots.isEmpty()) {
            item {
                EmptyState("☕", "امروز کلاسی در برنامه نیست", "می‌توانید از تب «برنامه» زنگ‌های هفتگی را اضافه کنید.")
            }
        } else {
            items(todaySlots, key = { it.id }) { slot ->
                ScheduleRow(slot = slot, onEdit = null, onDelete = null)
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
            item { EmptyState("🗓", "قرار پیش رو ندارید", "برای هماهنگی با مدیر یک قرار بسازید.") }
        } else {
            items(upcoming, key = { it.id }) { appointment ->
                MiniAppointmentCard(appointment)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("کلاس‌های من") {
                    TextButton(onClick = onOpenClasses) { Text("مدیریت") }
                }
            }
        }
        if (classes.isEmpty()) {
            item {
                EmptyState("📚", "اولین کلاس را بسازید", "از تب کلاس‌ها با دکمه + یک کلاس اضافه کنید.")
            }
        } else {
            items(classes, key = { it.id }) { classroom ->
                TeacherClassCard(
                    classroom = classroom,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = { onOpenClass(classroom.id) }
                )
            }
        }
    }
}

@Composable
private fun QuickAction(title: String, emoji: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier
            .clickable(onClick = onClick),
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
private fun TeacherClasses(
    state: TeacherState,
    onOpenClass: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (ClassRoom) -> Unit,
    onDelete: (ClassRoom) -> Unit
) {
    val classes = state.classes.toList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("کلاس‌های من", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${toFa(classes.size)} کلاس • ${toFa(classes.sumOf { it.students.size })} دانش‌آموز",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("کلاس")
                }
            }
        }
        if (classes.isEmpty()) {
            item {
                EmptyState("📚", "کلاسی وجود ندارد", "با دکمه + اولین کلاس خود را بسازید.")
            }
        } else {
            items(classes, key = { it.id }) { classroom ->
                TeacherClassCard(
                    classroom = classroom,
                    onClick = { onOpenClass(classroom.id) },
                    onEdit = { onEdit(classroom) },
                    onDelete = { onDelete(classroom) }
                )
            }
        }
    }
}

@Composable
fun TeacherClassCard(
    classroom: ClassRoom,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Card(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(classroom.icon.ifBlank { "📚" }, fontSize = 26.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    classroom.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(classroom.subject, classroom.grade).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "کلاس آموزشی" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("${toFa(classroom.students.size)} دانش‌آموز", Color(0xFF4F46E5))
                    Pill("${toFa(classroom.exams.size)} آزمون", Color(0xFF0891B2))
                }
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "ویرایش", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun MiniAppointmentCard(appointment: Appointment) {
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
private fun ClassFormDialog(
    existing: ClassRoom?,
    onDismiss: () -> Unit,
    onSave: (ClassRoom) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var subject by remember { mutableStateOf(existing?.subject ?: "") }
    var grade by remember { mutableStateOf(existing?.grade ?: "") }
    var icon by remember { mutableStateOf(existing?.icon ?: "📚") }
    val icons = listOf("📚", "🧮", "🧪", "🌍", "🎨", "💻", "📖", "🎵", "⚽", "🧠")

    FormDialog(
        title = if (existing == null) "کلاس جدید" else "ویرایش کلاس",
        confirmText = if (existing == null) "ساخت کلاس" else "ذخیره",
        confirmEnabled = name.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            val base = existing ?: ClassRoom(id = uid(), createdAt = System.currentTimeMillis())
            onSave(
                base.copy(
                    name = name.trim(),
                    subject = subject.trim(),
                    grade = grade.trim(),
                    icon = icon
                )
            )
        }
    ) {
        AppTextField(name, { name = it }, "نام کلاس")
        Spacer(Modifier.height(10.dp))
        AppTextField(subject, { subject = it }, "درس")
        Spacer(Modifier.height(10.dp))
        AppTextField(grade, { grade = it }, "پایه / گروه")
        Spacer(Modifier.height(12.dp))
        Text("آیکون کلاس", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icons.forEach { item ->
                FilterChip(
                    selected = icon == item,
                    onClick = { icon = item },
                    label = { Text(item, fontSize = 20.sp) }
                )
            }
        }
    }
}

@Composable
private fun ClassDetailScreen(
    store: JsonStore<TeacherState>,
    classId: String,
    onBack: () -> Unit
) {
    val state = store.value
    val classroom = state.classes.find { it.id == classId }
    if (classroom == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("کلاس پیدا نشد")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onBack) { Text("بازگشت") }
            }
        }
        return
    }

    var tab by remember { mutableStateOf(0) }
    var showStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }
    var showExamDialog by remember { mutableStateOf(false) }
    var showBehaviorDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "بازگشت")
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(classroom.icon.ifBlank { "📚" }, fontSize = 22.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        classroom.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOf(classroom.subject, classroom.grade).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "کلاس آموزشی" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Pill("${toFa(classroom.students.size)} نفر", Color(0xFF4F46E5))
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            TabRow(selectedTabIndex = tab) {
                val titles = listOf("دانش‌آموزان", "حضور", "نمرات", "رفتار")
                titles.forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title) }
                    )
                }
            }
            when (tab) {
                0 -> StudentsTab(
                    classroom = classroom,
                    onAdd = {
                        editingStudent = null
                        showStudentDialog = true
                    },
                    onEdit = {
                        editingStudent = it
                        showStudentDialog = true
                    },
                    onDelete = { deletingStudent = it }
                )
                1 -> AttendanceTab(store, classroom)
                2 -> GradesTab(store, classroom, onAddExam = { showExamDialog = true })
                else -> BehaviorsTab(
                    classroom = classroom,
                    onAdd = { showBehaviorDialog = true }
                )
            }
        }
    }

    if (showStudentDialog) {
        StudentFormDialog(
            existing = editingStudent,
            onDismiss = { showStudentDialog = false },
            onSave = { student ->
                store.update { s ->
                    val cc = s.classes.find { it.id == classId } ?: return@update
                    val index = cc.students.indexOfFirst { it.id == student.id }
                    if (index >= 0) cc.students[index] = student else cc.students.add(student)
                }
                showStudentDialog = false
            }
        )
    }

    val deleteStudent = deletingStudent
    if (deleteStudent != null) {
        ConfirmDialog(
            title = "حذف دانش‌آموز",
            message = "«${deleteStudent.name}» از این کلاس حذف شود؟",
            onConfirm = {
                store.update { s ->
                    val cc = s.classes.find { it.id == classId } ?: return@update
                    cc.students.removeAll { it.id == deleteStudent.id }
                    cc.attendance.removeAll { it.studentId == deleteStudent.id }
                    cc.behaviors.removeAll { it.studentId == deleteStudent.id }
                }
            },
            onDismiss = { deletingStudent = null }
        )
    }

    if (showExamDialog) {
        ExamFormDialog(
            onDismiss = { showExamDialog = false },
            onSave = { exam ->
                store.update { s ->
                    s.classes.find { it.id == classId }?.exams?.add(exam)
                }
                showExamDialog = false
            }
        )
    }

    if (showBehaviorDialog) {
        BehaviorFormDialog(
            students = classroom.students.toList(),
            onDismiss = { showBehaviorDialog = false },
            onSave = { behavior ->
                store.update { s ->
                    s.classes.find { it.id == classId }?.behaviors?.add(behavior)
                }
                showBehaviorDialog = false
            }
        )
    }
}

@Composable
private fun StudentsTab(
    classroom: ClassRoom,
    onAdd: () -> Unit,
    onEdit: (Student) -> Unit,
    onDelete: (Student) -> Unit
) {
    val students = classroom.students.toList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${toFa(students.size)} دانش‌آموز",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن")
                }
            }
        }
        if (students.isEmpty()) {
            item { EmptyState("🧑‍🎓", "دانش‌آموزی ثبت نشده", "با دکمه افزودن، لیست کلاس را کامل کنید.") }
        } else {
            items(students, key = { it.id }) { student ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(student.name, 42.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(student.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(
                                    if (student.code.isNotBlank()) "کد: ${toFa(student.code)}" else "بدون کد",
                                    if (student.phone.isNotBlank()) toFa(student.phone) else ""
                                ).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onEdit(student) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "ویرایش", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onDelete(student) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentFormDialog(
    existing: Student?,
    onDismiss: () -> Unit,
    onSave: (Student) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    FormDialog(
        title = if (existing == null) "دانش‌آموز جدید" else "ویرایش دانش‌آموز",
        confirmEnabled = name.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            val base = existing ?: Student(id = uid())
            onSave(base.copy(name = name.trim(), code = code.trim(), phone = phone.trim(), note = note.trim()))
        }
    ) {
        AppTextField(name, { name = it }, "نام و نام خانوادگی")
        Spacer(Modifier.height(10.dp))
        AppTextField(code, { code = it }, "کد دانش‌آموزی")
        Spacer(Modifier.height(10.dp))
        AppTextField(phone, { phone = it }, "شماره تماس", keyboardType = KeyboardType.Phone)
        Spacer(Modifier.height(10.dp))
        AppTextField(note, { note = it }, "یادداشت", singleLine = false)
    }
}

@Composable
private fun AttendanceTab(store: JsonStore<TeacherState>, classroom: ClassRoom) {
    var date by remember { mutableStateOf(Jalali.todayIso()) }
    val students = classroom.students.toList()
    val records = classroom.attendance.filter { it.date == date }
    val present = records.count { it.status == "present" }
    val absent = records.count { it.status == "absent" }
    val late = records.count { it.status == "late" }

    fun setStatus(studentId: String, status: String) {
        store.update { s ->
            val cc = s.classes.find { it.id == classroom.id } ?: return@update
            cc.attendance.removeAll { it.date == date && it.studentId == studentId }
            cc.attendance.add(AttendanceRecord(studentId = studentId, status = status, date = date))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    JalaliDateField("تاریخ حضور", date, { date = it })
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("${toFa(present)} حاضر", Color(0xFF15803D))
                        Pill("${toFa(absent)} غایب", Color(0xFFB91C1C))
                        Pill("${toFa(late)} تأخیر", Color(0xFFB45309))
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            store.update { s ->
                                val cc = s.classes.find { it.id == classroom.id } ?: return@update
                                cc.attendance.removeAll { it.date == date }
                                cc.students.forEach {
                                    cc.attendance.add(AttendanceRecord(studentId = it.id, status = "present", date = date))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("همه حاضر")
                    }
                }
            }
        }
        if (students.isEmpty()) {
            item { EmptyState("🧑‍🎓", "دانش‌آموزی نیست", "ابتدا از تب دانش‌آموزان، افراد کلاس را اضافه کنید.") }
        } else {
            items(students, key = { it.id }) { student ->
                val status = records.find { it.studentId == student.id }?.status ?: "present"
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(student.name, 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(student.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Pill(attendanceLabel(status), when (status) {
                                "absent" -> Color(0xFFB91C1C)
                                "late" -> Color(0xFFB45309)
                                else -> Color(0xFF15803D)
                            })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("present" to "حاضر", "absent" to "غایب", "late" to "تأخیر", "excused" to "مرخصی").forEach { (key, label) ->
                                FilterChip(
                                    selected = status == key,
                                    onClick = { setStatus(student.id, key) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradesTab(store: JsonStore<TeacherState>, classroom: ClassRoom, onAddExam: () -> Unit) {
    val exams = classroom.exams.toList()
    var selectedExamId by remember(exams) { mutableStateOf(exams.firstOrNull()?.id ?: "") }
    val exam = exams.find { it.id == selectedExamId } ?: exams.firstOrNull()
    val students = classroom.students.toList()
    val scores = if (exam != null) classroom.grades[exam.id] ?: emptyMap() else emptyMap()
    val filled = scores.values.count { it > 0 }

    if (exam == null) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState("📝", "آزمونی ثبت نشده", "برای ثبت نمره، ابتدا یک آزمون بسازید.")
            Button(onClick = onAddExam, shape = RoundedCornerShape(14.dp)) { Text("ساخت آزمون") }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    DropdownSelector(
                        label = "آزمون",
                        options = exams,
                        selected = exam,
                        display = { it.title + " (از ${toFa(formatScore(it.max))})" },
                        onSelect = { selectedExamId = it.id }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill("${toFa(filled)} از ${toFa(students.size)} نمره", Color(0xFF0891B2))
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onAddExam) { Text("آزمون جدید") }
                    }
                }
            }
        }
        if (students.isEmpty()) {
            item { EmptyState("🧑‍🎓", "دانش‌آموزی نیست", "ابتدا دانش‌آموزان کلاس را اضافه کنید.") }
        } else {
            items(students, key = { it.id }) { student ->
                val value = scores[student.id]
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(student.name, 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(student.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        OutlinedTextField(
                            value = if (value == null) "" else formatScore(value),
                            onValueChange = { raw ->
                                store.update { s ->
                                    val cc = s.classes.find { it.id == classroom.id } ?: return@update
                                    val map = cc.grades.getOrPut(exam.id) { mutableMapOf() }
                                    val number = raw.replace("٫", ".").toDoubleOrNull()
                                    if (number == null || raw.isBlank()) map.remove(student.id) else map[student.id] = number.coerceIn(0.0, exam.max)
                                }
                            },
                            modifier = Modifier.width(92.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text("/ ${toFa(formatScore(exam.max))}") }
                        )
                    }
                }
            }
        }
    }
}

private fun formatScore(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
}

@Composable
private fun ExamFormDialog(onDismiss: () -> Unit, onSave: (Exam) -> Unit) {
    var title by remember { mutableStateOf("") }
    var max by remember { mutableStateOf("20") }
    var date by remember { mutableStateOf(Jalali.todayIso()) }

    FormDialog(
        title = "آزمون جدید",
        confirmEnabled = title.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                Exam(
                    id = uid(),
                    title = title.trim(),
                    max = max.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 20.0,
                    date = date
                )
            )
        }
    ) {
        AppTextField(title, { title = it }, "عنوان آزمون")
        Spacer(Modifier.height(10.dp))
        AppTextField(max, { max = it }, "نمره کل", keyboardType = KeyboardType.Decimal)
        Spacer(Modifier.height(10.dp))
        JalaliDateField("تاریخ آزمون", date, { date = it })
    }
}

@Composable
private fun BehaviorsTab(classroom: ClassRoom, onAdd: () -> Unit) {
    val behaviors = classroom.behaviors.sortedWith(compareByDescending<Behavior> { it.date }.thenByDescending { it.time }).toList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${toFa(behaviors.size)} مورد ثبت‌شده",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت رفتار")
                }
            }
        }
        if (behaviors.isEmpty()) {
            item { EmptyState("🌟", "رفتاری ثبت نشده", "تشویق یا تذکرهای کلاس را اینجا ثبت کنید.") }
        } else {
            items(behaviors, key = { it.id }) { behavior ->
                val studentName = classroom.students.find { it.id == behavior.studentId }?.name ?: "دانش‌آموز"
                val positive = behavior.kind == "positive"
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (positive) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (positive) "🌟" else "⚠️", fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(studentName, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Pill(
                                    if (positive) "+${toFa(behavior.points)}" else "-${toFa(behavior.points)}",
                                    if (positive) Color(0xFF15803D) else Color(0xFFB91C1C)
                                )
                            }
                            if (behavior.title.isNotBlank()) {
                                Text(behavior.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            }
                            if (behavior.note.isNotBlank()) {
                                Text(behavior.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                Jalali.faJalali(behavior.date) + " • " + toFa(behavior.time),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BehaviorFormDialog(
    students: List<Student>,
    onDismiss: () -> Unit,
    onSave: (Behavior) -> Unit
) {
    var studentId by remember { mutableStateOf(students.firstOrNull()?.id ?: "") }
    var kind by remember { mutableStateOf("positive") }
    var title by remember { mutableStateOf("") }
    var points by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }

    FormDialog(
        title = "ثبت رفتار",
        confirmEnabled = students.isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            val now = Calendar.getInstance()
            onSave(
                Behavior(
                    id = uid(),
                    studentId = studentId,
                    kind = kind,
                    title = title.trim(),
                    points = points.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    note = note.trim(),
                    date = Jalali.todayIso(),
                    time = String.format("%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
                )
            )
        }
    ) {
        if (students.isEmpty()) {
            Text("ابتدا دانش‌آموز اضافه کنید.", color = MaterialTheme.colorScheme.error)
        } else {
            DropdownSelector(
                label = "دانش‌آموز",
                options = students.map { it.id },
                selected = studentId,
                display = { id -> students.find { it.id == id }?.name ?: "" },
                onSelect = { studentId = it }
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = kind == "positive",
                    onClick = { kind = "positive" },
                    label = { Text("تشویق 🌟") }
                )
                FilterChip(
                    selected = kind == "negative",
                    onClick = { kind = "negative" },
                    label = { Text("تذکر ⚠️") }
                )
            }
            Spacer(Modifier.height(10.dp))
            AppTextField(title, { title = it }, "عنوان (اختیاری)")
            Spacer(Modifier.height(10.dp))
            AppTextField(points, { points = it }, "امتیاز", keyboardType = KeyboardType.Number)
            Spacer(Modifier.height(10.dp))
            AppTextField(note, { note = it }, "توضیح", singleLine = false)
        }
    }
}

@Composable
private fun TeacherSchedule(store: JsonStore<TeacherState>, state: TeacherState) {
    var showSlotDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<ScheduleSlot?>(null) }
    var deletingSlot by remember { mutableStateOf<ScheduleSlot?>(null) }
    val slots = state.schedule.toList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("برنامه هفتگی", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${toFa(slots.size)} زنگ ثبت‌شده",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingSlot = null
                        showSlotDialog = true
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("زنگ")
                }
            }
        }
        items(WEEK_DAYS.indices.toList(), key = { it }) { day ->
            val daySlots = slots.filter { it.day == day }.sortedBy { it.start }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            WEEK_DAYS[day],
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (daySlots.isEmpty()) "خالی" else "${toFa(daySlots.size)} زنگ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (daySlots.isEmpty()) {
                        Text(
                            "برای این روز کلاسی ثبت نشده.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else {
                        daySlots.forEach { slot ->
                            ScheduleRow(
                                slot = slot,
                                onEdit = {
                                    editingSlot = slot
                                    showSlotDialog = true
                                },
                                onDelete = { deletingSlot = slot }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSlotDialog) {
        ScheduleFormDialog(
            existing = editingSlot,
            onDismiss = { showSlotDialog = false },
            onSave = { slot ->
                store.update { s ->
                    val index = s.schedule.indexOfFirst { it.id == slot.id }
                    if (index >= 0) s.schedule[index] = slot else s.schedule.add(slot)
                }
                showSlotDialog = false
            }
        )
    }

    val deleteSlot = deletingSlot
    if (deleteSlot != null) {
        ConfirmDialog(
            title = "حذف زنگ",
            message = "زنگ «${deleteSlot.title}» از برنامه حذف شود؟",
            onConfirm = {
                store.update { s -> s.schedule.removeAll { it.id == deleteSlot.id } }
            },
            onDismiss = { deletingSlot = null }
        )
    }
}

@Composable
fun ScheduleRow(slot: ScheduleSlot, onEdit: (() -> Unit)?, onDelete: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                toFa(slot.start) + " - " + toFa(slot.end),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(slot.title.ifBlank { "زنگ" }, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (slot.room.isNotBlank()) {
                Text(slot.room, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "ویرایش", modifier = Modifier.size(18.dp))
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ScheduleFormDialog(
    existing: ScheduleSlot?,
    onDismiss: () -> Unit,
    onSave: (ScheduleSlot) -> Unit
) {
    var day by remember { mutableStateOf(existing?.day ?: 0) }
    var start by remember { mutableStateOf(existing?.start ?: "08:00") }
    var end by remember { mutableStateOf(existing?.end ?: "09:30") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }

    FormDialog(
        title = if (existing == null) "زنگ جدید" else "ویرایش زنگ",
        confirmEnabled = title.trim().isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            val base = existing ?: ScheduleSlot(id = uid())
            onSave(
                base.copy(
                    day = day,
                    start = start,
                    end = end,
                    title = title.trim(),
                    room = room.trim()
                )
            )
        }
    ) {
        DropdownSelector(
            label = "روز",
            options = WEEK_DAYS.indices.toList(),
            selected = day,
            display = { WEEK_DAYS[it] },
            onSelect = { day = it }
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField("شروع", start, { start = it }, Modifier.weight(1f))
            TimeField("پایان", end, { end = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        AppTextField(title, { title = it }, "عنوان کلاس")
        Spacer(Modifier.height(10.dp))
        AppTextField(room, { room = it }, "کلاس / مکان")
    }
}

@Composable
private fun TeacherMore(
    store: JsonStore<TeacherState>,
    state: TeacherState,
    onOpenAppointments: () -> Unit
) {
    val context = LocalContext.current
    var showProfile by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val text = TeacherBackupIO.encode(store.value)
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "پشتیبان استاد ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ذخیره پشتیبان", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                val parsed = text?.let { TeacherBackupIO.decode(it) }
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
                    Avatar(state.teacherName.ifBlank { "استاد" }, 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.teacherName.ifBlank { "نام استاد" },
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
                    MoreRow(Icons.Filled.Notifications, "اتصال آنلاین و قرارها", if (CloudSync.isValidCode(state.connectCode)) "کد: ${state.connectCode}" else "هنوز وصل نشده", onOpenAppointments)
                    MoreRow(Icons.Filled.Refresh, "پشتیبان‌گیری از اطلاعات", "ذخیره فایل JSON برای نسخه مدیر", { exportLauncher.launch(TeacherBackupIO.fileName(store.value)) })
                    MoreRow(Icons.Filled.Email, "بازگردانی پشتیبان", "انتخاب فایل JSON", { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) })
                    MoreRow(Icons.Filled.Phone, "درباره برنامه", "آموزشیار ۴۴۳ • نسخه Native 5.0", {
                        Toast.makeText(context, "آموزشیار ۴۴۳ — بازنویسی Native با Jetpack Compose", Toast.LENGTH_LONG).show()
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
                    Text("رهنمود سریع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "برای هماهنگی آنلاین، همان کد اتصال را در نسخه «آموزشیار مدیر» وارد کنید. "
                            + "قرارها روی یک کانال رمزنگاری‌شده همگام می‌شوند و نیازی به سرور اختصاصی ندارید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    if (showProfile) {
        ProfileDialog(
            name = state.teacherName,
            school = state.schoolName,
            onDismiss = { showProfile = false },
            onSave = { name, school ->
                store.update {
                    it.teacherName = name
                    it.schoolName = school
                }
                showProfile = false
            }
        )
    }
}

@Composable
fun ProfileDialog(
    name: String,
    school: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var nameValue by remember { mutableStateOf(name) }
    var schoolValue by remember { mutableStateOf(school) }

    FormDialog(
        title = "پروفایل",
        onDismiss = onDismiss,
        onConfirm = { onSave(nameValue.trim(), schoolValue.trim()) }
    ) {
        AppTextField(nameValue, { nameValue = it }, "نام و نام خانوادگی")
        Spacer(Modifier.height(10.dp))
        AppTextField(schoolValue, { schoolValue = it }, "نام آموزشگاه")
    }
}

private fun currentWeekdayIndex(): Int {
    return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> 0
        Calendar.SUNDAY -> 1
        Calendar.MONDAY -> 2
        Calendar.TUESDAY -> 3
        Calendar.WEDNESDAY -> 4
        Calendar.THURSDAY -> 5
        else -> 6
    }
}
