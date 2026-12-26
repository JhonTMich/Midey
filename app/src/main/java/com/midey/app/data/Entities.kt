package com.midey.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.midey.app.domain.ShiftTime
import java.time.LocalDate

/** Un turno que el usuario define. Al eliminarlo se archiva para no perder el historial. */
@Entity(tableName = "shifts")
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMinute: Int,
    val endMinute: Int,
    val colorIndex: Int,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
) {
    val time: ShiftTime get() = ShiftTime(startMinute, endMinute)
}

/**
 * Lo que pasó un día: un turno trabajado o un día no trabajado (`shiftId` nulo).
 *
 * `epochDay` es el día en que empezó el turno. El horario se copia del turno para que cambiarlo después
 * no altere los registros anteriores.
 */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = Shift::class,
            parentColumns = ["id"],
            childColumns = ["shiftId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("epochDay"), Index("shiftId")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val shiftId: Long?,
    val startMinute: Int = 0,
    val endMinute: Int = 0,
    /** Diferencia de caja en céntimos: negativa si faltó, positiva si sobró. */
    val cashCents: Long = 0,
    val isExtra: Boolean = false,
    val isHoliday: Boolean = false,
) {
    val worked: Boolean get() = shiftId != null
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    val time: ShiftTime get() = ShiftTime(startMinute, endMinute)
}

data class EntryWithShift(
    @Embedded val entry: Entry,
    val shiftName: String?,
    val shiftColor: Int?,
) {
    val name: String get() = shiftName.orEmpty()
    val colorIndex: Int get() = shiftColor ?: 0
}
