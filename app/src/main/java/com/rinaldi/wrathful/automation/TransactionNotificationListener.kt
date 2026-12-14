package com.rinaldi.wrathful.automation

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rinaldi.wrathful.MainActivity
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.data.repository.AutomationRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * Membaca notifikasi transaksi dari app bank/e-wallet yang DIPILIH pengguna. Paket lain dibuang
 * sebelum isinya disentuh. Hasil bacaan hanya masuk kotak konfirmasi; tidak ada yang keluar dari perangkat.
 */
@AndroidEntryPoint
class TransactionNotificationListener : NotificationListenerService() {

    @Inject lateinit var automation: AutomationRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val n = sbn.notification
        // Notifikasi berjalan (musik, unduhan) dan ringkasan grup bukan transaksi.
        if (sbn.isOngoing || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val allowShell = pkg == AutomationRepository.SHELL_PACKAGE && isDebuggable(this)
        scope.launch {
            if (!allowShell && !automation.isEnabled(pkg)) return@launch
            val extras = n.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
            automation.ingest(pkg, title, text, Instant.ofEpochMilli(sbn.postTime)) ?: return@launch
            AutomationNotifications.showPending(applicationContext, automation.pendingCount.first())
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun component(context: Context) = ComponentName(context, TransactionNotificationListener::class.java)

        fun isGranted(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        /** Layar izin akses notifikasi; langsung ke app ini kalau OS mendukung (API 30+). */
        fun settingsIntent(context: Context): Intent =
            if (Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
            } else {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }

        fun isDebuggable(context: Context): Boolean = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }
}

/** Satu notifikasi gabungan "N transaksi perlu dicek" — nominal tidak tampil di layar kunci. */
object AutomationNotifications {
    private const val CHANNEL = "automation_inbox"
    private const val ID = 7_001
    const val EXTRA_OPEN = "com.rinaldi.wrathful.extra.OPEN"
    const val OPEN_INBOX = "inbox"

    @android.annotation.SuppressLint("MissingPermission") // dicek di bawah
    fun showPending(context: Context, count: Int) {
        if (count <= 0) {
            NotificationManagerCompat.from(context).cancel(ID)
            return
        }
        val allowed = (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!allowed) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notif_channel_automation), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(
            context, ID,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, OPEN_INBOX).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.resources.getQuantityString(R.plurals.notif_pending_title, count, count))
            .setContentText(context.getString(R.string.notif_pending_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        NotificationManagerCompat.from(context).notify(ID, notification)
    }

    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}
