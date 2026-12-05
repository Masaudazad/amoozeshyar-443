package com.amozeshyar.app.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amozeshyar.app.data.ImportedTeacher
import com.amozeshyar.app.data.JsonStore
import com.amozeshyar.app.data.ManagerState
import com.amozeshyar.app.data.ReportEngine
import com.amozeshyar.app.data.StudentReport
import com.amozeshyar.app.data.TeacherBackupIO
import com.amozeshyar.app.data.UiPrefs
import com.amozeshyar.app.data.uid
import com.amozeshyar.app.util.Jalali
import com.amozeshyar.app.util.toFa
import com.google.gson.Gson

@Composable
fun ManagerApp(store: JsonStore<ManagerState>) {
    val state = store.value
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var openStudentKey by remember { mutableStateOf<String?>(null) }
    var showProfile by remember { mutableStateOf(false) }
    val reports = ReportEngine.buildStudentReports(state.imports)
    val openReport = reports.find { it.key == openStudentKey }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            var added = 0
            var updated = 0
            var failed = 0
            uris.forEach { uri ->
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                val teacher = text?.let { TeacherBackupIO.decode(it) }
                if (teacher == null) {
                    failed++
                } else {
                    val imported = ImportedTeacher(
                        id = uid(),
                        teacherName = teacher.teacherName.ifBlank { "استاد بدون نام" },
                        schoolName = teacher.schoolName,
                        importedAt = System.currentTimeMillis(),
                        sourceFile = uri.lastPathSegment ?: "",
                        classes = teacher.classes.toMutableList()
                    )
                    store.update { s ->
                        val index = s.imports.indexOfFirst {
                            it.teacherName.trim() == imported.teacherName.trim() &&
                                it.schoolName.trim() == imported.schoolName.trim()
                        }
                        if (index >= 0) {
                            s.imports[index] = imported.copy(id = s.imports[index].id)
                            updated++
                        } else {
                            s.imports.add(imported)
                            added++
                        }
                    }
                }
            }
            Toast.makeText(
                context,
                "ایمپورت: ${toFa(added)} جدید، ${toFa(updated)} به‌روزرسانی، ${toFa(failed)} نامعتبر",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    BackHandler(enabled = openReport != null) { openStudentKey = null }

    if (openReport != null) {
        StudentReportScreen(
            report = openReport,
            managerName = state.managerName,
            schoolName = state.schoolName,
            onBack = { openStudentKey = null }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = state.managerName.ifBlank { "آموزش‌یار مدیر" },
                subtitle = state.schoolName.ifBlank { "پنل مدیریت • فقط خواندنی" },
                avatarName = state.managerName,
                online = false,
                onAction = { tab = 3 }
            )
        },
        bottomBar = {
            ManagerBottomBar(tab) { tab = it }
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (tab) {
                0 -> ManagerHome(
                    imports = state.imports,
                    reports = reports,
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onStudents = { tab = 1 },
                    onOpenStudent = { openStudentKey = it }
                )
                1 -> ManagerStudents(
                    reports = reports,
                    onOpenStudent = { openStudentKey = it },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
                2 -> ManagerReports(imports = state.imports, reports = reports)
                else -> ManagerMore(
                    store = store,
                    state = state,
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onEditProfile = { showProfile = true }
                )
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

@Composable
private fun ManagerBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        val items = listOf(
            Triple("خانه", Icons.Filled.Home, 0),
            Triple("فراگیران", Icons.Filled.List, 1),
            Triple("گزارش‌ها", Icons.Filled.Assessment, 2),
            Triple("بیشتر", Icons.Filled.Person, 3)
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
    imports: List<ImportedTeacher>,
    reports: List<StudentReport>,
    onImport: () -> Unit,
    onStudents: () -> Unit,
    onOpenStudent: (String) -> Unit
) {
    val totalClasses = imports.sumOf { it.classes.size }
    val overall = averageOrNull(reports.mapNotNull { it.average })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GradientHeader(
                title = "پنل مدیریت آموزشیار",
                subtitle = Jalali.faJalali(Jalali.todayIso()) + " • نسخه فقط خواندنی",
                badge = "۴۴۳"
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(toFa(imports.size), "استاد", Icons.Filled.Person, Color(0xFF4F46E5), Modifier.weight(1f))
                    StatCard(toFa(reports.size), "فراگیر", Icons.Filled.School, Color(0xFF0891B2), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(toFa(totalClasses), "کلاس", Icons.Filled.List, Color(0xFFD97706), Modifier.weight(1f))
                    StatCard(overall?.let { toFa(format1(it)) } ?: "—", "میانگین کل", Icons.Filled.Assessment, Color(0xFFDB2777), Modifier.weight(1f))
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
                ManagerQuickAction("ایمپورت پشتیبان", "📥", Modifier.weight(1f), onImport)
                ManagerQuickAction("کارنامه فراگیران", "📊", Modifier.weight(1f), onStudents)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("اساتید ایمپورت‌شده") {
                    TextButton(onClick = onImport) { Text("ایمپورت") }
                }
            }
        }
        if (imports.isEmpty()) {
            item {
                EmptyState("📥", "هنوز پشتیبانی ایمپورت نشده", "از نسخه استاد فایل پشتیبان بگیرید و همان فایل را اینجا ایمپورت کنید.")
            }
            item {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Button(onClick = onImport, shape = RoundedCornerShape(14.dp)) { Text("انتخاب فایل پشتیبان استاد") }
                }
            }
        } else {
            items(imports, key = { it.id }) { teacher ->
                ImportedTeacherCard(teacher)
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SectionTitle("پیشنهاد سریع") {
                        TextButton(onClick = onStudents) { Text("همه فراگیران") }
                    }
                }
            }
            val top = reports.filter { it.rank != null }.take(3)
            items(top, key = { it.key }) { report ->
                StudentRow(report = report, onClick = { onOpenStudent(report.key) })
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
private fun ImportedTeacherCard(teacher: ImportedTeacher) {
    val students = teacher.classes.flatMap { it.students }.map { it.code.ifBlank { it.name } }.distinct().size
    val exams = teacher.classes.sumOf { it.exams.size }
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(teacher.teacherName.ifBlank { "استاد" }, 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    teacher.teacherName.ifBlank { "استاد بدون نام" },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(
                        teacher.schoolName.ifBlank { "آموزشگاه" },
                        "${toFa(teacher.classes.size)} کلاس",
                        "${toFa(students)} فراگیر",
                        "${toFa(exams)} آزمون"
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                Text(
                    "ایمپورت: ${relativeTime(teacher.importedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Pill(toFa(teacher.classes.size), Color(0xFF4F46E5))
        }
    }
}

@Composable
private fun ManagerStudents(
    reports: List<StudentReport>,
    onOpenStudent: (String) -> Unit,
    onImport: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = reports.filter {
        query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) ||
            it.code.contains(query.trim(), ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("کارنامه فراگیران", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "${toFa(reports.size)} فراگیر از ${toFa(reports.sumOf { it.teachersCount })} ارتباط استاد",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            AppTextField(query, { query = it }, "جستجوی نام یا کد فراگیر")
        }
        if (reports.isEmpty()) {
            item { EmptyState("📥", "داده‌ای وجود ندارد", "ابتدا فایل پشتیبان استاد را ایمپورت کنید.") }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Button(onClick = onImport, shape = RoundedCornerShape(14.dp)) { Text("ایمپورت پشتیبان") }
                }
            }
        } else if (filtered.isEmpty()) {
            item { EmptyState("🔎", "فراگیری پیدا نشد", "عبارت جستجو را تغییر دهید.") }
        } else {
            items(filtered, key = { it.key }) { report ->
                StudentRow(report, onClick = { onOpenStudent(report.key) })
            }
        }
    }
}

@Composable
private fun StudentRow(report: StudentReport, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(report.name, 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(report.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(
                        if (report.code.isNotBlank()) "کد ${toFa(report.code)}" else "بدون کد",
                        "${toFa(report.courses.size)} درس",
                        "${toFa(report.totalExams)} آزمون"
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    report.average?.let { toFa(format1(it)) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    report.rank?.let { "رتبه ${toFa(it)}" } ?: "بدون رتبه",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ManagerReports(imports: List<ImportedTeacher>, reports: List<StudentReport>) {
    val subjectAverages = ReportEngine.subjectAverages(imports)
    val teacherAverages = ReportEngine.teacherAverages(imports)
    val graded = reports.filter { it.average != null }
    val overall = averageOrNull(graded.mapNotNull { it.average })
    val maxSubject = subjectAverages.maxOfOrNull { it.average }?.coerceAtLeast(1.0) ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("گزارش‌های آماری", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "نمای کلی از تمام دروس و اساتید ایمپورت‌شده",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(toFa(graded.size), "فراگیر نمره‌دار", Icons.Filled.Person, Color(0xFF4F46E5), Modifier.weight(1f))
                StatCard(overall?.let { toFa(format1(it)) } ?: "—", "میانگین کل", Icons.Filled.Assessment, Color(0xFF0891B2), Modifier.weight(1f))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("میانگین دروس", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    if (subjectAverages.isEmpty()) {
                        Text("نمره‌ای برای نمودار وجود ندارد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        subjectAverages.forEach { item ->
                            BarRow(item.subject, item.average, maxSubject, "میانگین ${toFa(format1(item.average))} • ${toFa(item.students)} فراگیر", Color(0xFF4F46E5))
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("گزارش اساتید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    if (teacherAverages.isEmpty()) {
                        Text("استادی ایمپورت نشده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        teacherAverages.forEach { teacher ->
                            Row(
                                Modifier.padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Avatar(teacher.teacherName, 34.dp)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(teacher.teacherName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${toFa(teacher.classes)} کلاس • ${toFa(teacher.students)} فراگیر",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    teacher.average?.let { toFa(format1(it)) } ?: "—",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("برترین فراگیران")
        }
        if (graded.isEmpty()) {
            item { EmptyState("📊", "گزارشی نیست", "پس از ایمپورت پشتیبان استاد، نمودارها ساخته می‌شوند.") }
        } else {
            items(graded.take(10), key = { it.key }) { report ->
                StudentRow(report, onClick = {})
            }
        }
    }
}

@Composable
private fun BarRow(label: String, value: Double, max: Double, subtitle: String, color: Color) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(toFa(format1(value)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth((value / max).toFloat().coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ManagerMore(
    store: JsonStore<ManagerState>,
    state: ManagerState,
    onImport: () -> Unit,
    onEditProfile: () -> Unit
) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val text = Gson().toJson(store.value)
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "پشتیبان مدیریت ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ذخیره پشتیبان", Toast.LENGTH_SHORT).show()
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
                        Text(state.managerName.ifBlank { "نام مدیر" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(state.schoolName.ifBlank { "نام آموزشگاه ثبت نشده" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onEditProfile) { Icon(Icons.Filled.Edit, contentDescription = "ویرایش پروفایل") }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    MoreRow(Icons.Filled.Refresh, "ایمپورت پشتیبان استاد", "افزودن یا به‌روزرسانی فایل JSON استاد", onImport)
                    MoreRow(Icons.Filled.Email, "پشتیبان مدیریت", "ذخیره داده‌های ایمپورت‌شده به JSON", {
                        exportLauncher.launch("amoozeshyar-manager-backup.json")
                    })
                    MoreRow(Icons.Filled.Phone, "درباره برنامه", "آموزشیار مدیر • نسخه 5.0.0 release", {
                        Toast.makeText(context, "آموزشیار مدیر — فقط خواندنی، مخصوص کارنامه جامع", Toast.LENGTH_LONG).show()
                    })
                    MoreRow(Icons.Filled.Info, "راهنمای کار", "در نسخه استاد پشتیبان بگیرید، سپس اینجا ایمپورت کنید", {})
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
                        "نسخه مدیریت فقط می‌خواند",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "این برنامه برای ثبت یا ویرایش اطلاعات استاد ساخته نشده است. فایل پشتیبان هر استاد را ایمپورت کنید تا کارنامه جامع تمام دروس، جدول‌ها، نمودارها و رتبه فراگیر ساخته شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentReportScreen(
    report: StudentReport,
    managerName: String,
    schoolName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            try {
                val bitmap = ReportImage.render(context, report, schoolName, managerName)
                context.contentResolver.openOutputStream(uri)?.use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                Toast.makeText(context, "کارنامه تصویری ذخیره شد", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در ساخت تصویر", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val maxCourse = report.courses.mapNotNull { it.average }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "بازگشت") }
                Column(Modifier.weight(1f)) {
                    Text("کارنامه جامع", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("همه دروس و اساتید ایمپورت‌شده", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            GradientHeader(
                title = report.name,
                subtitle = buildString {
                    if (report.code.isNotBlank()) append("کد ${toFa(report.code)} • ")
                    append("${toFa(report.courses.size)} درس • ${toFa(report.totalExams)} آزمون")
                },
                badge = report.rank?.let { "رتبه ${toFa(it)}" } ?: "بدون رتبه"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(report.average?.let { toFa(format1(it)) } ?: "—", "معدل کل", Icons.Filled.Assessment, Color(0xFF4F46E5), Modifier.weight(1f))
                StatCard(report.rank?.let { "${toFa(it)}/${toFa(report.rankTotal)}" } ?: "—", "رتبه فراگیر", Icons.Filled.Person, Color(0xFFD97706), Modifier.weight(1f))
            }
        }
        item {
            Button(
                onClick = { exportLauncher.launch(ReportImage.fileName(report)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("خروجی تصویری کارنامه")
            }
        }
        item {
            SectionTitle("جدول دروس")
        }
        if (report.courses.isEmpty()) {
            item { EmptyState("📚", "درسی ثبت نشده", "برای این فراگیر درس و نمره‌ای وجود ندارد.") }
        } else {
            items(report.courses) { course ->
                CourseRow(course)
            }
        }
        item {
            SectionTitle("نمودار معدل دروس")
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    if (report.courses.isEmpty()) {
                        Text("داده‌ای برای نمودار نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        report.courses.forEach { course ->
                            val avg = course.average ?: return@forEach
                            BarRow(
                                label = course.subject,
                                value = avg,
                                max = maxCourse,
                                subtitle = "${course.teacherName} • ${toFa(format1(avg))}",
                                color = when {
                                    avg >= 15.0 -> Color(0xFF15803D)
                                    avg >= 10.0 -> Color(0xFFD97706)
                                    else -> Color(0xFFB91C1C)
                                }
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("حضور و رفتار")
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("حاضر ${toFa(report.present)}", Color(0xFF15803D))
                        Pill("غایب ${toFa(report.absent)}", Color(0xFFB91C1C))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("تأخیر ${toFa(report.late)}", Color(0xFFD97706))
                        Pill("مرخصی ${toFa(report.excused)}", Color(0xFF64748B))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "امتیاز رفتار: مثبت ${toFa(report.positivePoints)} • منفی ${toFa(report.negativePoints)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseRow(course: com.amozeshyar.app.data.CourseReport) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(course.subject, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(course.teacherName, course.className, course.grade).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Text(
                    course.average?.let { toFa(format1(it)) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (course.exams.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                course.exams.forEach { exam ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(exam.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${toFa(format1(exam.score))} از ${toFa(format1(exam.max))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun averageOrNull(values: List<Double>): Double? {
    return if (values.isEmpty()) null else values.average()
}

private fun format1(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
}
