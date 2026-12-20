package com.lifttracker.data.local

import androidx.room.TypeConverter
import com.lifttracker.domain.model.WeightUnit
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun localDateToString(date: LocalDate?): String? = date?.toString() // ISO yyyy-MM-dd

    @TypeConverter
    fun stringToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun weightUnitToString(unit: WeightUnit?): String? = unit?.name

    @TypeConverter
    fun stringToWeightUnit(value: String?): WeightUnit? =
        value?.let { runCatching { WeightUnit.valueOf(it) }.getOrDefault(WeightUnit.LB) }
}
