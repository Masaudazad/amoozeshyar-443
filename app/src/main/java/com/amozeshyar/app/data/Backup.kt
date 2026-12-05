package com.amozeshyar.app.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

data class TeacherBackup(
    val format: String = TeacherBackupIO.FORMAT,
    val version: Int = TeacherBackupIO.VERSION,
    val exportedAt: Long = 0L,
    val teacher: TeacherState = TeacherState()
)

object TeacherBackupIO {
    const val FORMAT = "amoozeshyar-teacher-backup"
    const val VERSION = 1

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun encode(state: TeacherState): String {
        return gson.toJson(
            TeacherBackup(
                exportedAt = System.currentTimeMillis(),
                teacher = state
            )
        )
    }

    fun decode(text: String): TeacherState? {
        return try {
            val parsed = JsonParser.parseString(text)
            if (!parsed.isJsonObject) return null
            val root = unwrap(parsed.asJsonObject)
            val teacher = root.objectOrNull("teacher")
            if (root.arrayOrNull("schools") != null ||
                (teacher != null && !teacher.has("classes") && !teacher.has("teacherName"))
            ) {
                fromLegacy(root)
            } else {
                decodeNew(root)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun fileName(state: TeacherState): String {
        val name = state.teacherName.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "-")
            .trim('-')
            .ifBlank { "teacher" }
        return "amoozeshyar-$name-backup.json"
    }

    private fun decodeNew(root: JsonObject): TeacherState? {
        val teacher = root.objectOrNull("teacher")
        if (teacher != null && (teacher.has("classes") || teacher.has("teacherName"))) {
            return gson.fromJson(teacher, TeacherState::class.java)
        }
        if (root.has("classes") || root.has("teacherName")) {
            return gson.fromJson(root, TeacherState::class.java)
        }
        return null
    }

    private fun unwrap(root: JsonObject): JsonObject {
        for (key in listOf("data", "state")) {
            val child = root.objectOrNull(key) ?: continue
            if (child.has("schools") || child.has("classes") || child.has("teacher") || child.has("teacherName")) {
                return child
            }
        }
        return root
    }

    private fun fromLegacy(root: JsonObject): TeacherState {
        val classes = mutableListOf<ClassRoom>()
        val schoolNames = mutableListOf<String>()
        val schools = root.arrayOrNull("schools")
        if (schools != null) {
            for (schoolElement in schools) {
                val school = schoolElement.objectOrNull() ?: continue
                val name = school.string("name")
                if (name.isNotBlank()) schoolNames.add(name)
                val schoolClasses = school.arrayOrNull("classes") ?: continue
                for (classElement in schoolClasses) {
                    val classroom = classElement.objectOrNull() ?: continue
                    classes.add(fromLegacyClass(classroom))
                }
            }
        }
        if (classes.isEmpty()) {
            val topClasses = root.arrayOrNull("classes")
            if (topClasses != null) {
                for (classElement in topClasses) {
                    val classroom = classElement.objectOrNull() ?: continue
                    classes.add(fromLegacyClass(classroom))
                }
            }
        }
        val teacher = root.objectOrNull("teacher")
        val teacherName = teacher?.string("name").orEmpty()
            .ifBlank { teacher?.string("teacherName").orEmpty() }
            .ifBlank { root.string("teacherName") }
        val schoolName = schoolNames.distinct().joinToString("، ")
            .ifBlank { root.string("schoolName") }
        return TeacherState(
            teacherName = teacherName,
            schoolName = schoolName,
            classes = classes
        )
    }

    private fun fromLegacyClass(classroom: JsonObject): ClassRoom {
        val classId = classroom.string("id").ifBlank { uid() }
        val students = mutableListOf<Student>()
        val studentRows = classroom.arrayOrNull("students")
        if (studentRows != null) {
            for (studentElement in studentRows) {
                val row = studentElement.objectOrNull() ?: continue
                students.add(
                    Student(
                        id = row.string("id").ifBlank { uid() },
                        name = row.string("name"),
                        code = row.string("code"),
                        phone = row.string("phone"),
                        note = row.string("note")
                    )
                )
            }
        }
        val exams = mutableListOf<Exam>()
        val examRows = classroom.arrayOrNull("exams")
        if (examRows != null) {
            for (examElement in examRows) {
                val row = examElement.objectOrNull() ?: continue
                exams.add(
                    Exam(
                        id = row.string("id").ifBlank { uid() },
                        title = row.string("title").ifBlank { row.string("name") },
                        max = row.double("max") ?: 20.0,
                        date = row.string("date"),
                        term = row.string("term").ifBlank { "term1" }
                    )
                )
            }
        }
        val grades = mutableMapOf<String, MutableMap<String, Double>>()
        val gradeRows = classroom.objectOrNull("grades")
        if (gradeRows != null) {
            for ((examId, studentScores) in gradeRows.entrySet()) {
                val scores = studentScores.objectOrNull() ?: continue
                val map = mutableMapOf<String, Double>()
                for ((studentId, scoreElement) in scores.entrySet()) {
                    val score = scoreElement.doubleOrNull() ?: continue
                    map[studentId] = score
                }
                if (map.isNotEmpty()) grades[examId] = map
            }
        }
        addTermScores(classroom, classId, "term1", "نوبت اول", exams, grades)
        addTermScores(classroom, classId, "term2", "نوبت دوم", exams, grades)

        val sessions = mutableMapOf<String, String>()
        val sessionRows = classroom.arrayOrNull("sessions")
        if (sessionRows != null) {
            for (sessionElement in sessionRows) {
                val row = sessionElement.objectOrNull() ?: continue
                val id = row.string("id")
                if (id.isNotBlank()) {
                    sessions[id] = row.string("date").ifBlank { row.string("day") }
                }
            }
        }
        val attendance = mutableListOf<AttendanceRecord>()
        val attendanceRows = classroom.get("attendance")
        if (attendanceRows != null && attendanceRows.isJsonObject) {
            for ((sessionId, studentStatuses) in attendanceRows.asJsonObject.entrySet()) {
                val statuses = studentStatuses.objectOrNull() ?: continue
                val date = sessions[sessionId].orEmpty()
                for ((studentId, statusElement) in statuses.entrySet()) {
                    attendance.add(
                        AttendanceRecord(
                            studentId = studentId,
                            status = normalizeAttendance(statusElement.stringValue()),
                            date = date
                        )
                    )
                }
            }
        } else if (attendanceRows != null && attendanceRows.isJsonArray) {
            for (attendanceElement in attendanceRows.asJsonArray) {
                val row = attendanceElement.objectOrNull() ?: continue
                attendance.add(
                    AttendanceRecord(
                        studentId = row.string("studentId").ifBlank { row.string("student_id") },
                        status = normalizeAttendance(row.string("status")),
                        date = row.string("date")
                    )
                )
            }
        }

        val behaviors = mutableListOf<Behavior>()
        val behaviorRows = classroom.arrayOrNull("behaviors")
        if (behaviorRows != null) {
            for (behaviorElement in behaviorRows) {
                val row = behaviorElement.objectOrNull() ?: continue
                val kind = row.string("kind").ifBlank { row.string("type") }
                val text = row.string("text").ifBlank { row.string("note") }
                val points = when (kind) {
                    "pos", "positive" -> 1
                    "neg", "negative" -> -1
                    else -> if ((row.double("penalty") ?: 0.0) > 0.0) -1 else 0
                }
                behaviors.add(
                    Behavior(
                        id = row.string("id").ifBlank { uid() },
                        studentId = row.string("studentId").ifBlank { row.string("student_id") },
                        kind = when (kind) {
                            "pos" -> "positive"
                            "neg" -> "negative"
                            else -> "note"
                        },
                        title = row.string("title").ifBlank { text },
                        points = points,
                        note = text,
                        date = row.string("date"),
                        time = row.string("time")
                    )
                )
            }
        }

        return ClassRoom(
            id = classId,
            name = classroom.string("name").ifBlank { "کلاس" },
            subject = classroom.string("subject"),
            grade = classroom.string("grade"),
            teacherName = classroom.string("teacherName"),
            icon = classroom.string("icon").ifBlank { "📚" },
            students = students,
            exams = exams,
            grades = grades,
            behaviors = behaviors,
            attendance = attendance,
            createdAt = classroom.long("createdAt")
        )
    }

    private fun addTermScores(
        classroom: JsonObject,
        classId: String,
        termKey: String,
        termLabel: String,
        exams: MutableList<Exam>,
        grades: MutableMap<String, MutableMap<String, Double>>
    ) {
        val term = classroom.objectOrNull(termKey) ?: return
        addTermScore(
            term = term,
            classId = classId,
            termKey = termKey,
            field = "continuousScores",
            title = "مستمر $termLabel",
            exams = exams,
            grades = grades
        )
        addTermScore(
            term = term,
            classId = classId,
            termKey = termKey,
            field = "finalScores",
            title = "پایانی $termLabel",
            exams = exams,
            grades = grades
        )
    }

    private fun addTermScore(
        term: JsonObject,
        classId: String,
        termKey: String,
        field: String,
        title: String,
        exams: MutableList<Exam>,
        grades: MutableMap<String, MutableMap<String, Double>>
    ) {
        val scoreRows = term.objectOrNull(field) ?: return
        val scores = mutableMapOf<String, Double>()
        for ((studentId, scoreElement) in scoreRows.entrySet()) {
            val score = scoreElement.doubleOrNull() ?: continue
            scores[studentId] = score
        }
        if (scores.isEmpty()) return
        val examId = "${classId}_${termKey}_$field"
        if (exams.none { it.id == examId }) {
            exams.add(Exam(id = examId, title = title, max = 20.0, date = "", term = termKey))
        }
        grades[examId] = scores
    }

    private fun normalizeAttendance(raw: String): String {
        return when (raw.trim().lowercase()) {
            "absent", "a", "غایب" -> "absent"
            "late", "l", "تأخیر", "تاخیر" -> "late"
            "excused", "e", "مرخصی" -> "excused"
            else -> "present"
        }
    }

    private fun JsonObject.objectOrNull(name: String): JsonObject? {
        val element = get(name) ?: return null
        return element.objectOrNull()
    }

    private fun JsonElement.objectOrNull(): JsonObject? {
        return if (isJsonObject) asJsonObject else null
    }

    private fun JsonObject.arrayOrNull(name: String): JsonArray? {
        val element = get(name) ?: return null
        return if (element.isJsonArray) element.asJsonArray else null
    }

    private fun JsonObject.string(name: String): String {
        val element = get(name) ?: return ""
        return element.stringValue()
    }

    private fun JsonElement.stringValue(): String {
        if (!isJsonPrimitive) return ""
        return try {
            asString.trim()
        } catch (e: Exception) {
            ""
        }
    }

    private fun JsonObject.double(name: String): Double? {
        return get(name)?.doubleOrNull()
    }

    private fun JsonElement.doubleOrNull(): Double? {
        if (!isJsonPrimitive) return null
        val primitive = asJsonPrimitive
        if (primitive.isBoolean) return null
        return primitive.asString.trim().toDoubleOrNull()
    }

    private fun JsonObject.long(name: String): Long {
        val element = get(name) ?: return 0L
        if (!element.isJsonPrimitive) return 0L
        return element.asJsonPrimitive.asString.trim().toLongOrNull() ?: 0L
    }
}
