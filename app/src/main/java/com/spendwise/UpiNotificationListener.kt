package com.spendwise

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.spendwise.data.AppDatabase
import com.spendwise.data.Transaction
import com.spendwise.data.UpiDecisionReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Locale

/** Locally parses supported UPI-app notifications; it never reads SMS or contacts a bank. */
class UpiNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val allowed = prefs.getStringSet(KEY_ALLOWED_PACKAGES, DEFAULT_PACKAGES)?.toSet() ?: DEFAULT_PACKAGES
        if (sbn.packageName !in allowed) return

        val extras = sbn.notification.extras ?: return
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
        ).filterNotNull().joinToString(" ").take(1200)
        val parsed = parseUpiText(text) ?: return
        val fingerprint = sha256("${sbn.packageName}|${parsed.amount}|${parsed.party.lowercase(Locale.ROOT)}|${parsed.reference}|${sbn.postTime / 120000}")
        scope.launch {
            val dao = AppDatabase.get(applicationContext).transactionDao()
            if (dao.fingerprintExists(fingerprint)) return@launch
            val id = dao.insert(Transaction(
                amount = parsed.amount,
                currency = "INR",
                direction = parsed.direction,
                party = parsed.party,
                category = if (parsed.direction == "INCOMING") "UPI received" else "UPI payment",
                paymentMethod = "UPI · ${appLabel(sbn.packageName)}",
                status = "AWAITING_CONFIRMATION",
                note = "Detected from app notification. Verify payment in your UPI app/bank.",
                occurredAt = sbn.postTime,
                source = "UPI_NOTIFICATION",
                fingerprint = fingerprint
            ))
            if (id > 0) showConfirmation(id, parsed.amount, parsed.party, sbn.packageName)
        }
    }

    private fun showConfirmation(id: Long, amount: Double, party: String, sourcePackage: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = "upi_confirmation"
        manager.createNotificationChannel(NotificationChannel(channelId, "UPI payment confirmation", NotificationManager.IMPORTANCE_HIGH))
        fun action(label: String, decision: String): android.app.PendingIntent {
            val intent = Intent(this, UpiDecisionReceiver::class.java).apply {
                putExtra(UpiDecisionReceiver.EXTRA_TRANSACTION_ID, id)
                putExtra(UpiDecisionReceiver.EXTRA_DECISION, decision)
            }
            return android.app.PendingIntent.getBroadcast(
                this, (id * 10 + if (decision == "YES") 1 else 2).toInt(), intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(com.spendwise.R.drawable.ic_rupeeradar)
            .setContentTitle("UPI payment detected — please confirm")
            .setContentText("₹${"%.2f".format(Locale.getDefault(), amount)} · $party · ${appLabel(sourcePackage)}")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Did this payment actually happen? Verify it in your UPI app or bank before choosing YES."))
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(0, "YES · Confirm", action("YES", "YES"))
            .addAction(0, "NO · Reject", action("NO", "NO"))
            .build()
        manager.notify(id.toInt(), notification)
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { "UPI app" }

    companion object {
        const val PREFS = "rupeeradar_upi"
        const val KEY_ALLOWED_PACKAGES = "allowed_upi_packages"
        val DEFAULT_PACKAGES = setOf("com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm")
        fun openNotificationAccess(context: Context) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        fun isAccessEnabled(context: Context): Boolean {
            val expected = ComponentName(context, UpiNotificationListener::class.java)
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            return enabled.split(":").any { ComponentName.unflattenFromString(it) == expected }
        }
    }
}

private data class ParsedUpi(val amount: Double, val party: String, val direction: String, val reference: String)

/** Conservative parser: only notifications explicitly indicating success/receipt are staged for review. */
private fun parseUpiText(raw: String): ParsedUpi? {
    val text = raw.replace('\n', ' ').trim()
    if (text.isBlank()) return null
    val lower = text.lowercase(Locale.ROOT)
    val failureWords = listOf("failed", "failure", "declined", "not successful", "pending", "processing", "reversed")
    if (failureWords.any { lower.contains(it) }) return null
    val success = listOf("paid", "payment successful", "sent successfully", "debited", "received", "credited", "successfully transferred")
    if (success.none { lower.contains(it) }) return null
    val amountMatch = Regex("(?i)(?:₹|rs\\.?\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)").find(text)
        ?: Regex("(?i)([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:inr|rupees?)").find(text)
        ?: return null
    val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull()?.takeIf { it > 0 } ?: return null
    val incoming = listOf("received", "credited").any { lower.contains(it) } && !listOf("debited", "paid", "sent").any { lower.contains(it) }
    val partyMatch = Regex("(?i)(?:to|from|at)\\s+([A-Za-z0-9 .&'_-]{2,48}?)(?:\\s+(?:on|via|using|upi|ref|utr|txn|transaction)|[.,;]|$)").find(text)
    val party = partyMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() } ?: "UPI contact / merchant"
    val ref = Regex("(?i)(?:upi\\s*ref|utr|txn(?:\\s*id)?|transaction\\s*id)[: # -]*([A-Za-z0-9-]{6,})").find(text)?.groupValues?.get(1) ?: ""
    return ParsedUpi(amount, party, if (incoming) "INCOMING" else "OUTGOING", ref)
}

private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
