package com.amozeshyar.app.data

import java.util.UUID

data class Student(
    val id: String = "",
    val name: String = "",
    val code: String = "",
    val phone: String = "",
    val note: String = ""
)

data class Exam(
    val id: String = "",
    val title: String = "",
    val max: Double = 20.0,
    val date: String = "",
    val term: String = "term1"
)

data class Behavior(
    val id: String = "",
    val studentId: String = "",
    val kind: String = "positive",
    val title: String = "",
    val points: Int = 0,
    val note: String = "",
    val date: String = "",
    val time: String = ""
)

data class AttendanceRecord(
    val studentId: String = "",
    val status: String = "present",
    val date: String = ""
)

data class ScheduleSlot(
    val id: String = "",
    val day: Int = 0,
    val start: String = "08:00",
    val end: String = "09:30",
    val title: String = "",
    val room: String = ""
)

data class ClassRoom(
    val id: String = "",
    val name: String = "",
    val subject: String = "",
    val grade: String = "",
    val teacherName: String = "",
    val icon: String = "📚",
    val students: MutableList<Student> = mutableListOf(),
    val exams: MutableList<Exam> = mutableListOf(),
    val grades: MutableMap<String, MutableMap<String, Double>> = mutableMapOf(),
    val behaviors: MutableList<Behavior> = mutableListOf(),
    val attendance: MutableList<AttendanceRecord> = mutableListOf(),
    val createdAt: Long = 0L
)

data class Appointment(
    val id: String = "",
    val title: String = "",
    val note: String = "",
    val date: String = "",
    val time: String = "10:00",
    val createdBy: String = "",
    val target: String = "both",
    val status: String = "pending",
    val updatedAt: Long = 0L,
    val deleted: Boolean = false
)

data class TeacherSummary(
    val id: String = "",
    val name: String = "",
    val subject: String = "",
    val phone: String = "",
    val note: String = "",
    val classesCount: Int = 0,
    val studentsCount: Int = 0,
    val lastActive: Long = 0L
)

data class TeacherState(
    var teacherName: String = "",
    var schoolName: String = "",
    val classes: MutableList<ClassRoom> = mutableListOf(),
    val schedule: MutableList<ScheduleSlot> = mutableListOf(),
    val appointments: MutableList<Appointment> = mutableListOf(),
    var connectCode: String = "",
    var lastSync: Long = 0L
)

data class ImportedTeacher(
    val id: String = "",
    val teacherName: String = "",
    val schoolName: String = "",
    val importedAt: Long = 0L,
    val sourceFile: String = "",
    val classes: MutableList<ClassRoom> = mutableListOf()
)

data class ManagerState(
    var managerName: String = "",
    var schoolName: String = "",
    val teachers: MutableList<TeacherSummary> = mutableListOf(),
    val appointments: MutableList<Appointment> = mutableListOf(),
    val imports: MutableList<ImportedTeacher> = mutableListOf(),
    var connectCode: String = "",
    var lastSync: Long = 0L
)

fun uid(): String = UUID.randomUUID().toString().replace("-", "").take(12)

val WEEK_DAYS = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

fun attendanceLabel(status: String): String = when (status) {
    "absent" -> "غایب"
    "late" -> "تأخیر"
    "excused" -> "مرخصی"
    else -> "حاضر"
}

fun statusLabel(status: String): String = when (status) {
    "accepted" -> "تأییدشده"
    "declined" -> "ردشده"
    else -> "در انتظار"
}
