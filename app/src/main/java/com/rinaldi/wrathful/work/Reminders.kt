package com.rinaldi.wrathful.work

import android.Manifest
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
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rinaldi.wrathful.MainActivity
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.money.MoneyFormatter
import com.rinaldi.wrathful.core.money.NumberStyle
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.domain.DebtMath
import java.time.YearMonth
import com.rinaldi.wrathful.data.repository.NetWorthRepository
import com.rinaldi.wrathful.domain.BillSchedule
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Jadwal kerja latar belakang. Semua unik → aman dipanggil berulang kali. */
@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) {
    private val wm get() = WorkManager.getInstance(context)

    fun ensureSnapshots() {
        wm.enqueueUniquePeriodicWork(
            SNAPSHOT_WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NetWorthSnapshotWorker>(1, TimeUnit.DAYS).build(),
        )
        // Satu snapshot segera supaya grafik punya titik hari ini tanpa menunggu 24 jam.
        wm.enqueueUniqueWork(SNAPSHOT_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<NetWorthSnapshotWorker>().build())
    }

    fun setBillReminders(enabled: Boolean) {
        if (!enabled) {
            wm.cancelUniqueWork(REMINDER_WORK)
            return
        }
        wm.enqueueUniquePeriodicWork(
            REMINDER_WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BillReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(REMIND_AT).toMinutes(), TimeUnit.MINUTES)
                .build(),
        )
    }

    fun snooze(billId: String, periodKey: String) {
        wm.enqueueUniqueWork(
            "$SNOOZE_PREFIX$billId", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BillReminderWorker>()
                .setInitialDelay(SNOOZE_HOURS, TimeUnit.HOURS)
                .setInputData(workDataOf(KEY_BILL_ID to billId, KEY_PERIOD to periodKey))
                .build(),
        )
    }

    private fun delayUntil(time: LocalTime): Duration {
        val now = LocalDateTime.now(clock)
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }

    companion object {
        private const val SNAPSHOT_WORK = "net_worth_snapshot_daily"
        private const val SNAPSHOT_NOW = "net_worth_snapshot_now"
        private const val REMINDER_WORK = "bill_reminders_daily"
        private const val SNOOZE_PREFIX = "bill_snooze_"
        private const val SNOOZE_HOURS = 3L
        private val REMIND_AT: LocalTime = LocalTime.of(9, 0)
        const val KEY_BILL_ID = "bill_id"
        const val KEY_PERIOD = "period_key"
    }
}

@HiltWorker
class NetWorthSnapshotWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val netWorth: NetWorthRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        netWorth.takeSnapshot()
        return Result.success()
    }
}

/**
 * Mengingatkan tagihan, cicilan, dan angsuran KPR yang belum lunas dan jatuh tempo hari ini atau besok,
 * serta piutang/utang sesuai remind_days_before. Dengan input [WorkScheduler.KEY_BILL_ID]
 * (hasil "Ingatkan nanti") hanya tagihan itu yang dicek ulang.
 */
@HiltWorker
class BillReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val bills: BillRepository,
    private val loans: LoanRepository,
    private val debts: DebtRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = preferences.preferences.first()
        if (!prefs.billReminders || !BillNotifications.canPost(applicationContext)) return Result.success()
        val today = LocalDate.now(clock)
        val onlyBill = inputData.getString(WorkScheduler.KEY_BILL_ID)
        val list = bills.bills.first().filter { onlyBill == null || it.id == onlyBill }
        for (bill in list) {
            val schedule = BillSchedule(bill.frequency, bill.dueDay, bill.dueMonth)
            val due = schedule.nextDue(today)
            val key = schedule.periodKey(due)
            val daysUntil = Duration.between(today.atStartOfDay(), due.atStartOfDay()).toDays()
            if (daysUntil <= 1 && key !in bill.paidPeriods) {
                BillNotifications.show(applicationContext, bill, key, daysUntil == 0L, format(bill.amount))
            }
        }
        if (onlyBill != null) return Result.success()

        val ctx = applicationContext
        val loanList = loans.loans.first()
        val months = listOf(YearMonth.from(today), YearMonth.from(today.plusDays(1))).distinct()
        months.flatMap { loanList.duesIn(it) }
            .filter { !it.paid && (it.date == today || it.date == today.plusDays(1)) }
            .forEach { due ->
                val title = ctx.getString(if (due.date == today) R.string.notif_bill_due_today else R.string.notif_bill_due_tomorrow, due.name)
                BillNotifications.showSimple(ctx, "loan|${due.id}|${due.month}", title, format(due.amount))
            }

        val allDebts = debts.debts.first()
        (allDebts.receivables + allDebts.borrowings)
            .filter { DebtMath.shouldRemind(it.dueDate, it.remindDaysBefore, it.balance.settled, today) }
            .forEach { d ->
                val days = Duration.between(today.atStartOfDay(), d.dueDate!!.atStartOfDay()).toDays().toInt()
                val receivable = d.kind == DebtKind.Receivable
                val title = if (days == 0) ctx.getString(if (receivable) R.string.notif_receivable_today else R.string.notif_borrowing_today, d.name)
                else ctx.resources.getQuantityString(if (receivable) R.plurals.notif_receivable_soon else R.plurals.notif_borrowing_soon, days, days, d.name)
                BillNotifications.showSimple(ctx, "debt|${d.id}|${d.dueDate}|$days", title, format(d.balance.outstanding))
            }
        return Result.success()
    }

    private suspend fun format(amount: Long): String =
        MoneyFormatter.format(amount, preferences.preferences.first().mainCurrency, NumberStyle.forLanguage(Locale.getDefault().language))
}

object BillNotifications {
    private const val CHANNEL = "bill_reminders"
    const val ACTION_MARK_PAID = "com.rinaldi.wrathful.action.MARK_PAID"
    const val ACTION_SNOOZE = "com.rinaldi.wrathful.action.SNOOZE"

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notificationId(billId: String, periodKey: String) = "$billId|$periodKey".hashCode()

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.notif_channel_bills), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    /** Notifikasi tanpa tombol aksi (cicilan/KPR/utang-piutang): ketuk membuka app. */
    @android.annotation.SuppressLint("MissingPermission") // dicek lewat canPost()
    fun showSimple(context: Context, key: String, title: String, text: String) {
        if (!canPost(context)) return
        ensureChannel(context)
        val id = key.hashCode()
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    @android.annotation.SuppressLint("MissingPermission") // dicek lewat canPost() sebelum dipanggil
    fun show(context: Context, bill: BillEntity, periodKey: String, dueToday: Boolean, amountText: String) {
        if (!canPost(context)) return
        ensureChannel(context)
        val id = notificationId(bill.id, periodKey)
        fun action(action: String, request: Int) = PendingIntent.getBroadcast(
            context, id * 4 + request,
            Intent(context, BillActionReceiver::class.java).setAction(action)
                .putExtra(WorkScheduler.KEY_BILL_ID, bill.id)
                .putExtra(WorkScheduler.KEY_PERIOD, periodKey),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = context.getString(if (dueToday) R.string.notif_bill_due_today else R.string.notif_bill_due_tomorrow, bill.name)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(amountText)
            .setContentIntent(open)
            .setAutoCancel(true)
            // Isi nominal tidak tampil di layar kunci.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(0, context.getString(R.string.action_mark_paid), action(ACTION_MARK_PAID, 1))
            .addAction(0, context.getString(R.string.action_snooze), action(ACTION_SNOOZE, 2))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

/** Aksi dari notifikasi tanpa membuka app. */
@AndroidEntryPoint
class BillActionReceiver : BroadcastReceiver() {
    @Inject lateinit var bills: BillRepository
    @Inject lateinit var scheduler: WorkScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val billId = intent.getStringExtra(WorkScheduler.KEY_BILL_ID) ?: return
        val period = intent.getStringExtra(WorkScheduler.KEY_PERIOD) ?: return
        NotificationManagerCompat.from(context).cancel(BillNotifications.notificationId(billId, period))
        when (intent.action) {
            BillNotifications.ACTION_SNOOZE -> scheduler.snooze(billId, period)
            BillNotifications.ACTION_MARK_PAID -> {
                val pending = goAsync()
                receiverScope.launch {
                    try { bills.setPaid(billId, period, paid = true) } finally { pending.finish() }
                }
            }
        }
    }

    private companion object {
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
