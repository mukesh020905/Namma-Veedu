package com.nambaveedu.app.data.model

data class SquadMemberDemo(
    val id: String,
    val name: String,
    val initials: String,
    val isAtHome: Boolean,
    val dinnerAttending: Boolean
)

data class RecentExpenseDemo(
    val id: String,
    val title: String,
    val category: String,
    val paidBy: String,
    val amountPaise: Long,
    val dateLabel: String
)

data class UpcomingBillDemo(
    val id: String,
    val title: String,
    val dueDateLabel: String,
    val amountPaise: Long,
    val isUrgent: Boolean
)

data class TaskItemDemo(
    val id: String,
    val title: String,
    val assignee: String,
    val category: String,
    val isCompleted: Boolean
)

data class LowStockItemDemo(
    val id: String,
    val name: String,
    val remainingLabel: String
)

data class RecentMessageDemo(
    val id: String,
    val sender: String,
    val text: String,
    val timeLabel: String
)

data class DashboardUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isDemoData: Boolean = true,
    val houseName: String = "T-Nagar Boys Mansion",
    val userName: String = "Karthik",
    val monthlyHouseholdExpensePaise: Long = 2845000L, // Rs. 28,450.00
    val individualMonthlyExpensePaise: Long = 711250L, // Rs. 7,112.50
    val payablePaise: Long = 125000L, // Rs. 1,250.00
    val receivablePaise: Long = 240000L, // Rs. 2,400.00
    val squadMembers: List<SquadMemberDemo> = emptyList(),
    val cookingDutyToday: String = "Arjun (Dinner: Chicken Kuzhambu & Rice)",
    val cleaningDutyToday: String = "Karthik (Kitchen & Hall)",
    val pendingTasks: List<TaskItemDemo> = emptyList(),
    val lowStockGroceries: List<LowStockItemDemo> = emptyList(),
    val upcomingBills: List<UpcomingBillDemo> = emptyList(),
    val recentExpenses: List<RecentExpenseDemo> = emptyList(),
    val recentMessages: List<RecentMessageDemo> = emptyList(),
    val aiInsight: String = "Grocery spend is 12% lower than last month. 3/4 squad members are in for dinner tonight!",
    val userDinnerAttending: Boolean = true,
    val statusBannerMessage: String? = null
)

fun formatRupeesFromPaise(paise: Long): String {
    val negative = paise < 0
    val absPaise = kotlin.math.abs(paise)
    val rupees = absPaise / 100
    val remainder = absPaise % 100
    val prefix = if (negative) "-₹" else "₹"
    return if (remainder == 0L) {
        "$prefix$rupees"
    } else {
        "$prefix$rupees.${remainder.toString().padStart(2, '0')}"
    }
}
