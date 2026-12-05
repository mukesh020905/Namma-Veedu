package com.nambaveedu.app.data.repository

import com.nambaveedu.app.data.model.*
import javax.inject.Inject
import javax.inject.Singleton

interface HouseholdRepository {
    fun loadDemoDashboard(): DashboardUiState
}

@Singleton
class DemoHouseholdRepository @Inject constructor() : HouseholdRepository {
    override fun loadDemoDashboard(): DashboardUiState {
        return DashboardUiState(
            isLoading = false,
            isDemoData = true,
            houseName = "T-Nagar Boys Mansion",
            userName = "Karthik",
            monthlyHouseholdExpensePaise = 2845000L,
            individualMonthlyExpensePaise = 711250L,
            payablePaise = 125000L,
            receivablePaise = 240000L,
            squadMembers = listOf(
                SquadMemberDemo("m1", "Karthik", "KR", isAtHome = true, dinnerAttending = true),
                SquadMemberDemo("m2", "Arjun", "AR", isAtHome = true, dinnerAttending = true),
                SquadMemberDemo("m3", "Vignesh", "VG", isAtHome = true, dinnerAttending = true),
                SquadMemberDemo("m4", "Praveen", "PR", isAtHome = false, dinnerAttending = false)
            ),
            cookingDutyToday = "Arjun • Dinner (7:30 PM cutoff)",
            cleaningDutyToday = "Karthik • Kitchen & Living Room",
            pendingTasks = listOf(
                TaskItemDemo("t1", "Take out wet waste", "Vignesh", "Garbage", isCompleted = false),
                TaskItemDemo("t2", "Refill water can (20L)", "Karthik", "Utility", isCompleted = false),
                TaskItemDemo("t3", "Clean stove & counter", "Arjun", "Cleaning", isCompleted = true)
            ),
            lowStockGroceries = listOf(
                LowStockItemDemo("g1", "Ponni Rice", "1.2 kg left"),
                LowStockItemDemo("g2", "Sunflower Oil", "300 ml left"),
                LowStockItemDemo("g3", "Eggs", "2 pcs left")
            ),
            upcomingBills = listOf(
                UpcomingBillDemo("b1", "House Rent (Dec)", "Due in 3 days", 2200000L, isUrgent = true),
                UpcomingBillDemo("b2", "ACT Fibernet Wi-Fi", "Due in 6 days", 119900L, isUrgent = false)
            ),
            recentExpenses = listOf(
                RecentExpenseDemo("e1", "Koyambedu Veggies & Chicken", "Groceries", "Arjun", 84000L, "Today"),
                RecentExpenseDemo("e2", "TNEB Electricity Bill", "Electricity", "Karthik", 185000L, "Yesterday"),
                RecentExpenseDemo("e3", "HP Gas Cylinder Refill", "Gas", "Vignesh", 92000L, "2 days ago")
            ),
            recentMessages = listOf(
                RecentMessageDemo("msg1", "Arjun", "Dinner ku chicken vangi vachuten macha!", "6:15 PM"),
                RecentMessageDemo("msg2", "Praveen", "Inniku office late, dinner ku naan vara maten.", "5:40 PM")
            ),
            aiInsight = "3/4 squad members are attending dinner. Rice & Oil are running low — tap 'Add Grocery' to queue a run."
        )
    }
}
