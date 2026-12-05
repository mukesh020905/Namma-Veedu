package com.nambaveedu.app.data.finance

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class DebtTransfer(
    val fromId: String,
    val toId: String,
    val amountPaise: Long
)

object FinanceCalculator {

    /** Parses decimal rupee string like "800", "800.5", "800.50" into exact integer paise without floats. */
    fun parseRupeesToPaise(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val regex = Regex("^\\d+(\\.\\d{1,2})?$")
        if (!regex.matches(trimmed)) return null
        val parts = trimmed.split(".")
        val rupees = parts[0].toLongOrNull() ?: return null
        val paisePart = if (parts.size == 2) parts[1].padEnd(2, '0').toLong() else 0L
        return rupees * 100L + paisePart
    }

    fun equalSplitPaise(totalPaise: Long, participantIds: List<String>): Map<String, Long> {
        require(totalPaise > 0) { "Amount must be positive" }
        val unique = participantIds.distinct().sorted()
        require(unique.isNotEmpty()) { "At least one participant required" }
        val base = totalPaise / unique.size
        val rem = (totalPaise % unique.size).toInt()
        return unique.mapIndexed { idx, id ->
            id to (base + if (idx < rem) 1L else 0L)
        }.toMap()
    }

    fun customSplitPaise(totalPaise: Long, custom: Map<String, Long>): Result<Map<String, Long>> {
        if (totalPaise <= 0) return Result.failure(IllegalArgumentException("Amount must be positive"))
        if (custom.values.any { it < 0 }) return Result.failure(IllegalArgumentException("Negative split not allowed"))
        val sum = custom.values.sum()
        if (sum != totalPaise) {
            return Result.failure(IllegalArgumentException("Split sum ($sum) does not match total ($totalPaise)"))
        }
        return Result.success(custom)
    }

    fun mealAttendanceSplitPaise(
        totalPaise: Long,
        allMemberIds: List<String>,
        attendingIds: List<String>
    ): Result<Map<String, Long>> {
        val attending = allMemberIds.distinct().filter { it in attendingIds }
        if (attending.isEmpty()) {
            return Result.failure(IllegalArgumentException("No attending members for meal split"))
        }
        val activeSplits = equalSplitPaise(totalPaise, attending)
        val full = allMemberIds.distinct().associateWith { id -> activeSplits[id] ?: 0L }
        return Result.success(full)
    }

    fun simplifyDebtsPaise(balances: Map<String, Long>): List<DebtTransfer> {
        val debtors = balances.filter { it.value < 0 }
            .map { it.key to -it.value }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()
        val creditors = balances.filter { it.value > 0 }
            .map { it.key to it.value }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()

        val transfers = mutableListOf<DebtTransfer>()
        var i = 0
        var j = 0
        while (i < debtors.size && j < creditors.size) {
            val (dId, dAmt) = debtors[i]
            val (cId, cAmt) = creditors[j]
            val pay = minOf(dAmt, cAmt)
            if (pay > 0) transfers.add(DebtTransfer(dId, cId, pay))
            debtors[i] = dId to (dAmt - pay)
            creditors[j] = cId to (cAmt - pay)
            if (debtors[i].second == 0L) i++
            if (creditors[j].second == 0L) j++
        }
        return transfers
    }

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountPaise: Long,
        note: String
    ): String {
        val rupees = amountPaise / 100
        val paise = (amountPaise % 100).toString().padStart(2, '0')
        val amountStr = "$rupees.$paise"
        val encPa = URLEncoder.encode(upiId, StandardCharsets.UTF_8.name())
        val encPn = URLEncoder.encode(payeeName, StandardCharsets.UTF_8.name())
        val encTn = URLEncoder.encode(note, StandardCharsets.UTF_8.name())
        return "upi://pay?pa=$encPa&pn=$encPn&am=$amountStr&cu=INR&tn=$encTn"
    }
}
