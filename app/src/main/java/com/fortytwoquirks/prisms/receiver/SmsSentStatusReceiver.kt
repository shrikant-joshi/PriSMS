package com.fortytwoquirks.prisms.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsManager
import android.widget.Toast
import com.fortytwoquirks.prisms.PriSmsApp
import com.fortytwoquirks.prisms.data.SmsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives real carrier/radio send callbacks from SmsManager so outgoing SMS rows
 * transition honestly from OUTBOX (Sending…) to SENT or FAILED.
 */
class SmsSentStatusReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SMS_SENT = "com.fortytwoquirks.prisms.ACTION_SMS_SENT"
        const val EXTRA_SMS_ID = "extra_sms_id"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_PART_INDEX = "extra_part_index"
        const val EXTRA_PART_COUNT = "extra_part_count"

        fun describeResultCode(code: Int): String = when (code) {
            Activity.RESULT_OK -> "Message sent"
            SmsManager.RESULT_ERROR_NO_SERVICE -> "No cellular service"
            SmsManager.RESULT_ERROR_RADIO_OFF -> "Radio off (airplane mode?)"
            SmsManager.RESULT_ERROR_NULL_PDU -> "Carrier PDU error"
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "SMS sending limit exceeded"
            SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED -> "Short code blocked by carrier"
            SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED -> "Short code permanently blocked"
            SmsManager.RESULT_ERROR_FDN_CHECK_FAILURE -> "Blocked by fixed dialing list"
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "Carrier rejected SMS or no SIM/balance"
            else -> "SMS send failed (code $code)"
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SMS_SENT) return
        val smsId = intent.getLongExtra(EXTRA_SMS_ID, -1L)
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val partIndex = intent.getIntExtra(EXTRA_PART_INDEX, 0)
        val partCount = intent.getIntExtra(EXTRA_PART_COUNT, 1).coerceAtLeast(1)
        val succeeded = resultCode == Activity.RESULT_OK
        val isLastPart = partIndex >= partCount - 1

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as? PriSmsApp)?.repository ?: SmsRepository(context)
                if (smsId > 0) {
                    if (!succeeded) {
                        repo.provider.updateSmsType(smsId, Telephony.Sms.MESSAGE_TYPE_FAILED)
                    } else if (isLastPart) {
                        // Only transition OUTBOX -> SENT so an earlier failed part is never masked
                        repo.provider.updateSmsType(
                            smsId = smsId,
                            type = Telephony.Sms.MESSAGE_TYPE_SENT,
                            onlyIfCurrentType = Telephony.Sms.MESSAGE_TYPE_OUTBOX
                        )
                    }
                    repo.triggerRefresh()
                }
            } finally {
                pending.finish()
            }
        }

        if (!succeeded) {
            val reason = describeResultCode(resultCode)
            val label = if (address.isNotBlank()) "Failed to send to $address: $reason" else reason
            Toast.makeText(context, label, Toast.LENGTH_LONG).show()
        } else if (isLastPart) {
            val label = if (address.isNotBlank()) "SMS sent to $address" else "SMS sent"
            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
        }
    }
}
