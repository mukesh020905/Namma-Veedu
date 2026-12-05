# Test Report

## Backend Automated Tests (`python -m pytest tests/ -v`)
- **Result:** **34 passed, 0 failed, 0 skipped** in 5.55s.
- Includes Phase 2–9 suites plus `test_household_leave_transfer_ownership_drive_folders_and_backup_restore` (leave household, ownership transfer, offline-Drive backup export, duplicate export prevention, restore preview/confirm, Drive OAuth/status/folder tree/duplicate upload prevention).

## Android Unit Tests (`.\gradlew.bat assembleDebug testDebugUnitTest --offline --no-daemon`)
- Executed after final UI/ViewModel edits (see build output in final report).
