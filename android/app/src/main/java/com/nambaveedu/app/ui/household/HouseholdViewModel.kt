package com.nambaveedu.app.ui.household

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.remote.HouseholdDto
import com.nambaveedu.app.data.remote.MemberDto
import com.nambaveedu.app.data.repository.FirebasePhase2Repository
import com.nambaveedu.app.data.repository.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject

data class BackupItemUi(
    val id: String,
    val createdAt: String,
    val expenseCount: Int,
    val driveLinked: Boolean
)

data class RestorePreviewUi(
    val backupId: String,
    val expensesToRestore: Int,
    val groceriesToRestore: Int,
    val skippedDuplicates: Int
)

data class HouseholdManagementUiState(
    val syncStatus: SyncStatus = SyncStatus.DEMO_ONLY,
    val isLiveMode: Boolean = false,
    val isLoading: Boolean = false,
    val currentUid: String = "m1",
    val households: List<HouseholdDto> = emptyList(),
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
    val pendingDriveOAuthUrl: String? = null,
    val backups: List<BackupItemUi> = emptyList(),
    val restorePreview: RestorePreviewUi? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class HouseholdViewModel @Inject constructor(
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {
    private val _uiState = MutableStateFlow(HouseholdManagementUiState())
    val uiState: StateFlow<HouseholdManagementUiState> = _uiState.asStateFlow()

    fun enableLiveMode() {
        val uid = firebaseRepo?.currentUid().orEmpty()
        _uiState.value = HouseholdManagementUiState(
            syncStatus = SyncStatus.ONLINE,
            isLiveMode = true,
            isLoading = true,
            currentUid = uid,
            households = emptyList(),
            activeHousehold = HouseholdDto(id = "", name = "No Household Yet"),
            members = emptyList(),
            statusMessage = null
        )
        refreshLive()
    }

    fun enableDemoMode() {
        _uiState.value = HouseholdManagementUiState()
    }

    fun refreshLive(preferredHouseholdId: String? = null) {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val housesRes = repo.api.requestJson("GET", "/api/v1/households", tok)
            if (housesRes.isFailure) {
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = "Failed to load households: ${housesRes.exceptionOrNull()?.message}")
                }
                return@launch
            }
            val parsedHouses = parseHouseholds(housesRes.getOrNull()?.optJSONArray("data"))
            if (parsedHouses.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        households = emptyList(),
                        activeHousehold = HouseholdDto(id = "", name = "No Household Yet"),
                        members = emptyList(),
                        statusMessage = "Create or join a household below."
                    )
                }
                return@launch
            }
            val targetId = preferredHouseholdId ?: _uiState.value.activeHousehold.id.takeIf { id -> parsedHouses.any { it.id == id } }
            val selected = parsedHouses.firstOrNull { it.id == targetId } ?: parsedHouses.first()
            val membersRes = repo.api.requestJson("GET", "/api/v1/members", tok, householdId = selected.id)
            val parsedMembers = parseMembers(membersRes.getOrNull()?.optJSONArray("data"))
            val driveRes = repo.api.requestJson("GET", "/api/v1/drive/status", tok)
            val isDriveLinked = driveRes.getOrNull()?.optJSONObject("data")?.optBoolean("drive_linked", false) ?: false
            val backupsRes = repo.api.requestJson("GET", "/api/v1/backups", tok, householdId = selected.id)
            val parsedBackups = mutableListOf<BackupItemUi>()
            backupsRes.getOrNull()?.optJSONArray("data")?.let { bArr ->
                for (i in 0 until bArr.length()) {
                    val b = bArr.getJSONObject(i)
                    parsedBackups.add(
                        BackupItemUi(
                            id = b.optString("id"),
                            createdAt = b.optString("created_at").take(19),
                            expenseCount = b.optJSONObject("record_counts")?.optInt("expenses", 0) ?: 0,
                            driveLinked = b.optString("drive_json_record_id").isNotBlank()
                        )
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    households = parsedHouses,
                    activeHousehold = selected,
                    members = parsedMembers,
                    driveLinked = isDriveLinked,
                    backups = parsedBackups,
                    statusMessage = if (membersRes.isFailure) "Members error: ${membersRes.exceptionOrNull()?.message}" else null
                )
            }
        }
    }

    fun switchHousehold(householdId: String) {
        if (_uiState.value.isLiveMode) {
            refreshLive(preferredHouseholdId = householdId)
        } else {
            val found = _uiState.value.households.firstOrNull { it.id == householdId } ?: return
            _uiState.update { it.copy(activeHousehold = found, statusMessage = "Switched to ${found.name}") }
        }
    }

    fun createHousehold(name: String, address: String = "") {
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(statusMessage = "House name must be at least 2 characters.") }
            return
        }
        if (_uiState.value.isLiveMode) {
            val repo = firebaseRepo ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val body = JSONObject().apply {
                    put("name", trimmed)
                    if (address.isNotBlank()) put("address", address.trim())
                }
                val res = repo.api.postJson("/api/v1/households", tok, body)
                res.fold(
                    onSuccess = { json ->
                        val newId = json.optJSONObject("data")?.optString("id")
                        _uiState.update { it.copy(statusMessage = "Created household '$trimmed'") }
                        refreshLive(preferredHouseholdId = newId)
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Create failed: ${err.message}") } }
                )
            }
            return
        }
        createHouseholdLocalPreview(trimmed)
    }

    fun joinHousehold(inviteCode: String) {
        val code = inviteCode.trim().uppercase()
        if (code.length < 4) {
            _uiState.update { it.copy(statusMessage = "Enter a valid invite code.") }
            return
        }
        if (!_uiState.value.isLiveMode) {
            _uiState.update { it.copy(statusMessage = "Join via invite code works in Live Mode.") }
            return
        }
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val body = JSONObject().apply { put("invitation_code", code) }
            val res = repo.api.postJson("/api/v1/households/join", tok, body)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Join request submitted for code $code") }
                    refreshLive()
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Join failed: ${err.message}") } }
            )
        }
    }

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
                statusMessage = "Created household '${name.trim()}' (Demo preview)"
            )
        }
    }

    fun generateInviteCode() {
        if (_uiState.value.isLiveMode) {
            val repo = firebaseRepo ?: return
            val hid = _uiState.value.activeHousehold.id
            if (hid.isBlank()) {
                _uiState.update { it.copy(statusMessage = "Create or select a household first.") }
                return
            }
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/households/$hid/invitations", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = { json ->
                        val code = json.optJSONObject("data")?.optString("code").orEmpty()
                        _uiState.update {
                            it.copy(
                                generatedInviteCode = code.ifBlank { null },
                                statusMessage = if (code.isNotBlank()) "Invite code $code generated" else "Invite generated"
                            )
                        }
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Invite failed: ${err.message}") } }
                )
            }
            return
        }
        val code = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        _uiState.update {
            it.copy(
                generatedInviteCode = code,
                statusMessage = "Invite code $code generated (Demo preview)"
            )
        }
    }

    fun approveMember(uid: String) {
        if (_uiState.value.isLiveMode) {
            val repo = firebaseRepo ?: return
            val hid = _uiState.value.activeHousehold.id
            if (hid.isBlank()) return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/members/$uid/approve", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(statusMessage = "Approved member $uid") }
                        refreshLive(hid)
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Approve failed: ${err.message}") } }
                )
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                members = state.members.map { m -> if (m.uid == uid) m.copy(status = "ACTIVE") else m },
                statusMessage = "Approved member $uid"
            )
        }
    }

    fun removeMember(uid: String) {
        if (_uiState.value.isLiveMode) {
            val repo = firebaseRepo ?: return
            val hid = _uiState.value.activeHousehold.id
            if (hid.isBlank()) return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.requestJson("DELETE", "/api/v1/members/$uid", tok, householdId = hid)
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(statusMessage = "Removed member $uid") }
                        refreshLive(hid)
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Remove failed: ${err.message}") } }
                )
            }
            return
        }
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

    fun editHousehold(name: String) {
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(statusMessage = "House name must be at least 2 characters.") }
            return
        }
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) {
            _uiState.update { it.copy(activeHousehold = it.activeHousehold.copy(name = trimmed), statusMessage = "Updated house name") }
            return
        }
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.requestJson("PATCH", "/api/v1/households/$hid", tok, bodyJson = JSONObject().put("name", trimmed))
            res.fold(
                onSuccess = { refreshLive(hid) },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Update failed: ${err.message}") } }
            )
        }
    }

    fun leaveHousehold() {
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) return
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.postJson("/api/v1/households/$hid/leave", tok, JSONObject())
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Left household") }
                    refreshLive()
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Leave failed: ${err.message}") } }
            )
        }
    }

    fun transferOwnership(newOwnerUid: String) {
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) return
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.postJson(
                "/api/v1/households/$hid/transfer-ownership",
                tok,
                JSONObject().put("new_owner_uid", newOwnerUid)
            )
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Ownership transferred") }
                    refreshLive(hid)
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Transfer failed: ${err.message}") } }
            )
        }
    }

    fun connectGoogleDrive() {
        if (!_uiState.value.isLiveMode) {
            toggleDriveLinkDemo()
            return
        }
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.requestJson("GET", "/api/v1/drive/oauth/url", tok)
            res.fold(
                onSuccess = { json ->
                    val url = json.optJSONObject("data")?.optString("auth_url").orEmpty()
                    _uiState.update {
                        it.copy(
                            pendingDriveOAuthUrl = url.ifBlank { null },
                            statusMessage = "Complete Google Drive authorization in browser."
                        )
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Drive OAuth error: ${err.message}") } }
            )
        }
    }

    fun disconnectGoogleDrive() {
        if (!_uiState.value.isLiveMode) {
            toggleDriveLinkDemo()
            return
        }
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.requestJson("DELETE", "/api/v1/drive/oauth/unlink", tok)
            res.fold(
                onSuccess = { _uiState.update { it.copy(driveLinked = false, statusMessage = "Google Drive disconnected") } },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Disconnect failed: ${err.message}") } }
            )
        }
    }

    fun exportBackup() {
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Backup export works in Live Mode with an active household.") }
            return
        }
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.postJson("/api/v1/backups/export", tok, JSONObject().put("upload_to_drive", true), householdId = hid)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Application backup exported") }
                    refreshLive(hid)
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Backup failed: ${err.message}") } }
            )
        }
    }

    fun previewRestore(backupId: String) {
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) return
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.postJson("/api/v1/backups/$backupId/restore-preview", tok, JSONObject(), householdId = hid)
            res.fold(
                onSuccess = { json ->
                    val d = json.optJSONObject("data") ?: JSONObject()
                    _uiState.update {
                        it.copy(
                            restorePreview = RestorePreviewUi(
                                backupId = backupId,
                                expensesToRestore = d.optInt("expenses_to_restore", 0),
                                groceriesToRestore = d.optInt("groceries_to_restore", 0),
                                skippedDuplicates = d.optInt("expenses_duplicates_skipped", 0) + d.optInt("groceries_duplicates_skipped", 0)
                            )
                        )
                    }
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Preview failed: ${err.message}") } }
            )
        }
    }

    fun confirmRestore(backupId: String) {
        val hid = _uiState.value.activeHousehold.id
        if (!_uiState.value.isLiveMode || hid.isBlank()) return
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val res = repo.api.postJson("/api/v1/backups/$backupId/restore-confirm", tok, JSONObject().put("confirm", true), householdId = hid)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(restorePreview = null, statusMessage = "Backup restored safely (duplicates skipped)") }
                    refreshLive(hid)
                },
                onFailure = { err -> _uiState.update { it.copy(statusMessage = "Restore failed: ${err.message}") } }
            )
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, pendingDriveOAuthUrl = null) }
    }

    private fun parseHouseholds(arr: JSONArray?): List<HouseholdDto> {
        if (arr == null) return emptyList()
        val list = mutableListOf<HouseholdDto>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val members = o.optJSONArray("member_uids")?.let { mArr ->
                List(mArr.length()) { idx -> mArr.optString(idx) }
            } ?: emptyList()
            val admins = o.optJSONArray("admin_uids")?.let { aArr ->
                List(aArr.length()) { idx -> aArr.optString(idx) }
            } ?: emptyList()
            list.add(
                HouseholdDto(
                    id = o.optString("id"),
                    name = o.optString("name", "My Veedu"),
                    address = o.optString("address").takeIf { it.isNotBlank() },
                    member_uids = members,
                    admin_uids = admins
                )
            )
        }
        return list
    }

    private fun parseMembers(arr: JSONArray?): List<MemberDto> {
        if (arr == null) return emptyList()
        val list = mutableListOf<MemberDto>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                MemberDto(
                    uid = o.optString("uid"),
                    display_name = o.optString("display_name").ifBlank { o.optString("email", "Member") },
                    email = o.optString("email"),
                    role = o.optString("role", "MEMBER"),
                    status = o.optString("status", "ACTIVE")
                )
            )
        }
        return list
    }
}
