package com.amozeshyar.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson

class JsonStore<T>(
    context: Context,
    private val key: String,
    private val clazz: Class<T>,
    private val factory: () -> T
) {
    private val prefs = context.applicationContext.getSharedPreferences("amozeshyar_native", Context.MODE_PRIVATE)
    private val gson = Gson()
    private var data: T = read()
    private var revision by mutableStateOf(0)

    val value: T
        get() {
            revision
            return data
        }

    init {
        if (!prefs.contains(key)) write(data)
    }

    private fun read(): T {
        return try {
            val text = prefs.getString(key, null)
            if (text.isNullOrBlank()) factory() else (gson.fromJson(text, clazz) ?: factory())
        } catch (e: Exception) {
            factory()
        }
    }

    fun update(block: (T) -> Unit) {
        block(data)
        revision += 1
        write(data)
    }

    fun set(newData: T) {
        data = newData
        revision += 1
        write(data)
    }

    fun reload() {
        data = read()
        revision += 1
    }

    private fun write(value: T) {
        prefs.edit().putString(key, gson.toJson(value)).apply()
    }

    companion object {
        fun teacher(context: Context): JsonStore<TeacherState> =
            JsonStore(context, "teacher_state_v1", TeacherState::class.java) { TeacherState() }

        fun manager(context: Context): JsonStore<ManagerState> =
            JsonStore(context, "manager_state_v1", ManagerState::class.java) { ManagerState() }
    }
}

object UiPrefs {
    private const val FILE = "amozeshyar_ui"
    private const val KEY_THEME = "theme_mode"

    var themeMode by mutableStateOf(0)

    fun init(context: Context) {
        themeMode = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY_THEME, 0)
    }

    fun setTheme(context: Context, mode: Int) {
        themeMode = mode
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putInt(KEY_THEME, mode).apply()
    }
}
