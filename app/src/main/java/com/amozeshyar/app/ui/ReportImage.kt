package com.amozeshyar.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.amozeshyar.app.data.StudentReport
import com.amozeshyar.app.util.Jalali
import com.amozeshyar.app.util.toFa

object ReportImage {
    private const val W = 1240

    fun fileName(report: StudentReport): String {
        val name = report.name.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "-").trim('-').ifBlank { "student" }
        return "amoozeshyar-report-$name.png"
    }

    fun render(
        context: Context,
        report: StudentReport,
        schoolName: String,
        managerName: String
    ): Bitmap {
        val density = 1f
        val chartCourses = report.courses.take(12)
        val tableHeight = 82 + report.courses.size * 76
        val chartHeight = 80 + chartCourses.size * 62
        val behaviorHeight = if (report.positivePoints > 0 || report.negativePoints > 0) 44 else 0
        val height = (975 * density + tableHeight + chartHeight + behaviorHeight).toInt()
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(246, 248, 252))

        val titlePaint = textPaint(46f, Color.WHITE, true)
        val subPaint = textPaint(24f, Color.argb(225, 255, 255, 255), false)
        val bodyPaint = textPaint(25f, Color.rgb(30, 41, 59), false)
        val boldPaint = textPaint(26f, Color.rgb(30, 41, 59), true)
        val mutedPaint = textPaint(22f, Color.rgb(100, 116, 139), false)
        val smallPaint = textPaint(20f, Color.rgb(71, 85, 105), false)
        val cardTitle = textPaint(26f, Color.rgb(71, 85, 105), true)
        val cardValue = textPaint(42f, Color.rgb(30, 41, 59), true)
        val accent = Color.rgb(79, 70, 229)
        val teal = Color.rgb(8, 145, 178)
        val green = Color.rgb(21, 128, 61)

        val header = RectF(0f, 0f, W.toFloat(), 290f * density)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, W.toFloat(), header.bottom,
                intArrayOf(Color.rgb(79, 70, 229), Color.rgb(109, 40, 217), Color.rgb(8, 145, 178)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(header, 0f, 0f, headerPaint)
        drawText(canvas, "کارنامه جامع فراگیر", 60f, 46f * density, W - 120f, titlePaint, Layout.Alignment.ALIGN_CENTER)
        drawText(
            canvas,
            (schoolName.ifBlank { "آموزشگاه" }) + " • مدیر: " + managerName.ifBlank { "مدیر" },
            60f,
            112f * density,
            W - 120f,
            subPaint,
            Layout.Alignment.ALIGN_CENTER
        )
        drawText(
            canvas,
            "تاریخ صدور: " + Jalali.faJalali(Jalali.todayIso()),
            60f,
            154f * density,
            W - 120f,
            subPaint,
            Layout.Alignment.ALIGN_CENTER
        )

        val nameY = 320f * density
        drawText(canvas, report.name, 60f, nameY, W - 120f, textPaint(50f, Color.rgb(15, 23, 42), true), Layout.Alignment.ALIGN_CENTER)
        val identity = buildString {
            if (report.code.isNotBlank()) append("کد فراگیر: ${toFa(report.code)}  •  ")
            append("${toFa(report.courses.size)} درس  •  ${toFa(report.totalExams)} آزمون")
        }
        drawText(canvas, identity, 60f, nameY + 72f * density, W - 120f, mutedPaint, Layout.Alignment.ALIGN_CENTER)

        val cardsTop = 475f * density
        val gap = 18f * density
        val cardW = (W - 120f * density - gap * 3f) / 4f
        val cardH = 150f * density
        val averageValue = report.average?.let { toFa(format1(it)) } ?: "—"
        val rankValue = report.rank?.let { "${toFa(it)} از ${toFa(report.rankTotal)}" } ?: "—"
        val cardValues = listOf(
            averageValue to "معدل کل",
            rankValue to "رتبه فراگیر",
            toFa(report.courses.size) to "دروس",
            toFa(report.teachersCount) to "اساتید"
        )
        cardValues.forEachIndexed { index, pair ->
            val x = 60f * density + index * (cardW + gap)
            val rect = RectF(x, cardsTop, x + cardW, cardsTop + cardH)
            canvas.drawRoundRect(rect, 24f * density, 24f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            drawText(canvas, pair.second, x + 20f * density, cardsTop + 26f * density, cardW - 40f * density, cardTitle, Layout.Alignment.ALIGN_CENTER)
            drawText(canvas, pair.first, x + 16f * density, cardsTop + 76f * density, cardW - 32f * density, cardValue, Layout.Alignment.ALIGN_CENTER)
        }

        var y = cardsTop + cardH + 48f * density
        drawText(canvas, "جدول دروس", 60f, y, W - 120f, textPaint(32f, Color.rgb(30, 41, 59), true), Layout.Alignment.ALIGN_NORMAL)
        y += 52f * density

        val tableX = 60f * density
        val tableW = W - 120f * density
        val rowH = 76f * density
        val headerRect = RectF(tableX, y, tableX + tableW, y + 62f * density)
        canvas.drawRoundRect(headerRect, 16f * density, 16f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) })
        drawTableRow(canvas, y + 18f * density, tableX, tableW, density, "درس", "استاد", "کلاس", "معدل", boldPaint)
        y += 70f * density

        report.courses.forEachIndexed { index, course ->
            val bg = if (index % 2 == 0) Color.WHITE else Color.rgb(248, 250, 252)
            canvas.drawRoundRect(
                RectF(tableX, y, tableX + tableW, y + rowH - 8f * density),
                14f * density,
                14f * density,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
            )
            drawTableRow(
                canvas,
                y + 18f * density,
                tableX,
                tableW,
                density,
                course.subject,
                course.teacherName,
                course.className.ifBlank { course.grade },
                course.average?.let { toFa(format1(it)) } ?: "—",
                bodyPaint
            )
            y += rowH
        }

        y += 36f * density
        drawText(canvas, "نمودار معدل دروس", 60f, y, W - 120f, textPaint(32f, Color.rgb(30, 41, 59), true), Layout.Alignment.ALIGN_NORMAL)
        y += 58f * density

        chartCourses.forEach { course ->
            val value = course.average ?: 0.0
            val ratio = (value / 20.0).coerceIn(0.0, 1.0).toFloat()
            drawText(canvas, course.subject, 700f * density, y + 2f * density, 480f * density, smallPaint, Layout.Alignment.ALIGN_NORMAL)
            val barX = 80f * density
            val barW = 580f * density
            val barY = y + 34f * density
            val barH = 16f * density
            canvas.drawRoundRect(RectF(barX, barY, barX + barW, barY + barH), 8f * density, 8f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) })
            if (ratio > 0f) {
                canvas.drawRoundRect(
                    RectF(barX, barY, barX + barW * ratio, barY + barH),
                    8f * density,
                    8f * density,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (ratio >= 0.75f) green else if (ratio >= 0.5f) teal else accent }
                )
            }
            drawText(canvas, course.average?.let { toFa(format1(it)) } ?: "—", barX, barY + 22f * density, barW, smallPaint, Layout.Alignment.ALIGN_CENTER)
            y += 62f * density
        }

        if (report.courses.isEmpty()) {
            drawText(canvas, "برای این فراگیر درس و نمره‌ای ثبت نشده است.", 60f, y, W - 120f, mutedPaint, Layout.Alignment.ALIGN_CENTER)
            y += 60f * density
        }

        y += 18f * density
        val attendance = "حضور: ${toFa(report.present)}  •  غیبت: ${toFa(report.absent)}  •  تأخیر: ${toFa(report.late)}  •  مرخصی: ${toFa(report.excused)}"
        drawText(canvas, attendance, 60f, y, W - 120f, smallPaint, Layout.Alignment.ALIGN_CENTER)
        y += 44f * density
        if (report.positivePoints > 0 || report.negativePoints > 0) {
            drawText(
                canvas,
                "امتیاز رفتار: مثبت ${toFa(report.positivePoints)}  •  منفی ${toFa(report.negativePoints)}",
                60f,
                y,
                W - 120f,
                smallPaint,
                Layout.Alignment.ALIGN_CENTER
            )
            y += 44f * density
        }

        y += 12f * density
        val footerRect = RectF(60f * density, y, W - 60f * density, y + 92f * density)
        canvas.drawRoundRect(footerRect, 20f * density, 20f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(238, 242, 255) })
        drawText(canvas, "آموزشیار ۴۴۳ • کارنامه تصویری مدیریتی", 90f * density, y + 22f * density, W - 180f * density, textPaint(24f, Color.rgb(67, 56, 202), true), Layout.Alignment.ALIGN_CENTER)
        drawText(canvas, "این کارنامه از فایل‌های پشتیبان اساتید ساخته شده است.", 90f * density, y + 56f * density, W - 180f * density, textPaint(20f, Color.rgb(79, 70, 229), false), Layout.Alignment.ALIGN_CENTER)

        return bitmap
    }

    private fun drawTableRow(
        canvas: Canvas,
        y: Float,
        x: Float,
        width: Float,
        density: Float,
        subject: String,
        teacher: String,
        classroom: String,
        average: String,
        paint: TextPaint
    ) {
        val pad = 16f * density
        val avgW = 160f * density
        val classW = 250f * density
        val teacherW = 300f * density
        val subjectW = width - avgW - classW - teacherW - pad * 2f
        drawText(canvas, subject, x + pad, y, subjectW, paint, Layout.Alignment.ALIGN_NORMAL)
        drawText(canvas, teacher, x + pad + subjectW, y, teacherW, paint, Layout.Alignment.ALIGN_CENTER)
        drawText(canvas, classroom, x + pad + subjectW + teacherW, y, classW, paint, Layout.Alignment.ALIGN_CENTER)
        drawText(canvas, average, x + pad + subjectW + teacherW + classW, y, avgW, paint, Layout.Alignment.ALIGN_CENTER)
    }

    private fun drawText(
        canvas: Canvas,
        value: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        alignment: Layout.Alignment
    ) {
        if (width <= 0f) return
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun format1(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
    }
}
