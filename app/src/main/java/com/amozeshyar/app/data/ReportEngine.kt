package com.amozeshyar.app.data

import kotlin.math.roundToInt

data class ScoreLine(
    val title: String,
    val score: Double,
    val max: Double,
    val normalized: Double
)

data class CourseReport(
    val teacherName: String,
    val className: String,
    val subject: String,
    val grade: String,
    val exams: List<ScoreLine>,
    val average: Double?
)

data class StudentReport(
    val key: String,
    val name: String,
    val code: String,
    val courses: List<CourseReport>,
    val average: Double?,
    val rank: Int?,
    val rankTotal: Int,
    val totalExams: Int,
    val teachersCount: Int,
    val present: Int,
    val absent: Int,
    val late: Int,
    val excused: Int,
    val positivePoints: Int,
    val negativePoints: Int
)

data class SubjectAverage(
    val subject: String,
    val average: Double,
    val students: Int
)

data class TeacherAverage(
    val teacherName: String,
    val classes: Int,
    val students: Int,
    val average: Double?
)

object ReportEngine {
    fun buildStudentReports(imports: List<ImportedTeacher>): List<StudentReport> {
        val accumulators = mutableMapOf<String, Accumulator>()

        imports.forEach { teacher ->
            teacher.classes.forEach { classroom ->
                classroom.students.forEach { student ->
                    val key = studentKey(student)
                    val acc = accumulators.getOrPut(key) {
                        Accumulator(key = key, name = student.name, code = student.code)
                    }
                    if (acc.name.isBlank() && student.name.isNotBlank()) acc.name = student.name
                    if (acc.code.isBlank() && student.code.isNotBlank()) acc.code = student.code
                    val courseTeacher = classroom.teacherName.ifBlank { teacher.teacherName }
                    acc.teacherNames.add(courseTeacher)

                    val scores = classroom.exams.mapNotNull { exam ->
                        val raw = classroom.grades[exam.id]?.get(student.id) ?: return@mapNotNull null
                        val max = exam.max.coerceAtLeast(1.0)
                        val normalized = (raw / max * 20.0).coerceIn(0.0, 20.0)
                        ScoreLine(
                            title = exam.title.ifBlank { "آزمون" },
                            score = raw,
                            max = max,
                            normalized = normalized
                        )
                    }
                    val courseAverage = if (scores.isEmpty()) null else scores.map { it.normalized }.average()
                    acc.courses.add(
                        CourseReport(
                            teacherName = courseTeacher.ifBlank { "استاد" },
                            className = classroom.name.ifBlank { "کلاس" },
                            subject = classroom.subject.ifBlank { classroom.name.ifBlank { "درس" } },
                            grade = classroom.grade,
                            exams = scores,
                            average = courseAverage?.let { round1(it) }
                        )
                    )
                    scores.forEach { acc.allScores.add(it.normalized) }

                    classroom.attendance.filter { it.studentId == student.id }.forEach {
                        when (it.status) {
                            "absent" -> acc.absent++
                            "late" -> acc.late++
                            "excused" -> acc.excused++
                            else -> acc.present++
                        }
                    }
                    classroom.behaviors.filter { it.studentId == student.id }.forEach {
                        if (it.points >= 0) acc.positivePoints += it.points else acc.negativePoints += -it.points
                    }
                }
            }
        }

        val withAverage = accumulators.values
            .filter { it.allScores.isNotEmpty() }
            .sortedWith(compareByDescending<Accumulator> { it.allScores.average() }.thenBy { it.name })
        val ranks = mutableMapOf<String, Int>()
        withAverage.forEachIndexed { index, acc -> ranks[acc.key] = index + 1 }

        return accumulators.values
            .map { acc ->
                val average = if (acc.allScores.isEmpty()) null else round1(acc.allScores.average())
                StudentReport(
                    key = acc.key,
                    name = acc.name.ifBlank { "دانش‌آموز" },
                    code = acc.code,
                    courses = acc.courses.sortedBy { it.subject },
                    average = average,
                    rank = ranks[acc.key],
                    rankTotal = withAverage.size,
                    totalExams = acc.allScores.size,
                    teachersCount = acc.teacherNames.count { it.isNotBlank() }.coerceAtLeast(1),
                    present = acc.present,
                    absent = acc.absent,
                    late = acc.late,
                    excused = acc.excused,
                    positivePoints = acc.positivePoints,
                    negativePoints = acc.negativePoints
                )
            }
            .sortedWith(compareBy<StudentReport> { it.rank ?: Int.MAX_VALUE }.thenBy { it.name })
    }

    fun subjectAverages(imports: List<ImportedTeacher>): List<SubjectAverage> {
        val values = mutableMapOf<String, MutableList<Double>>()
        val studentsBySubject = mutableMapOf<String, MutableSet<String>>()
        imports.forEach { teacher ->
            teacher.classes.forEach { classroom ->
                val subject = classroom.subject.ifBlank { classroom.name.ifBlank { "درس" } }
                classroom.students.forEach { student ->
                    val key = studentKey(student)
                    classroom.exams.forEach examLoop@ { exam ->
                        val raw = classroom.grades[exam.id]?.get(student.id) ?: return@examLoop
                        val normalized = (raw / exam.max.coerceAtLeast(1.0) * 20.0).coerceIn(0.0, 20.0)
                        values.getOrPut(subject) { mutableListOf() }.add(normalized)
                        studentsBySubject.getOrPut(subject) { mutableSetOf() }.add(key)
                    }
                }
            }
        }
        return values.map { (subject, scores) ->
            SubjectAverage(
                subject = subject,
                average = round1(scores.average()),
                students = studentsBySubject[subject]?.size ?: 0
            )
        }.sortedByDescending { it.average }
    }

    fun teacherAverages(imports: List<ImportedTeacher>): List<TeacherAverage> {
        val accumulators = mutableMapOf<String, TeacherAccumulator>()
        imports.forEach { teacher ->
            teacher.classes.forEach { classroom ->
                val teacherName = classroom.teacherName.ifBlank { teacher.teacherName }
                    .ifBlank { "استاد بدون نام" }
                val acc = accumulators.getOrPut(teacherName) { TeacherAccumulator() }
                acc.classes++
                classroom.students.forEach { student ->
                    acc.students.add(studentKey(student))
                    classroom.exams.forEach examLoop@ { exam ->
                        val raw = classroom.grades[exam.id]?.get(student.id) ?: return@examLoop
                        acc.scores.add((raw / exam.max.coerceAtLeast(1.0) * 20.0).coerceIn(0.0, 20.0))
                    }
                }
            }
        }
        return accumulators.map { (teacherName, acc) ->
            TeacherAverage(
                teacherName = teacherName,
                classes = acc.classes,
                students = acc.students.size,
                average = if (acc.scores.isEmpty()) null else round1(acc.scores.average())
            )
        }.sortedWith(compareByDescending<TeacherAverage> { it.average ?: -1.0 }.thenBy { it.teacherName })
    }

    fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    private fun studentKey(student: Student): String {
        return if (student.code.isNotBlank()) {
            "code:" + student.code.trim().lowercase()
        } else {
            "name:" + student.name.trim().lowercase().replace(Regex("\\s+"), " ")
        }
    }

    private class TeacherAccumulator {
        var classes = 0
        val students = mutableSetOf<String>()
        val scores = mutableListOf<Double>()
    }

    private class Accumulator(
        val key: String,
        var name: String,
        var code: String
    ) {
        val courses = mutableListOf<CourseReport>()
        val allScores = mutableListOf<Double>()
        val teacherNames = mutableSetOf<String>()
        var present = 0
        var absent = 0
        var late = 0
        var excused = 0
        var positivePoints = 0
        var negativePoints = 0
    }

    private class TeacherAccumulator {
        var classes = 0
        val students = mutableSetOf<String>()
        val scores = mutableListOf<Double>()
    }
}
