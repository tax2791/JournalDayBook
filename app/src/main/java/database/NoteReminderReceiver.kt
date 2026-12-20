package database

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import com.kushal.mealapp.HomeActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(
            "notificationId",
            (intent.getLongExtra("noteId", 0L) % 100000).toInt()
        )

        if (intent.action == ACTION_STOP_ALARM) {
            stopAlarm(context, notificationId)
            try {
                Toast.makeText(context, "🔇 Reminder alarm stopped", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {}
            return
        }

        val noteId = intent.getLongExtra("noteId", 0L)
        val noteTitle = intent.getStringExtra("noteTitle") ?: "Smart Note Reminder 📝"
        val noteContent = intent.getStringExtra("noteContent") ?: "Time for your scheduled note reminder."
        val isFlashAlert = intent.getBooleanExtra("isFlashAlert", true)

        Log.d("NoteReminder", "Alarm triggered for noteId=$noteId title=$noteTitle")

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "smart_note_alarm_v3"

        // Alarm / Ringtone Sound URI
        val alarmSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()

            val channel = NotificationChannel(
                channelId,
                "Smart Note High Priority Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High priority notifications and alarm tones for Smart Notes"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 300, 800)
                setSound(alarmSoundUri, audioAttributes)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, NoteReminderReceiver::class.java).apply {
            action = ACTION_STOP_ALARM
            putExtra("notificationId", notificationId)
            putExtra("noteId", noteId)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 200000,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ $noteTitle")
            .setContentText(noteContent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(noteContent))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setSound(alarmSoundUri)
            .setVibrate(longArrayOf(0, 800, 300, 800))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(stopPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Alarm",
                stopPendingIntent
            )

        if (isFlashAlert) {
            builder.setFullScreenIntent(pendingIntent, true)
        }

        // Stop any previous ringing tone before starting a new one
        stopActiveRingtoneOnly()

        // Explicit Audio Ringtone Playback (stored so user can stop manually)
        try {
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, alarmSoundUri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            ringtone?.play()
            activeRingtone = ringtone
            activeNotificationId = notificationId
            _ringingTitle.value = noteTitle
            _isAlarmPlaying.value = ringtone != null
        } catch (e: Exception) {
            Log.e("NoteReminder", "Failed to play ringtone", e)
        }

        // Flash Toast Alert
        try {
            Toast.makeText(
                context,
                "⏰ REMINDER ALARM ⏰\n$noteTitle\n$noteContent",
                Toast.LENGTH_LONG
            ).show()
        } catch (_: Exception) {}

        try {
            notificationManager.notify(notificationId, builder.build())
        } catch (e: Exception) {
            Log.e("NoteReminder", "Failed to post notification", e)
        }
    }

    companion object {
        const val ACTION_STOP_ALARM = "com.kushal.mealapp.ACTION_STOP_NOTE_ALARM"

        private var activeRingtone: Ringtone? = null
        private var activeNotificationId: Int? = null

        private val _isAlarmPlaying = MutableStateFlow(false)
        val isAlarmPlaying: StateFlow<Boolean> = _isAlarmPlaying.asStateFlow()

        private val _ringingTitle = MutableStateFlow("")
        val ringingTitle: StateFlow<String> = _ringingTitle.asStateFlow()

        private fun stopActiveRingtoneOnly() {
            try {
                activeRingtone?.stop()
            } catch (e: Exception) {
                Log.w("NoteReminder", "Error stopping previous ringtone", e)
            } finally {
                activeRingtone = null
            }
        }

        /** Stops any active reminder tone and dismisses its notification. */
        fun stopAlarm(context: Context, notificationId: Int? = null) {
            stopActiveRingtoneOnly()
            val idToCancel = notificationId ?: activeNotificationId
            activeNotificationId = null
            _isAlarmPlaying.value = false
            _ringingTitle.value = ""
            if (idToCancel != null) {
                try {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(idToCancel)
                } catch (e: Exception) {
                    Log.w("NoteReminder", "Error cancelling alarm notification", e)
                }
            }
        }

        @SuppressLint("ScheduleExactAlarm")
        fun scheduleReminder(
            context: Context,
            noteId: Long,
            noteTitle: String,
            noteContent: String,
            triggerTimeMillis: Long,
            isFlashAlert: Boolean = true,
            repeatIntervalHours: Int = 0
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            val intent = Intent(context, NoteReminderReceiver::class.java).apply {
                putExtra("noteId", noteId)
                putExtra("noteTitle", noteTitle)
                putExtra("noteContent", noteContent)
                putExtra("isFlashAlert", isFlashAlert)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (noteId % 100000).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    alarmManager.canScheduleExactAlarms()
                } else {
                    true
                }

                if (repeatIntervalHours > 0) {
                    val intervalMillis = repeatIntervalHours * 3600L * 1000L
                    alarmManager.setRepeating(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMillis,
                        intervalMillis,
                        pendingIntent
                    )
                } else if (canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMillis,
                        pendingIntent
                    )
                }

                val timeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                val timeStr = timeFormat.format(Date(triggerTimeMillis))
                val typeStr = if (repeatIntervalHours > 0) "Every $repeatIntervalHours Hours" else "One-Time Alarm"
                Toast.makeText(context, "⏰ Alarm Sound & Flash Alert set for $timeStr ($typeStr)!", Toast.LENGTH_LONG).show()
            } catch (e: SecurityException) {
                Log.e("NoteReminder", "SecurityException scheduling exact alarm, falling back to set()", e)
                try {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTimeMillis, pendingIntent)
                    Toast.makeText(context, "⏰ Reminder set successfully!", Toast.LENGTH_SHORT).show()
                } catch (ex: Exception) {
                    Toast.makeText(context, "Failed to schedule alarm: ${ex.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("NoteReminder", "Failed to schedule alarm", e)
                Toast.makeText(context, "Failed to schedule alarm: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** Shared in-app banner shown whenever a Smart Note reminder alarm tone is actively ringing. */
@Composable
fun ActiveNoteAlarmBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isPlaying by NoteReminderReceiver.isAlarmPlaying.collectAsState()
    val title by NoteReminderReceiver.ringingTitle.collectAsState()

    if (!isPlaying) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
        border = BorderStroke(1.5.dp, Color(0xFFD32F2F)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "⏰ Reminder Alarm Ringing",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFB71C1C)
                )
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        fontSize = 12.sp,
                        color = Color(0xFFC62828),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { NoteReminderReceiver.stopAlarm(context) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
            ) {
                Text("Stop", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}
