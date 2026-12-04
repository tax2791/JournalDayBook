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
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.kushal.mealapp.HomeActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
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
            (noteId % 100000).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ $noteTitle")
            .setContentText(noteContent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(noteContent))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setSound(alarmSoundUri)
            .setVibrate(longArrayOf(0, 800, 300, 800))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (isFlashAlert) {
            builder.setFullScreenIntent(pendingIntent, true)
        }

        // Explicit Audio Ringtone Playback
        try {
            val ringtone = RingtoneManager.getRingtone(context, alarmSoundUri)
            ringtone?.play()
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
            notificationManager.notify((noteId % 100000).toInt(), builder.build())
        } catch (e: Exception) {
            Log.e("NoteReminder", "Failed to post notification", e)
        }
    }

    companion object {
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
