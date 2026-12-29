package com.spendwise.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Handles YES/NO actions from the UPI confirmation notification. */
class UpiDecisionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L)
        val decision = intent.getStringExtra(EXTRA_DECISION) ?: return
        if (id <= 0L || decision !in setOf("YES", "NO")) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                AppDatabase.get(context).transactionDao().setStatus(
                    id, if (decision == "YES") "SUCCESS" else "REJECTED"
                )
                NotificationManagerCompat.from(context).cancel(id.toInt())
            } finally {
                pending.finish()
            }
        }
    }
    companion object {
        const val EXTRA_TRANSACTION_ID = "transaction_id"
        const val EXTRA_DECISION = "decision"
    }
}
