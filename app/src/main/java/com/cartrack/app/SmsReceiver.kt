package com.cartrack.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.security.MessageDigest

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        messages.forEach { sms ->
            val body = sms.messageBody ?: return@forEach
            val parsed = SmsExpenseParser.parse(body) ?: return@forEach
            val hash = MessageDigest.getInstance("SHA-256").digest((sms.originatingAddress.orEmpty() + body + sms.timestampMillis).toByteArray()).joinToString("") { "%02x".format(it) }
            CarDatabase(context).addExpense(sms.timestampMillis, parsed.category, parsed.amount, parsed.litres, parsed.merchant, body.take(250), "SMS", hash)
        }
    }
}

data class ParsedExpense(val category: String, val amount: Double, val litres: Double?, val merchant: String?)
object SmsExpenseParser {
    private val amountRegex = Regex("(?i)(?:INR|Rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)|(?:debited|spent|paid|purchase)\\D{0,20}([0-9,]+(?:\\.[0-9]{1,2})?)")
    private val litreRegex = Regex("(?i)([0-9]+(?:\\.[0-9]+)?)\\s*(?:L|litre|litres|liter|liters)\\b")
    fun parse(body: String): ParsedExpense? {
        val lower = body.lowercase()
        val match = amountRegex.find(body) ?: return null
        val amount = (match.groupValues[1].ifBlank { match.groupValues[2] }).replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0 || amount > 500000) return null
        val fuel = listOf("petrol", "diesel", "cng", "fuel", "hpcl", "iocl", "bpcl", "bharat petroleum", "indian oil", "hindustan petroleum").any { lower.contains(it) }
        val toll = listOf("fastag", "toll plaza", "toll fee").any { lower.contains(it) }
        val category = if (fuel) "Fuel" else if (toll) "Toll" else "Other"
        val litres = if (fuel) litreRegex.find(body)?.groupValues?.get(1)?.toDoubleOrNull() else null
        return ParsedExpense(category, amount, litres, null)
    }
}
