package com.nambaveedu.app.ui.household

import androidx.lifecycle.ViewModel
import com.nambaveedu.app.data.remote.HouseholdDto
import com.nambaveedu.app.data.remote.MemberDto
import com.nambaveedu.app.data.repository.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject

data class HouseholdManagementUiState(
    val syncStatus: SyncStatus = SyncStatus.DEMO_ONLY,
    val activeHousehold: HouseholdDto = HouseholdDto(
        id = "demo-house-1",
        name = "T-Nagar Boys Mansion",
        address = "14, South Usman Rd, Chennai",
        member_uids = listOf("m1", "m2", "m3", "m4"),
        admin_uids = listOf("m1")
    ),
    val members: List<MemberDto> = listOf(
        MemberDto("m1", "Karthik", "karthik@nambaveedu.app", "ADMIN", "ACTIVE"),
        MemberDto("m2", "Arjun", "arjun@nambaveedu.app", "MEMBER", "ACTIVE"),
        MemberDto("m3", "Vignesh", "vignesh@nambaveedu.app", "MEMBER", "ACTIVE"),
        MemberDto("m5", "Surya", "surya@nambaveedu.app", "MEMBER", "PENDING")
    ),
    val generatedInviteCode: String? = null,
    val driveLinked: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class HouseholdViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(HouseholdManagementUiState())
    val uiState: StateFlow<HouseholdManagementUiState> = _uiState.asStateFlow()

    fun createHouseholdLocalPreview(name: String) {
        if (name.trim().length < 2) {
            _uiState.update { it.copy(statusMessage = "House name must be at least 2 characters.") }
            return
        }
        val newId = UUID.randomUUID().toString().take(8)
        _uiState.update {
            it.copy(
                activeHousehold = HouseholdDto(id = newId, name = name.trim(), member_uids = listOf("m1"), admin_uids = listOf("m1")),
                members = listOf(MemberDto("m1", "Karthik", "karthik@nambaveedu.app", "ADMIN", "ACTIVE")),
                statusMessage = "Created household '${name.trim()}' (Demo preview — connects to FastAPI + Firestore when configured)"
            )
        }
    }

    fun generateInviteCode() {
        val code = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        _uiState.update {
            it.copy(
                generatedInviteCode = code,
                statusMessage = "Invite code $code generated (Demo preview)"
            )
        }
    }

    fun approveMember(uid: String) {
        _uiState.update { state ->
            state.copy(
                members = state.members.map { m ->
                    if (m.uid == uid) m.copy(status = "ACTIVE") else m
                },
                statusMessage = "Approved member $uid"
            )
        }
    }

    fun removeMember(uid: String) {
        _uiState.update { state ->
            state.copy(
                members = state.members.filterNot { it.uid == uid && it.role != "ADMIN" },
                statusMessage = "Updated squad membership"
            )
        }
    }

    fun toggleDriveLinkDemo() {
        _uiState.update {
            val next = !it.driveLinked
            it.copy(
                driveLinked = next,
                statusMessage = if (next) {
                    "Google Drive OAuth (drive.file) ready — configure GOOGLE_OAUTH_CLIENT_ID in backend/.env"
                } else {
                    "Google Drive unlinked"
                }
            )
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
