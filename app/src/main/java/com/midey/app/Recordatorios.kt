package com.midey.app

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.midey.app.data.Shift
import com.midey.app.domain.Reminder
import com.midey.app.domain.nextShiftEnd
import com.midey.app.domain.reminderAt
import com.midey.app.ui.longLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Aviso al terminar un turno si falta anotar la caja. Solo hay una alarma a la vez, la del próximo fin de turno,
 * y al sonar programa la siguiente. Es inexacta a propósito: no necesita el permiso de alarmas exactas.
 */
object Recordatorios {
    private const val CHANNEL = "caja"
    private const val NOTIFICATION = 1
    const val ACTION_SHIFT_END = "com.midey.app.FIN_DE_TURNO"
    const val EXTRA_END = "fin"
    const val EXTRA_DAY = "dia"

    /** Programa el próximo aviso, o quita el que hubiera si [enabled] es falso. */
    fun schedule(context: Context, enabled: Boolean, shifts: List<Shift>, now: LocalDateTime = LocalDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val end = if (enabled) nextShiftEnd(now, shifts.filterNot { it.archived }) else null
        val alarm = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, RecordatorioReceiver::class.java).setAction(ACTION_SHIFT_END).putExtra(EXTRA_END, end?.toString()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (end == null) alarms.cancel(alarm)
        else alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, end.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm,
        )
    }

    fun canNotify(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notify(context: Context, reminder: Reminder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Recordatorio de caja").build(),
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_DAY, reminder.day.toEpochDay())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val day = reminder.day.longLabel()
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle(if (reminder.shift == null) "¿Trabajaste el $day?" else "¿Cómo cerró la caja?")
                .setContentText(
                    if (reminder.shift == null) "Ese día está sin registrar."
                    else "Terminó tu turno ${reminder.shift.name} del $day.",
                )
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Día que pide abrir la notificación tocada, si la hay. */
    fun dayOf(intent: Intent): LocalDate? =
        if (intent.hasExtra(EXTRA_DAY)) LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DAY, 0)) else null
}

/** Recibe el fin de un turno, y el reinicio o el cambio de hora del teléfono, que borran o desajustan la alarma. */
class RecordatorioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MideyApp
        val end = intent.getStringExtra(Recordatorios.EXTRA_END)
            ?.takeIf { intent.action == Recordatorios.ACTION_SHIFT_END }?.let(LocalDateTime::parse)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val enabled = app.settings.settings.value.reminder
                val shifts = app.dao.shifts().first()
                if (enabled && end != null) {
                    val day = end.toLocalDate().toEpochDay()
                    val entries = app.dao.entries(day - 1, day).first().map { it.entry }
                    reminderAt(end, shifts.filterNot { it.archived }, entries)?.let { Recordatorios.notify(app, it) }
                }
                Recordatorios.schedule(app, enabled, shifts)
            } finally {
                pending.finish()
            }
        }
    }
}
