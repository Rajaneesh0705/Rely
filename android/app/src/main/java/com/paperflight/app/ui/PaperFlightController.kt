package com.paperflight.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.paperflight.app.data.AndroidUsageAnalyzer
import com.paperflight.app.data.AppLimitsStorage
import com.paperflight.app.data.CircleRepository
import com.paperflight.app.data.EmergencyPasscodeManager
import com.paperflight.app.data.LocalScheduleReminderStub
import com.paperflight.app.data.MessageTrigger
import com.paperflight.app.data.PaperFlightStorage
import com.paperflight.app.data.TeluguMessage
import com.paperflight.app.data.TeluguMessageRepository
import com.paperflight.app.data.UsagePreferencesStorage
import com.paperflight.app.domain.ActiveSessionState
import com.paperflight.app.domain.AppLimitRule
import com.paperflight.app.domain.AppLimitStatus
import com.paperflight.app.domain.AvatarIcon
import com.paperflight.app.domain.BattleType
import com.paperflight.app.domain.DailyHabitReport
import com.paperflight.app.domain.DailyUsageSnapshot
import com.paperflight.app.domain.DefaultAppLimits
import com.paperflight.app.domain.FocusEngine
import com.paperflight.app.domain.FocusGroup
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSchedule
import com.paperflight.app.domain.FocusSessionConfig
import com.paperflight.app.domain.GroupPrivacySettings
import com.paperflight.app.domain.InstalledAppInfo
import com.paperflight.app.domain.LeaderboardResult
import com.paperflight.app.domain.LocalUserRawMetrics
import com.paperflight.app.domain.MAX_APP_LIMIT_MINUTES
import com.paperflight.app.domain.MilestoneEvaluator
import com.paperflight.app.domain.OverrideRecord
import com.paperflight.app.domain.SHORT_FORM_BLOCK_THRESHOLD
import com.paperflight.app.domain.ScheduleValidationResult
import com.paperflight.app.domain.ScheduleValidator
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.ShortFormCounterState
import com.paperflight.app.domain.ShortFormTrackingMode
import com.paperflight.app.domain.StarterSchedules
import com.paperflight.app.domain.StreakCalculator
import com.paperflight.app.domain.UsageBucketCategory
import com.paperflight.app.guardrail.GuardrailMonitorService
import com.paperflight.app.widget.PaperFlightWidgetProvider
import java.time.LocalDate
import java.util.UUID

class PaperFlightController(
    private val appContext: Context,
    private val storage: PaperFlightStorage,
    private val passcodeManager: EmergencyPasscodeManager,
    private val teluguMessages: TeluguMessageRepository,
    private val limitsStorage: AppLimitsStorage,
    private val usageStorage: UsagePreferencesStorage,
    private val usageAnalyzer: AndroidUsageAnalyzer,
    private val circleRepository: CircleRepository,
    val reminderScheduler: LocalScheduleReminderStub = LocalScheduleReminderStub()
) {
    var activeSession by mutableStateOf(storage.loadActiveSession())
        private set

    var schedules by mutableStateOf(storage.loadSchedules())
        private set

    var streakSummary by mutableStateOf(
        StreakCalculator.calculate(storage.loadCompletedDates(), LocalDate.now())
    )
        private set

    var totalCompletedSessions by mutableStateOf(storage.loadTotalCompletedSessions())
        private set

    var overrideRecords by mutableStateOf(storage.loadOverrideRecords())
        private set

    var hasEmergencyPasscode by mutableStateOf(passcodeManager.hasPasscode())
        private set

    var bannerMessage by mutableStateOf<TeluguMessage?>(null)
        private set

    // Part 3: App Limits, Shorts/Reels Counter, Permissions & Usage Reports
    var appLimits by mutableStateOf(limitsStorage.loadLimits())
        private set

    var counterState by mutableStateOf(limitsStorage.loadCounterState())
        private set

    var bypassedPackagesToday by mutableStateOf(limitsStorage.loadBypassedPackagesToday())
        private set

    var monitoringEnabled by mutableStateOf(limitsStorage.isMonitoringEnabled())
        private set

    var hasUsageAccess by mutableStateOf(usageAnalyzer.hasUsageAccess())
        private set

    var hasOverlayPermission by mutableStateOf(usageAnalyzer.hasOverlayPermission())
        private set

    var usageSnapshot by mutableStateOf<DailyUsageSnapshot?>(null)
        private set

    var installedApps by mutableStateOf<List<InstalledAppInfo>>(emptyList())
        private set

    // Part 4: Local Profile, Multiple Groups, Per-Group Privacy & Daily Reports
    var localProfile by mutableStateOf(circleRepository.getLocalProfile())
        private set

    var memberGroups by mutableStateOf(circleRepository.getGroupsForCurrentUser())
        private set

    var selectedGroupId by mutableStateOf(circleRepository.getGroupsForCurrentUser().firstOrNull()?.groupId)
        private set

    init {
        reminderScheduler.syncSchedules(schedules)
        if (streakSummary.lostStreakYesterday) {
            bannerMessage = teluguMessages.pickFor(MessageTrigger.STREAK_LOST)
        }
        refreshPermissionsAndUsage()
    }

    fun dismissBanner() {
        bannerMessage = null
    }

    fun refreshPermissionsAndUsage() {
        limitsStorage.ensureCalendarReset()
        hasUsageAccess = usageAnalyzer.hasUsageAccess()
        hasOverlayPermission = usageAnalyzer.hasOverlayPermission()
        bypassedPackagesToday = limitsStorage.loadBypassedPackagesToday()
        counterState = limitsStorage.loadCounterState()

        if (hasUsageAccess) {
            val snapshot = usageAnalyzer.loadTodaySnapshot()
            usageSnapshot = snapshot
            if (snapshot != null && counterState.trackingMode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) {
                syncEstimatedCounterFromUsage(snapshot)
            }
        } else {
            usageSnapshot = null
        }
    }

    fun loadInstalledAppsIfNeeded() {
        if (installedApps.isEmpty()) {
            installedApps = usageAnalyzer.listLaunchableApps()
        }
    }

    fun limitStatuses(): List<AppLimitStatus> {
        val usedByPkg = usageSnapshot?.apps?.associate {
            it.packageName to (it.totalForegroundMs / 60_000L).toInt()
        }.orEmpty()
        return appLimits.map { rule ->
            AppLimitStatus(
                rule = rule,
                usedMinutes = usedByPkg[rule.packageName] ?: 0,
                isBypassedToday = rule.packageName in bypassedPackagesToday
            )
        }
    }

    fun upsertAppLimit(
        packageName: String,
        appName: String,
        dailyLimitMinutes: Int,
        isEnabled: Boolean
    ) {
        val clamped = dailyLimitMinutes.coerceIn(1, MAX_APP_LIMIT_MINUTES)
        val existing = appLimits.firstOrNull { it.packageName == packageName }
        val updatedRule = AppLimitRule(
            packageName = packageName,
            appName = appName,
            dailyLimitMinutes = clamped,
            isEnabled = isEnabled,
            isDefaultShortFormTarget = existing?.isDefaultShortFormTarget
                ?: (packageName == DefaultAppLimits.YOUTUBE_PACKAGE || packageName == DefaultAppLimits.INSTAGRAM_PACKAGE)
        )
        val updatedList = if (existing != null) {
            appLimits.map { if (it.packageName == packageName) updatedRule else it }
        } else {
            appLimits + updatedRule
        }
        appLimits = updatedList
        limitsStorage.saveLimits(updatedList)
    }

    fun removeAppLimit(packageName: String) {
        val updated = appLimits.filterNot { it.packageName == packageName }
        appLimits = updated
        limitsStorage.saveLimits(updated)
    }

    fun setGuardrailMonitoring(enabled: Boolean) {
        monitoringEnabled = enabled
        limitsStorage.setMonitoringEnabled(enabled)
        if (enabled && hasUsageAccess && hasOverlayPermission) {
            GuardrailMonitorService.start(appContext)
        } else {
            GuardrailMonitorService.stop(appContext)
        }
    }

    fun setShortFormTrackingMode(mode: ShortFormTrackingMode) {
        val updated = counterState.copy(trackingMode = mode)
        counterState = updated
        limitsStorage.saveCounterState(updated)
        if (mode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) {
            usageSnapshot?.let { syncEstimatedCounterFromUsage(it) }
        }
    }

    fun setYoutubeLearningMode(enabled: Boolean) {
        val updated = counterState.copy(youtubeLearningMode = enabled)
        counterState = updated
        limitsStorage.saveCounterState(updated)
    }

    fun setWholeAppFallbackAt350(enabled: Boolean) {
        val updated = counterState.copy(wholeAppFallbackAt350 = enabled)
        counterState = updated
        limitsStorage.saveCounterState(updated)
    }

    fun logManualShortFormCheckIn(shortsDelta: Int, reelsDelta: Int) {
        val next = counterState.copy(
            shortsCount = (counterState.shortsCount + shortsDelta).coerceAtLeast(0),
            reelsCount = (counterState.reelsCount + reelsDelta).coerceAtLeast(0)
        )
        applyCounterWithMilestones(next)
    }

    private fun syncEstimatedCounterFromUsage(snapshot: DailyUsageSnapshot) {
        val igMinutes = ((snapshot.apps.firstOrNull {
            it.packageName == DefaultAppLimits.INSTAGRAM_PACKAGE
        }?.totalForegroundMs ?: 0L) / 60_000L).toInt()

        val ytMinutes = if (counterState.youtubeLearningMode) {
            0
        } else {
            ((snapshot.apps.firstOrNull {
                it.packageName == DefaultAppLimits.YOUTUBE_PACKAGE
            }?.totalForegroundMs ?: 0L) / 60_000L).toInt()
        }

        val estimatedReels = (igMinutes * 2).coerceAtLeast(counterState.reelsCount)
        val estimatedShorts = (ytMinutes * 2).coerceAtLeast(counterState.shortsCount)
        if (estimatedReels != counterState.reelsCount || estimatedShorts != counterState.shortsCount) {
            applyCounterWithMilestones(
                counterState.copy(shortsCount = estimatedShorts, reelsCount = estimatedReels)
            )
        }
    }

    private fun applyCounterWithMilestones(updated: ShortFormCounterState) {
        val crossed = MilestoneEvaluator.nextCrossedMilestone(
            lastCelebrated = updated.lastCelebratedMilestone,
            combinedCount = updated.combinedCount
        )
        val finalState = if (crossed != null) {
            bannerMessage = if (crossed >= SHORT_FORM_BLOCK_THRESHOLD) {
                teluguMessages.pickFor(MessageTrigger.REEL_LIMIT_REACHED)
            } else {
                teluguMessages.pickFor(MessageTrigger.REEL_MILESTONE)
            }
            updated.copy(lastCelebratedMilestone = crossed)
        } else {
            updated
        }
        counterState = finalState
        limitsStorage.saveCounterState(finalState)
    }

    fun setCategoryOverride(packageName: String, category: UsageBucketCategory) {
        usageStorage.setCategoryOverride(packageName, category)
        refreshPermissionsAndUsage()
    }

    // --- Part 2 Focus, Override & Schedules ---

    fun startSession(config: FocusSessionConfig, nowMs: Long = System.currentTimeMillis()) {
        val started = FocusEngine.startSession(config, nowMs)
        activeSession = started
        storage.saveActiveSession(started)
        bannerMessage = teluguMessages.pickFor(MessageTrigger.SESSION_START)
        PaperFlightWidgetProvider.requestRefresh(appContext)
    }

    fun startFromSchedule(schedule: FocusSchedule, nowMs: Long = System.currentTimeMillis()) {
        startSession(
            FocusSessionConfig(
                mode = schedule.focusMode,
                focusMinutes = schedule.focusMinutes,
                breakMinutes = schedule.breakMinutes,
                maxBreaks = schedule.maxBreaks,
                selectedAppPackages = schedule.blockedPackages,
                scheduleId = schedule.id
            ),
            nowMs
        )
    }

    fun tick(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        if (current.isPaused) return

        when (current.phase) {
            SessionPhase.FOCUS -> {
                if (current.config.mode == FocusMode.TIMER) {
                    val remaining = FocusEngine.remainingFocusMs(current, nowMs) ?: return
                    if (remaining <= 0L) {
                        completeSession(nowMs)
                    }
                } else if (current.config.mode == FocusMode.POMODORO) {
                    val remaining = FocusEngine.remainingFocusMs(current, nowMs) ?: return
                    if (remaining <= 0L) {
                        if (current.breaksRemaining > 0) {
                            takeBreak(nowMs)
                        } else {
                            completeSession(nowMs)
                        }
                    }
                }
            }
            SessionPhase.BREAK -> {
                val remainingBreak = FocusEngine.remainingBreakMs(current, nowMs)
                if (remainingBreak <= 0L) {
                    returnToFocus(nowMs)
                }
            }
            else -> Unit
        }
    }

    fun togglePause(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        val updated = if (current.isPaused) {
            FocusEngine.resume(current, nowMs)
        } else {
            FocusEngine.pause(current, nowMs)
        }
        activeSession = updated
        storage.saveActiveSession(updated)
    }

    fun takeBreak(nowMs: Long = System.currentTimeMillis()): Boolean {
        val current = activeSession ?: return false
        if (!FocusEngine.canTakeBreak(current)) {
            bannerMessage = teluguMessages.pickFor(MessageTrigger.RESIST_EXTRA_BREAK)
            return false
        }
        val updated = FocusEngine.startBreak(current, nowMs)
        activeSession = updated
        storage.saveActiveSession(updated)
        return true
    }

    fun returnToFocus(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        val updated = FocusEngine.returnToFocus(current, nowMs)
        activeSession = updated
        storage.saveActiveSession(updated)
        if (updated.breaksRemaining == 0) {
            bannerMessage = teluguMessages.pickFor(MessageTrigger.RESIST_EXTRA_BREAK)
        }
    }

    fun completeSession(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        FocusEngine.complete(current, nowMs)
        activeSession = null
        storage.clearActiveSession()

        val wasCompletedToday = streakSummary.completedToday
        val focusedMinutes = (FocusEngine.currentFocusElapsedMs(current, nowMs) / 60_000L).toInt().coerceAtLeast(1)
        storage.recordCompletedSession(
            date = LocalDate.now(),
            focusedMinutes = focusedMinutes,
            breaksUsed = current.breaksUsed
        )
        streakSummary = StreakCalculator.calculate(storage.loadCompletedDates(), LocalDate.now())
        totalCompletedSessions = storage.loadTotalCompletedSessions()

        bannerMessage = if (!wasCompletedToday && streakSummary.currentStreak >= 2) {
            teluguMessages.pickFor(MessageTrigger.STREAK_KEPT)
        } else {
            teluguMessages.pickFor(MessageTrigger.SESSION_COMPLETE)
        }
        PaperFlightWidgetProvider.requestRefresh(appContext)
    }

    fun abandonSession(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        FocusEngine.abandon(current, nowMs)
        activeSession = null
        storage.clearActiveSession()
    }

    fun setEmergencyPasscode(passcode: String) {
        passcodeManager.setPasscode(passcode)
        hasEmergencyPasscode = passcodeManager.hasPasscode()
    }

    fun performEmergencyOverride(
        passcode: String,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val current = activeSession ?: return false
        if (!passcodeManager.verifyPasscode(passcode)) return false

        val focusedMinutes = (FocusEngine.currentFocusElapsedMs(current, nowMs) / 60_000L).toInt()
        val record = OverrideRecord(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            mode = current.config.mode,
            reason = reason.ifBlank { "Emergency override" },
            focusedMinutesBeforeOverride = focusedMinutes
        )
        storage.appendOverrideRecord(record)
        overrideRecords = storage.loadOverrideRecords()

        FocusEngine.override(current, nowMs)
        activeSession = null
        storage.clearActiveSession()
        bannerMessage = teluguMessages.pickFor(MessageTrigger.POST_OVERRIDE)
        return true
    }

    fun saveSchedule(candidate: FocusSchedule): ScheduleValidationResult {
        val validation = ScheduleValidator.validate(candidate, schedules)
        if (validation is ScheduleValidationResult.Invalid) return validation

        val updated = if (schedules.any { it.id == candidate.id }) {
            schedules.map { if (it.id == candidate.id) candidate else it }
        } else {
            schedules + candidate
        }
        schedules = updated
        storage.saveSchedules(updated)
        reminderScheduler.syncSchedules(updated)
        return ScheduleValidationResult.Valid
    }

    fun toggleScheduleEnabled(id: String, enabled: Boolean): ScheduleValidationResult {
        val target = schedules.firstOrNull { it.id == id } ?: return ScheduleValidationResult.Valid
        return saveSchedule(target.copy(isEnabled = enabled))
    }

    fun disableSchedules(ids: Set<String>) {
        val updated = schedules.map { if (it.id in ids) it.copy(isEnabled = false) else it }
        schedules = updated
        storage.saveSchedules(updated)
        reminderScheduler.syncSchedules(updated)
    }

    fun deleteSchedule(id: String) {
        val updated = schedules.filterNot { it.id == id }
        schedules = updated
        storage.saveSchedules(updated)
        reminderScheduler.syncSchedules(updated)
    }

    fun restoreStarterSchedules() {
        val existingIds = schedules.map { it.id }.toSet()
        val missingStarters = StarterSchedules.createDefaults().filter { it.id !in existingIds }
        if (missingStarters.isNotEmpty()) {
            val updated = schedules + missingStarters.map { it.copy(isEnabled = false) }
            schedules = updated
            storage.saveSchedules(updated)
            reminderScheduler.syncSchedules(updated)
        }
    }

    // --- Part 4: Circle, Groups, Privacy, Competitions & Daily Reports ---

    fun selectGroup(groupId: String) {
        selectedGroupId = groupId
    }

    fun updateProfile(displayName: String, avatarColorHex: Long, avatarIcon: AvatarIcon) {
        localProfile = circleRepository.updateLocalProfile(displayName, avatarColorHex, avatarIcon)
    }

    fun createGroup(name: String, rocketColorHex: Long) {
        val created = circleRepository.createGroup(name, rocketColorHex)
        memberGroups = circleRepository.getGroupsForCurrentUser()
        selectedGroupId = created.groupId
    }

    fun joinGroupByCode(codeOrLink: String): Boolean {
        val joined = circleRepository.joinGroupByCode(codeOrLink) ?: return false
        memberGroups = circleRepository.getGroupsForCurrentUser()
        selectedGroupId = joined.groupId
        return true
    }

    fun leaveGroup(groupId: String) {
        circleRepository.leaveGroup(groupId)
        memberGroups = circleRepository.getGroupsForCurrentUser()
        if (selectedGroupId == groupId) {
            selectedGroupId = memberGroups.firstOrNull()?.groupId
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        circleRepository.renameGroup(groupId, newName)
        memberGroups = circleRepository.getGroupsForCurrentUser()
    }

    fun deleteGroup(groupId: String) {
        circleRepository.deleteGroup(groupId)
        memberGroups = circleRepository.getGroupsForCurrentUser()
        if (selectedGroupId == groupId) {
            selectedGroupId = memberGroups.firstOrNull()?.groupId
        }
        PaperFlightWidgetProvider.requestRefresh(appContext)
    }

    fun removeAllDemoGroups() {
        val demoIds = setOf("grp_monsoon_desk", "grp_night_owls", "grp_demo_sprint")
        demoIds.forEach { circleRepository.leaveGroup(it) }
        memberGroups = circleRepository.getGroupsForCurrentUser()
        selectedGroupId = memberGroups.firstOrNull()?.groupId
        PaperFlightWidgetProvider.requestRefresh(appContext)
    }

    fun getPrivacyForGroup(groupId: String): GroupPrivacySettings =
        circleRepository.getPrivacyForGroup(groupId)

    fun updatePrivacyForGroup(groupId: String, settings: GroupPrivacySettings) {
        circleRepository.updatePrivacyForGroup(groupId, settings)
    }

    fun buildLocalRawMetrics(date: LocalDate = LocalDate.now()): LocalUserRawMetrics {
        val today = LocalDate.now()
        val isToday = date == today
        val focusMins = if (isToday) storage.loadTodayFocusMinutes(today) else 0
        val sessions = if (isToday) storage.loadTodayCompletedSessions(today) else 0
        val shortFormCount = if (isToday && counterState.trackingMode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) {
            counterState.combinedCount
        } else null
        return LocalUserRawMetrics(
            dateIso = date.toString(),
            focusMinutes = focusMins,
            completedSessions = sessions,
            streakDays = streakSummary.currentStreak,
            shortFormCount = shortFormCount,
            shortFormIsEstimated = true
        )
    }

    fun getLeaderboard(
        groupId: String,
        battleType: BattleType,
        date: LocalDate
    ): LeaderboardResult? = circleRepository.getLeaderboard(
        groupId = groupId,
        battleType = battleType,
        dateIso = date.toString(),
        localMetrics = buildLocalRawMetrics(date)
    )

    fun buildDailyHabitReport(): DailyHabitReport {
        val today = LocalDate.now()
        val startOfDayMs = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val overridesToday = overrideRecords.count { it.timestampMs >= startOfDayMs }
        return DailyHabitReport(
            dateIso = today.toString(),
            totalFocusMinutesToday = storage.loadTodayFocusMinutes(today),
            completedSessionsToday = storage.loadTodayCompletedSessions(today),
            breaksUsedToday = storage.loadTodayBreaksUsed(today),
            emergencyOverridesToday = overridesToday,
            streakSummary = streakSummary,
            counterState = counterState,
            scrollAnalysis = usageAnalyzer.analyzeTodayScrollSessions(today),
            groupSummaries = circleRepository.getAllMemberCompetitionSummaries(
                dateIso = today.toString(),
                localMetrics = buildLocalRawMetrics(today)
            )
        )
    }
}
