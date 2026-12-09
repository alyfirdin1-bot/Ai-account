package com.example.finance

import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import java.util.UUID

object FinanceNotificationParser {

    private val amountRegex = Regex(
        """(?:tk\.?|bdt|৳|টাকা)\s*([0-9,]+(?:\.[0-9]{1,2})?)|([0-9,]+(?:\.[0-9]{1,2})?)\s*(?:tk\.?|bdt|৳|টাকা)""",
        RegexOption.IGNORE_CASE
    )

    private val financeKeywords = listOf(
        "bkash", "b-kash", "বিকাশ",
        "nagad", "নগদ",
        "rocket", "রকেট",
        "upay", "উপায়",
        "cellfin", "nexus", "brac", "islami", "city", "dbbl", "ebl", "sonali", "bank",
        "cash in", "cash out", "send money", "payment", "received tk", "credited", "debited", "a/c", "trxid"
    )

    private val incomeKeywords = listOf(
        "received", "cash in", "cash-in", "credited", "deposited", "refund", "add money", "পেয়েছেন", "জমা"
    )

    private val expenseKeywords = listOf(
        "cash out", "cash-out", "send money", "payment", "paid", "debited", "withdrawn", "purchase", "recharge", "bill", "spent", "খরচ", "পাঠিয়েছেন"
    )

    fun parseFromNotification(
        packageName: String,
        title: String,
        body: String
    ): FinanceTransaction? {
        val combined = "$title $body".trim()
        if (combined.length < 8) return null
        val lower = combined.lowercase()

        val looksFinancial = financeKeywords.any { lower.contains(it) } ||
            lower.contains("trxid") || lower.contains("txn")
        if (!looksFinancial) return null

        val match = amountRegex.find(combined) ?: return null
        val rawNum = (match.groupValues[1].ifBlank { match.groupValues[2] }).replace(",", "")
        val amount = rawNum.toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount > 50_000_000.0) return null

        val isIncome = incomeKeywords.any { lower.contains(it) }
        val isExpense = expenseKeywords.any { lower.contains(it) }
        val type = when {
            isIncome && !isExpense -> FinanceType.INCOME
            isExpense -> FinanceType.EXPENSE
            else -> FinanceType.EXPENSE
        }

        val provider = when {
            lower.contains("bkash") || lower.contains("বিকাশ") || packageName.contains("bkash") -> "bKash"
            lower.contains("nagad") || lower.contains("নগদ") || packageName.contains("nagad") -> "Nagad"
            lower.contains("rocket") || lower.contains("রকেট") -> "Rocket"
            lower.contains("upay") || lower.contains("উপায়") -> "Upay"
            lower.contains("bank") || lower.contains("credited") || lower.contains("debited") -> "Bank"
            else -> "MFS / SMS"
        }

        val cleanTitle = when (type) {
            FinanceType.INCOME -> "$provider টাকা এসেছে"
            FinanceType.EXPENSE -> "$provider খরচ/পেমেন্ট"
        }

        return FinanceTransaction(
            id = UUID.randomUUID().toString(),
            type = type,
            amountBdt = amount,
            provider = provider,
            title = cleanTitle,
            note = body.take(120)
        )
    }
}
