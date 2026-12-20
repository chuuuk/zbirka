package ua.zbirka.app.data.media

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ua.zbirka.app.MainActivity
import ua.zbirka.app.R
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lightweight local reminder scheduler for dated menus using Android AlarmManager.
 * Schedules up to 2 context-aware prep reminders:
 *  - ~24 hours before event: thaw meat/poultry/fish in fridge
 *  - ~18 hours before event (evening before): prep/chill make-ahead salads or layered cakes
 */
object MenuReminderScheduler {

    private const val PREFS_NAME = "zbirka_menu_reminders"
    private const val KEY_ENABLED_PREFIX = "enabled_"
    const val CHANNEL_ID = "zbirka_menu_reminders"

    const val EXTRA_MENU_ID = "extra_menu_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    fun isFutureEventDate(eventDateIso: String?): Boolean {
        if (eventDateIso.isNullOrBlank()) return false
        val parsed = runCatching { LocalDate.parse(eventDateIso.trim()) }.getOrNull() ?: return false
        return parsed.isAfter(LocalDate.now())
    }

    fun isEnabled(context: Context, menuId: MenuId): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("$KEY_ENABLED_PREFIX${menuId.value}", false)
    }

    fun setEnabled(
        context: Context,
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
        enabled: Boolean,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("$KEY_ENABLED_PREFIX${menu.id.value}", enabled).apply()
        if (enabled) {
            scheduleForMenu(context, menu, recipesById)
        } else {
            cancelForMenu(context, menu.id)
        }
    }

    fun rescheduleIfEnabled(
        context: Context,
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
    ) {
        if (isEnabled(context, menu.id)) {
            scheduleForMenu(context, menu, recipesById)
        }
    }

    fun scheduleForMenu(
        context: Context,
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
    ) {
        cancelForMenu(context, menu.id)
        val iso = menu.eventDateIso?.trim().orEmpty()
        val eventDate = runCatching { LocalDate.parse(iso) }.getOrNull()
        if (eventDate == null) {
            AppEventLogger.log("REMINDER", "Skipped scheduling for '${menu.title}': missing or invalid event date ('$iso')")
            return
        }
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        // Assume event prep day target at 12:00 local time on eventDate
        val eventNoonMs = eventDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        val hasMeat = MenuDishLinkPolicy.hasMeatOrFish(menu, recipesById)
        val hasMakeAhead = MenuDishLinkPolicy.hasMakeAheadSaladsOrCakes(menu, recipesById)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            AppEventLogger.log("REMINDER", "Skipped scheduling for '${menu.title}': AlarmManager unavailable")
            return
        }

        var scheduledCount = 0

        // 1. 24 hours before event: thawing reminder (or general prep reminder if neither meat nor make-ahead)
        val thawTriggerMs = eventNoonMs - 24L * 60L * 60L * 1000L
        if ((hasMeat || !hasMakeAhead) && thawTriggerMs > nowMs) {
            val body = if (hasMeat) {
                context.getString(R.string.menu_reminder_thaw_body, menu.title)
            } else {
                context.getString(R.string.menu_reminder_prep_body, menu.title)
            }
            scheduleAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = requestCodeFor(menu.id, slot = 1),
                triggerAtMs = thawTriggerMs,
                menuId = menu.id.value,
                title = context.getString(R.string.menu_reminder_notif_title, menu.title),
                body = body,
            )
            scheduledCount++
            AppEventLogger.log("REMINDER", "Scheduled slot 1 reminder for '${menu.title}' at ${java.util.Date(thawTriggerMs)}")
        }

        // 2. Evening before (~18 hours before event noon = 18:00 the day before): salads/cakes prep
        val eveningTriggerMs = eventNoonMs - 18L * 60L * 60L * 1000L
        if (hasMakeAhead && eveningTriggerMs > nowMs) {
            scheduleAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = requestCodeFor(menu.id, slot = 2),
                triggerAtMs = eveningTriggerMs,
                menuId = menu.id.value,
                title = context.getString(R.string.menu_reminder_notif_title, menu.title),
                body = context.getString(R.string.menu_reminder_prep_body, menu.title),
            )
            scheduledCount++
            AppEventLogger.log("REMINDER", "Scheduled slot 2 reminder for '${menu.title}' at ${java.util.Date(eveningTriggerMs)}")
        }

        if (scheduledCount == 0) {
            AppEventLogger.log("REMINDER", "Skipped scheduling for '${menu.title}': all trigger times are in the past")
        }
    }

    fun cancelForMenu(context: Context, menuId: MenuId) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (slot in 1..2) {
            val intent = Intent(context, MenuReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                requestCodeFor(menuId, slot),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
        AppEventLogger.log("REMINDER", "Canceled reminders for menu '${menuId.value}'")
    }

    fun clearAndCancelForMenu(context: Context, menuId: MenuId) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("$KEY_ENABLED_PREFIX${menuId.value}").apply()
        cancelForMenu(context, menuId)
    }

    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMs: Long,
        menuId: String,
        title: String,
        body: String,
    ) {
        val intent = Intent(context, MenuReminderReceiver::class.java).apply {
            putExtra(EXTRA_MENU_ID, menuId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    private fun requestCodeFor(menuId: MenuId, slot: Int): Int {
        val base = (menuId.value.hashCode() and 0x0FFFFFFF)
        return base * 4 + slot
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.menu_reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            manager.createNotificationChannel(channel)
        }
    }
}

class MenuReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        MenuReminderScheduler.ensureChannel(context)
        val title = intent.getStringExtra(MenuReminderScheduler.EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(MenuReminderScheduler.EXTRA_BODY) ?: return
        val notificationId = intent.getIntExtra(MenuReminderScheduler.EXTRA_NOTIFICATION_ID, 7001)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, MenuReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
