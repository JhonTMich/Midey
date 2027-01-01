package com.midey.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.midey.app.domain.ShiftTime
import java.time.LocalDate
import java.util.UUID

/**
 * Un turno que el usuario define. Al eliminarlo se archiva para no perder el historial.
 *
 * `cloudId`, `updatedAt` y `synced` sirven para la copia en la nube y los mantiene [MideyDao].
 */
@Entity(tableName = "shifts", indices = [Index("cloudId", unique = true)])
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMinute: Int,
    val endMinute: Int,
    val colorIndex: Int,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    /** Identifica la fila en todos los teléfonos; `id` solo vale en este. */
    @ColumnInfo(defaultValue = "") val cloudId: String = UUID.randomUUID().toString(),
    /** Momento del último cambio, en milisegundos. Entre dos versiones gana la más reciente. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    /** Si la nube ya tiene esta versión. */
    @ColumnInfo(defaultValue = "0") val synced: Boolean = false,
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
    indices = [Index("epochDay"), Index("shiftId"), Index("cloudId", unique = true)],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val shiftId: Long?,
    val startMinute: Int = 0,
    val endMinute: Int = 0,
    /** Diferencia en efectivo, en céntimos: negativa si faltó, positiva si sobró. */
    val cashCents: Long = 0,
    /** Diferencia en pagos con tarjeta. Es independiente: puede faltar en una y sobrar en la otra. */
    @ColumnInfo(defaultValue = "0") val cardCents: Long = 0,
    val isExtra: Boolean = false,
    val isHoliday: Boolean = false,
    @ColumnInfo(defaultValue = "") val cloudId: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "0") val synced: Boolean = false,
    /** Los registros eliminados se conservan marcados, para que los demás teléfonos también los quiten. */
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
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

/** Un registro tal como viaja a la nube: el turno va por su identificador común, no por el de este teléfono. */
data class CloudEntry(
    @Embedded val entry: Entry,
    val shiftCloudId: String?,
)
