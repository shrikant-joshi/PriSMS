package com.fortytwoquirks.prisms.data

import android.Manifest
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.fortytwoquirks.prisms.domain.SimSlotInfo
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.receiver.SmsSentStatusReceiver

data class RawSms(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val isIncoming: Boolean,
    val isRead: Boolean,
    val smsType: Int = Telephony.Sms.MESSAGE_TYPE_INBOX,
    val subscriptionId: Int? = null
)

data class ContactSuggestion(
    val name: String,
    val phoneNumber: String
)

class SmsProviderRepository(private val context: Context) {

    fun hasReadSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasSendSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    fun getDefaultSmsSubscriptionId(): Int? {
        val subId = SubscriptionManager.getDefaultSmsSubscriptionId()
        return subId.takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID && it >= 0 }
    }

    /**
     * Lists active SIM subscriptions on the device (requires optional READ_PHONE_STATE).
     * Returns an empty list gracefully if permission is denied or unavailable.
     */
    fun getActiveSimSlots(): List<SimSlotInfo> {
        if (!hasPhoneStatePermission()) return emptyList()
        return runCatching {
            val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
            @Suppress("MissingPermission")
            val list = sm.activeSubscriptionInfoList.orEmpty()
            list.map { info ->
                SimSlotInfo(
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    displayName = info.displayName?.toString().orEmpty(),
                    carrierName = info.carrierName?.toString().orEmpty(),
                    iconTint = info.iconTint
                )
            }.sortedBy { it.slotIndex }
        }.getOrDefault(emptyList())
    }

    fun isDefaultSmsApp(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }

    fun readAllMessages(limit: Int? = null): List<RawSms> {
        if (!hasReadSmsPermission()) return emptyList()
        val result = mutableListOf<RawSms>()
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.SUBSCRIPTION_ID
        )
        val sortOrder = if (limit != null) {
            "${Telephony.Sms.DATE} DESC LIMIT $limit"
        } else {
            "${Telephony.Sms.DATE} DESC"
        }
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadCol = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrCol = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeCol = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readCol = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
                val subCol = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (cursor.moveToNext()) {
                    val type = cursor.getInt(typeCol)
                    val subId = if (subCol >= 0 && !cursor.isNull(subCol)) {
                        cursor.getInt(subCol).takeIf { it >= 0 }
                    } else {
                        null
                    }
                    result += RawSms(
                        id = cursor.getLong(idCol),
                        threadId = cursor.getLong(threadCol),
                        address = cursor.getString(addrCol).orEmpty().ifBlank { "Unknown" },
                        body = cursor.getString(bodyCol).orEmpty(),
                        timestamp = cursor.getLong(dateCol),
                        isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                        isRead = cursor.getInt(readCol) == 1,
                        smsType = type,
                        subscriptionId = subId
                    )
                }
            }
        }
        return result
    }

    fun insertIncomingSms(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int? = null
    ): Long? {
        if (!isDefaultSmsApp()) return null
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestampMillis)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                if (subscriptionId != null && subscriptionId >= 0) {
                    put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                }
            }
            val uri: Uri? = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            uri?.lastPathSegment?.toLongOrNull()
        }.getOrNull()
    }

    fun insertSentSms(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int? = null
    ): Long? = insertOutgoingSms(
        address = address,
        body = body,
        timestampMillis = timestampMillis,
        type = Telephony.Sms.MESSAGE_TYPE_SENT,
        subscriptionId = subscriptionId
    )

    fun insertOutgoingSms(
        address: String,
        body: String,
        timestampMillis: Long,
        type: Int,
        threadId: Long? = null,
        subscriptionId: Int? = null
    ): Long? {
        if (!isDefaultSmsApp()) return null
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestampMillis)
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, type)
                if (threadId != null && threadId > 0L) {
                    put(Telephony.Sms.THREAD_ID, threadId)
                }
                if (subscriptionId != null && subscriptionId >= 0) {
                    put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                }
            }
            val targetUri = when (type) {
                Telephony.Sms.MESSAGE_TYPE_OUTBOX -> Telephony.Sms.Outbox.CONTENT_URI
                Telephony.Sms.MESSAGE_TYPE_FAILED -> Telephony.Sms.CONTENT_URI
                else -> Telephony.Sms.Sent.CONTENT_URI
            }
            val uri: Uri? = context.contentResolver.insert(targetUri, values)
            uri?.lastPathSegment?.toLongOrNull()
        }.getOrNull()
    }

    fun updateSmsType(smsId: Long, type: Int, onlyIfCurrentType: Int? = null): Boolean {
        if (!isDefaultSmsApp() || smsId <= 0L) return false
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.TYPE, type)
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            val where = if (onlyIfCurrentType != null) {
                "${Telephony.Sms._ID} = ? AND ${Telephony.Sms.TYPE} = ?"
            } else {
                "${Telephony.Sms._ID} = ?"
            }
            val args = if (onlyIfCurrentType != null) {
                arrayOf(smsId.toString(), onlyIfCurrentType.toString())
            } else {
                arrayOf(smsId.toString())
            }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                where,
                args
            )
            updated > 0
        }.getOrDefault(false)
    }

    fun deleteSms(smsId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            val deleted = context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms._ID} = ?",
                arrayOf(smsId.toString())
            )
            deleted > 0
        }.getOrDefault(false)
    }

    fun deleteThread(threadId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            val deleted = context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            )
            deleted > 0
        }.getOrDefault(false)
    }

    fun markThreadRead(threadId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
            updated > 0
        }.getOrDefault(false)
    }

    fun markThreadUnread(threadId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            val latestIncomingId = context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms._ID),
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.TYPE} = ?",
                arrayOf(threadId.toString(), Telephony.Sms.MESSAGE_TYPE_INBOX.toString()),
                "${Telephony.Sms.DATE} DESC LIMIT 1"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            } ?: return@runCatching false

            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
            }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms._ID} = ?",
                arrayOf(latestIncomingId.toString())
            )
            updated > 0
        }.getOrDefault(false)
    }

    fun markSmsRead(smsId: Long): Boolean {
        if (!isDefaultSmsApp()) return false
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms._ID} = ?",
                arrayOf(smsId.toString())
            )
            updated > 0
        }.getOrDefault(false)
    }

    private fun resolveSmsManager(subscriptionId: Int? = null): SmsManager {
        val targetSubId = subscriptionId?.takeIf { it >= 0 }
            ?: getDefaultSmsSubscriptionId()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java)
            if (targetSubId != null) {
                runCatching { base.createForSubscriptionId(targetSubId) }.getOrElse { base }
            } else {
                base
            }
        } else {
            @Suppress("DEPRECATION")
            if (targetSubId != null) {
                runCatching { SmsManager.getSmsManagerForSubscriptionId(targetSubId) }
                    .getOrElse { SmsManager.getDefault() }
            } else {
                SmsManager.getDefault()
            }
        }
    }

    /**
     * Validates the destination strictly, pre-inserts an OUTBOX row (when default SMS app),
     * dispatches via SmsManager (for the chosen or smart-selected SIM subscription) with real
     * PendingIntent sent callbacks, and marks FAILED immediately if the call throws synchronously.
     *
     * Returns the inserted/resolved threadId on success so callers can jump straight into it.
     */
    fun sendSms(address: String, body: String, subscriptionId: Int? = null): Result<Long> {
        val trimmedBody = body.trim()
        if (trimmedBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        if (!SmsAddressHelper.isValidSendAddress(address)) {
            return Result.failure(IllegalArgumentException("Invalid recipient phone number: \"$address\""))
        }
        if (!hasSendSmsPermission()) {
            return Result.failure(SecurityException("SEND_SMS permission not granted"))
        }

        val cleanAddress = SmsAddressHelper.sanitizeForSend(address)
        val effectiveSubId = subscriptionId?.takeIf { it >= 0 } ?: getDefaultSmsSubscriptionId()
        val threadId = getOrCreateThreadId(cleanAddress)
        val timestamp = System.currentTimeMillis()
        val insertedSmsId = insertOutgoingSms(
            address = cleanAddress,
            body = trimmedBody,
            timestampMillis = timestamp,
            type = Telephony.Sms.MESSAGE_TYPE_OUTBOX,
            threadId = threadId,
            subscriptionId = effectiveSubId
        )

        return try {
            val manager = resolveSmsManager(effectiveSubId)
            val parts = manager.divideMessage(trimmedBody)
            val baseReqCode = ((insertedSmsId ?: timestamp) and 0x0FFFFFFF).toInt()
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            for (i in parts.indices) {
                val sentIntent = Intent(context, SmsSentStatusReceiver::class.java).apply {
                    action = SmsSentStatusReceiver.ACTION_SMS_SENT
                    putExtra(SmsSentStatusReceiver.EXTRA_SMS_ID, insertedSmsId ?: -1L)
                    putExtra(SmsSentStatusReceiver.EXTRA_ADDRESS, cleanAddress)
                    putExtra(SmsSentStatusReceiver.EXTRA_PART_INDEX, i)
                    putExtra(SmsSentStatusReceiver.EXTRA_PART_COUNT, parts.size)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                sentIntents += PendingIntent.getBroadcast(context, baseReqCode + i, sentIntent, flags)
            }

            if (parts.size > 1) {
                manager.sendMultipartTextMessage(cleanAddress, null, parts, sentIntents, null)
            } else {
                manager.sendTextMessage(cleanAddress, null, trimmedBody, sentIntents.first(), null)
            }
            Result.success(threadId)
        } catch (err: Exception) {
            if (insertedSmsId != null) {
                updateSmsType(insertedSmsId, Telephony.Sms.MESSAGE_TYPE_FAILED)
            }
            Result.failure(err)
        }
    }

    fun resolveContactName(address: String): String? {
        if (!hasContactsPermission() || address.isBlank()) return null
        if (address.any { it.isLetter() }) return null
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun searchContacts(query: String, limit: Int = 20): List<ContactSuggestion> {
        if (!hasContactsPermission()) return emptyList()
        val trimmed = query.trim()
        val results = mutableListOf<ContactSuggestion>()
        val seenKeys = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection: String?
        val selectionArgs: Array<String>?
        if (trimmed.isNotEmpty()) {
            selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
            selectionArgs = arrayOf("%$trimmed%", "%$trimmed%")
        } else {
            selection = null
            selectionArgs = null
        }

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < limit) {
                    val name = cursor.getString(nameCol).orEmpty().trim()
                    val num = cursor.getString(numCol).orEmpty().trim()
                    if (num.isBlank()) continue
                    val matchKey = SmsAddressHelper.normalizeForMatch(num)
                    if (matchKey.isEmpty() || !seenKeys.add(matchKey)) continue
                    results += ContactSuggestion(
                        name = name.ifBlank { num },
                        phoneNumber = num
                    )
                }
            }
        }
        return results
    }

    fun getOrCreateThreadId(address: String): Long {
        val clean = if (SmsAddressHelper.isValidSendAddress(address)) {
            SmsAddressHelper.sanitizeForSend(address)
        } else {
            address.trim()
        }
        return runCatching {
            Telephony.Threads.getOrCreateThreadId(context, clean)
        }.getOrElse {
            clean.lowercase().hashCode().toLong() and 0x7FFFFFFF
        }
    }
}
