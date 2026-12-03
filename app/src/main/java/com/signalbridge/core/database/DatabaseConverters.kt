package com.signalbridge.core.database

import androidx.room.TypeConverter
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.KitCategory
import java.time.LocalDate

/**
 * Room veritabanı tip dönüştürücüleri.
 * JVM birim testlerinde android/org.json bağımlılığı olmaması için saf Kotlin ile yazılmıştır.
 */
class DatabaseConverters {

    @TypeConverter
    fun fromStringList(list: List<String>): String {
        if (list.isEmpty()) return ""
        return list.joinToString(separator = DELIMITER.toString()) { item ->
            buildString(item.length) {
                for (ch in item) {
                    if (ch == ESCAPE || ch == DELIMITER) append(ESCAPE)
                    append(ch)
                }
            }
        }
    }

    @TypeConverter
    fun toStringList(serialized: String): List<String> {
        if (serialized.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in serialized) {
            if (escaped) {
                current.append(ch)
                escaped = false
            } else if (ch == ESCAPE) {
                escaped = true
            } else if (ch == DELIMITER) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    @TypeConverter
    fun fromLocalDate(date: LocalDate?): String? = date?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    @TypeConverter
    fun fromKitCategory(category: KitCategory): String = category.name

    @TypeConverter
    fun toKitCategory(value: String): KitCategory =
        runCatching { KitCategory.valueOf(value) }.getOrDefault(KitCategory.OTHER)

    @TypeConverter
    fun fromEmergencyStatus(status: EmergencyStatus): String = status.name

    @TypeConverter
    fun toEmergencyStatus(value: String): EmergencyStatus =
        runCatching { EmergencyStatus.valueOf(value) }.getOrDefault(EmergencyStatus.NEED_HELP)

    private companion object {
        const val DELIMITER = '|'
        const val ESCAPE = '\\'
    }
}
