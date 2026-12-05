package com.rely.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rely.app.data.AndroidUsageAnalyzer
import com.rely.app.data.AppLimitsStorage
import com.rely.app.data.CircleRepository
import com.rely.app.data.EmergencyPasscodeManager
import com.rely.app.data.FirebaseCircleRepository
import com.rely.app.data.LocalScheduleReminderStub
import com.rely.app.data.MessageTrigger
import com.rely.app.data.RelyStorage
import com.rely.app.data.RemoteActionResult
import com.rely.app.data.TeluguMessage
import com.rely.app.data.TeluguMessageRepository
import com.rely.app.data.UsagePreferencesStorage
import com.rely.app.domain.ActiveSessionState
import com.rely.app.domain.AppLimitRule
import com.rely.app.domain.AppLimitStatus
import com.rely.app.domain.AvatarIcon
import com.rely.app.domain.BattleType
import com.rely.app.domain.DailyHabitReport
import com.rely.app.domain.DailyUsageSnapshot
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.FocusEngine
import com.rely.app.domain.FocusGroup
import com.rely.app.domain.FocusMode
import com.rely.app.domain.FocusSchedule
import com.rely.app.domain.FocusSessionConfig
import com.rely.app.domain.FocusTimeAttribution
import com.rely.app.domain.GroupPrivacySettings
import com.rely.app.domain.InstalledAppInfo
import com.rely.app.domain.JoinGroupResult
import com.rely.app.domain.LeaderboardResult
import com.rely.app.domain.LocalUserRawMetrics
import com.rely.app.domain.MAX_APP_LIMIT_MINUTES
import com.rely.app.domain.MilestoneEvaluator
import com.rely.app.domain.OverrideRecord
import com.rely.app.domain.SHORT_FORM_BLOCK_THRESHOLD
import com.rely.app.domain.ScheduleValidationResult
import com.rely.app.domain.ScheduleValidator
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.ShortFormCounterState
import com.rely.app.domain.ShortFormTrackingMode
import com.rely.app.domain.StarterSchedules
import com.rely.app.domain.StreakCalculator
import com.rely.app.domain.UsageBucketCategory
import com.rely.app.guardrail.BiometricLockStatus
import com.rely.app.guardrail.FocusBiometricPolicyManager
import com.rely.app.guardrail.GuardrailMonitorService
import com.rely.app.guardrail.ShortFormAccessibilityService
import com.rely.app.widget.RelyWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class FocusCompletionNote(
    val badgeText: String,
    val title: String,
    val detail: String
)

class RelyController(
    private val appContext: Context,
    private val storage: RelyStorage,
    private val passcodeManager: EmergencyPasscodeManager,
    private val teluguMessages: TeluguMessageRepository,
    private val limitsStorage: AppLimitsStorage,
    private val usageStorage: UsagePreferencesStorage,
    private val usageAnalyzer: AndroidUsageAnalyzer,
    private val circleRepository: CircleRepository,
    private val firebaseCircleRepository: FirebaseCircleRepository = FirebaseCircleRepository(appContext),
    val reminderScheduler: LocalScheduleReminderStub = LocalScheduleReminderStub()
) {
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var activeSession by mutableStateOf(storage.loadActiveSession())
        private set

    var dailyGoalMinutes by mutableIntStateOf(storage.loadDailyGoalMinutes())
        private set

    var dailyFocusMsMap by mutableStateOf(storage.loadDailyFocusMsMap())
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

    private val biometricPolicy = FocusBiometricPolicyManager(appContext)

    var shortFormAutoCounterEnabled by mutableStateOf(limitsStorage.isShortFormAutoCounterEnabled())
        private set

    var floatingCounterEnabled by mutableStateOf(limitsStorage.isFloatingCounterEnabled())
        private set

    var shortFormSignalReliable by mutableStateOf(limitsStorage.isShortFormSignalReliable())
        private set

    var shortFormNotificationEnabled by mutableStateOf(limitsStorage.isShortFormNotificationEnabled())
        private set

    var essentialPackages by mutableStateOf(limitsStorage.loadEssentialPackages())
        private set

    var isDeviceAdminActive by mutableStateOf(biometricPolicy.isAdminActive())
        private set

    var bankingModeEnabled by mutableStateOf(limitsStorage.isBankingModeEnabled())
        private set

    var hasCompletedOnboarding by mutableStateOf(limitsStorage.hasCompletedOnboarding())
        private set

    var focusLaunchTrigger by mutableStateOf(0)
        private set

    var celebrateTrigger by mutableStateOf(0)
        private set

    var biometricLockEnabled by mutableStateOf(biometricPolicy.isFeatureEnabledByUser())
        private set

    var biometricLockStatus by mutableStateOf(
        biometricPolicy.currentStatus(
            activeSession != null && activeSession?.phase == SessionPhase.FOCUS && activeSession?.isPaused == false
        )
    )
        private set

    var visibleFocusNote by mutableStateOf<FocusCompletionNote?>(null)
        private set

    private var lastFocus50MinMilestone = 0
    private val queuedFocusNotes = ArrayDeque<FocusCompletionNote>()

    var hasUsageAccess by mutableStateOf(usageAnalyzer.hasUsageAccess())
        private set

    var hasOverlayPermission by mutableStateOf(usageAnalyzer.hasOverlayPermission())
        private set

    var hasAccessibilityCounter by mutableStateOf(ShortFormAccessibilityService.isEnabled(appContext))
        private set

    var usageSnapshot by mutableStateOf<DailyUsageSnapshot?>(null)
        private set

    var installedApps by mutableStateOf<List<InstalledAppInfo>>(emptyList())
        private set

    // Part 4 & Part 1 (New): Remote Firebase Groups + Clearly Separated Local Demo Groups
    val isFirebaseConfigured: Boolean
        get() = firebaseCircleRepository.isFirebaseConfigured()

    var localProfile by mutableStateOf(
        if (firebaseCircleRepository.isFirebaseConfigured()) {
            firebaseCircleRepository.getCachedProfile()
        } else {
            circleRepository.getLocalProfile()
        }
    )
        private set

    var remoteGroups by mutableStateOf(firebaseCircleRepository.getCachedRemoteGroups())
        private set

    var memberGroups by mutableStateOf(circleRepository.getGroupsForCurrentUser())
        private set

    var selectedGroupId by mutableStateOf(
        firebaseCircleRepository.getCachedRemoteGroups().firstOrNull()?.groupId
            ?: circleRepository.getGroupsForCurrentUser().firstOrNull()?.groupId
    )
        private set

    var isCircleBusy by mutableStateOf(false)
        private set

    var circleStatusMessage by mutableStateOf<String?>(null)
        private set

    var joinGroupResult by mutableStateOf<JoinGroupResult?>(null)
        private set

    var remoteLeaderboards by mutableStateOf<Map<String, LeaderboardResult>>(emptyMap())
        private set

    init {
        reminderScheduler.syncSchedules(schedules)
        if (streakSummary.lostStreakYesterday) {
            bannerMessage = teluguMessages.pickFor(MessageTrigger.STREAK_LOST)
        }
        refreshPermissionsAndUsage()
        if (isFirebaseConfigured) {
            refreshRemoteGroups()
        }
    }

    fun dismissBanner() {
        bannerMessage = null
    }

    fun refreshPermissionsAndUsage() {
        limitsStorage.ensureCalendarReset()
        hasUsageAccess = usageAnalyzer.hasUsageAccess()
        hasOverlayPermission = usageAnalyzer.hasOverlayPermission()
        hasAccessibilityCounter = ShortFormAccessibilityService.isEnabled(appContext)
        bypassedPackagesToday = limitsStorage.loadBypassedPackagesToday()
        counterState = limitsStorage.loadCounterState()

        monitoringEnabled = limitsStorage.isMonitoringEnabled()
        floatingCounterEnabled = limitsStorage.isFloatingCounterEnabled()
        shortFormAutoCounterEnabled = limitsStorage.isShortFormAutoCounterEnabled()
        shortFormSignalReliable = limitsStorage.isShortFormSignalReliable()
        shortFormNotificationEnabled = limitsStorage.isShortFormNotificationEnabled()
        bankingModeEnabled = limitsStorage.isBankingModeEnabled()
        if (bankingModeEnabled) {
            if (hasAccessibilityCounter) {
                ShortFormAccessibilityService.pauseAndDisable(appContext)
                hasAccessibilityCounter = ShortFormAccessibilityService.isEnabled(appContext)
            }
            if (floatingCounterEnabled) {
                floatingCounterEnabled = false
                limitsStorage.setFloatingCounterEnabled(false)
            }
            GuardrailMonitorService.removeOverlays(appContext)
        }
        essentialPackages = limitsStorage.loadEssentialPackages()
        isDeviceAdminActive = biometricPolicy.isAdminActive()
        val isFocusRunning = activeSession != null && activeSession?.phase == SessionPhase.FOCUS && activeSession?.isPaused == false
        biometricLockEnabled = biometricPolicy.isFeatureEnabledByUser()
        biometricLockStatus = biometricPolicy.currentStatus(isFocusRunning)

        if (hasUsageAccess) {
            val snapshot = usageAnalyzer.loadTodaySnapshot()
            usageSnapshot = snapshot
        } else {
            usageSnapshot = null
        }
        syncMonitorServiceState()
    }

    fun loadInstalledAppsIfNeeded() {
        if (installedApps.isEmpty()) {
            installedApps = usageAnalyzer.listLaunchableApps()
            essentialPackages = limitsStorage.syncAutoSuggestedEssentials(installedApps)
        }
    }

    fun limitStatuses(): List<AppLimitStatus> {
        val usedByPkg = usageSnapshot?.apps?.associate {
            it.packageName to (it.totalForegroundMs / 60_000L).toInt()
        }.orEmpty()
        val breakStates = limitsStorage.loadBreakStatesToday()
        return appLimits.map { rule ->
            val bs = breakStates[rule.packageName]
            AppLimitStatus(
                rule = rule,
                usedMinutes = usedByPkg[rule.packageName] ?: 0,
                isBypassedToday = rule.packageName in bypassedPackagesToday,
                breaksUsedToday = bs?.breaksUsedToday ?: 0,
                activeBreakUntilMs = bs?.activeBreakUntilMs ?: 0L
            )
        }
    }

    fun upsertAppLimit(
        packageName: String,
        appName: String,
        dailyLimitMinutes: Int,
        isEnabled: Boolean,
        breakDurationMinutes: Int? = null,
        maxBreaksPerDay: Int? = null
    ) {
        val clamped = dailyLimitMinutes.coerceIn(1, MAX_APP_LIMIT_MINUTES)
        val existing = appLimits.firstOrNull { it.packageName == packageName }
        val updatedRule = AppLimitRule(
            packageName = packageName,
            appName = appName,
            dailyLimitMinutes = clamped,
            isEnabled = isEnabled,
            isDefaultShortFormTarget = existing?.isDefaultShortFormTarget
                ?: (packageName == DefaultAppLimits.YOUTUBE_PACKAGE || packageName == DefaultAppLimits.INSTAGRAM_PACKAGE),
            breakDurationMinutes = (breakDurationMinutes ?: existing?.breakDurationMinutes ?: 5).coerceIn(1, 30),
            maxBreaksPerDay = (maxBreaksPerDay ?: existing?.maxBreaksPerDay ?: 2).coerceIn(0, 10)
        )
        val updatedList = if (existing != null) {
            appLimits.map { if (it.packageName == packageName) updatedRule else it }
        } else {
            appLimits + updatedRule
        }
        appLimits = updatedList
        limitsStorage.saveLimits(updatedList)
        if (isEnabled && !monitoringEnabled) {
            monitoringEnabled = true
            limitsStorage.setMonitoringEnabled(true)
        }
        syncMonitorServiceState()
    }

    fun removeAppLimit(packageName: String) {
        val updated = appLimits.filterNot { it.packageName == packageName }
        appLimits = updated
        limitsStorage.saveLimits(updated)
    }

    fun restoreAppLimit(rule: AppLimitRule) {
        if (appLimits.any { it.packageName == rule.packageName }) return
        val updated = appLimits + rule
        appLimits = updated
        limitsStorage.saveLimits(updated)
    }

    fun completeOnboarding() {
        hasCompletedOnboarding = true
        limitsStorage.setOnboardingCompleted(true)
    }

    fun reopenOnboarding() {
        hasCompletedOnboarding = false
        limitsStorage.setOnboardingCompleted(false)
    }

    fun setGuardrailMonitoring(enabled: Boolean) {
        monitoringEnabled = enabled
        limitsStorage.setMonitoringEnabled(enabled)
        syncMonitorServiceState()
    }

    fun toggleFloatingCounter(enabled: Boolean) {
        if (enabled && (bankingModeEnabled || !hasUsageAccess || !hasOverlayPermission)) {
            floatingCounterEnabled = false
            limitsStorage.setFloatingCounterEnabled(false)
            GuardrailMonitorService.removeOverlays(appContext)
            return
        }
        floatingCounterEnabled = enabled
        limitsStorage.setFloatingCounterEnabled(enabled)
        if (!enabled) {
            GuardrailMonitorService.removeOverlays(appContext)
        }
        syncMonitorServiceState()
    }

    fun toggleShortFormNotification(enabled: Boolean) {
        shortFormNotificationEnabled = enabled
        limitsStorage.setShortFormNotificationEnabled(enabled)
        if (enabled && hasAccessibilityCounter) {
            ShortFormAccessibilityService.postCounterNotification(appContext, counterState.combinedCount)
        } else {
            ShortFormAccessibilityService.cancelCounterNotification(appContext)
        }
    }

    fun setBiometricLockDuringFocus(enabled: Boolean) {
        val isFocusRunning = activeSession != null && activeSession?.phase == SessionPhase.FOCUS && activeSession?.isPaused == false
        if (enabled) {
            biometricPolicy.setFeatureEnabledByUser(true)
        } else {
            biometricPolicy.disableFeatureAndRemoveAdmin()
        }
        isDeviceAdminActive = biometricPolicy.isAdminActive()
        biometricLockEnabled = biometricPolicy.isFeatureEnabledByUser()
        biometricLockStatus = biometricPolicy.currentStatus(isFocusRunning)
        syncMonitorServiceState()
    }

    fun toggleShortFormAutoCounter(enabled: Boolean) {
        shortFormAutoCounterEnabled = enabled
        limitsStorage.setShortFormAutoCounterEnabled(enabled)
        if (!enabled) {
            ShortFormAccessibilityService.pauseAndDisable(appContext)
            hasAccessibilityCounter = ShortFormAccessibilityService.isEnabled(appContext)
        }
    }

    fun pauseAccessibilityCounter(): Boolean {
        val disabled = ShortFormAccessibilityService.pauseAndDisable(appContext)
        shortFormAutoCounterEnabled = false
        limitsStorage.setShortFormAutoCounterEnabled(false)
        hasAccessibilityCounter = ShortFormAccessibilityService.isEnabled(appContext)
        return disabled
    }

    fun setBankingMode(enabled: Boolean) {
        bankingModeEnabled = enabled
        limitsStorage.setBankingModeEnabled(enabled)
        if (enabled) {
            floatingCounterEnabled = false
            limitsStorage.setFloatingCounterEnabled(false)
            pauseAccessibilityCounter()
            GuardrailMonitorService.removeOverlays(appContext)
            syncMonitorServiceState()
        } else {
            refreshPermissionsAndUsage()
        }
    }

    fun enableBankingMode() = setBankingMode(true)

    fun addEssentialPackage(packageName: String) {
        limitsStorage.addEssentialPackage(packageName)
        essentialPackages = limitsStorage.loadEssentialPackages()
    }

    fun removeEssentialPackage(packageName: String) {
        limitsStorage.removeEssentialPackage(packageName)
        essentialPackages = limitsStorage.loadEssentialPackages()
    }

    fun buildActivateDeviceAdminIntent(): android.content.Intent =
        biometricPolicy.buildActivateAdminIntent()

    fun buildDeviceAdminSettingsIntent(): android.content.Intent =
        biometricPolicy.buildDeviceAdminSettingsIntent()

    private fun syncMonitorServiceState() {
        val hasActiveFocus = activeSession != null
        val shouldRunForStrongAuth = hasActiveFocus && biometricPolicy.isFeatureEnabledByUser() &&
            biometricPolicy.isAdminActive() && biometricPolicy.isDeviceSecure()
        val shouldRunForFloatingCounter = !bankingModeEnabled &&
            floatingCounterEnabled &&
            hasUsageAccess &&
            hasOverlayPermission &&
            hasAccessibilityCounter
        val shouldRunForGuardrails = (monitoringEnabled || counterState.wholeAppFallbackAt350 || hasActiveFocus) &&
            hasUsageAccess
        val shouldRun = shouldRunForStrongAuth || shouldRunForFloatingCounter || shouldRunForGuardrails
        if (shouldRun) {
            GuardrailMonitorService.start(appContext)
        } else {
            GuardrailMonitorService.stop(appContext)
        }
    }

    fun performAppLimitOverride(packageName: String, passcode: String, reason: String): Boolean {
        if (!passcodeManager.verifyPasscode(passcode)) return false
        limitsStorage.markPackageBypassedToday(packageName)
        bypassedPackagesToday = limitsStorage.loadBypassedPackagesToday()
        storage.appendOverrideRecord(
            OverrideRecord(
                id = UUID.randomUUID().toString(),
                timestampMs = System.currentTimeMillis(),
                mode = FocusMode.TIMER,
                reason = reason.ifBlank { "App limit override" },
                focusedMinutesBeforeOverride = 0
            )
        )
        overrideRecords = storage.loadOverrideRecords()
        return true
    }

    fun setShortFormTrackingMode(mode: ShortFormTrackingMode) {
        val updated = counterState.copy(trackingMode = mode)
        counterState = updated
        limitsStorage.saveCounterState(updated)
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
        syncMonitorServiceState()
    }

    fun logManualShortFormCheckIn(shortsDelta: Int, reelsDelta: Int) {
        val next = counterState.copy(
            shortsCount = (counterState.shortsCount + shortsDelta).coerceAtLeast(0),
            reelsCount = (counterState.reelsCount + reelsDelta).coerceAtLeast(0)
        )
        applyCounterWithMilestones(next)
        syncMonitorServiceState()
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
        lastFocus50MinMilestone = 0
        queuedFocusNotes.clear()
        visibleFocusNote = null
        biometricLockStatus = biometricPolicy.currentStatus(true)
        syncMonitorServiceState()
        focusLaunchTrigger += 1
        bannerMessage = teluguMessages.pickFor(MessageTrigger.SESSION_START)
        RelyWidgetProvider.requestRefresh(appContext)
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
                val focusedMinutes = (FocusEngine.currentFocusElapsedMs(current, nowMs) / 60_000L).toInt()
                if (focusedMinutes >= lastFocus50MinMilestone + 50) {
                    lastFocus50MinMilestone += 50
                    queuedFocusNotes.addLast(
                        FocusCompletionNote(
                            badgeText = "${lastFocus50MinMilestone}m focus",
                            title = "${lastFocus50MinMilestone} minutes focused",
                            detail = "Steady progress. Keep going when you're ready."
                        )
                    )
                }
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
        biometricLockStatus = biometricPolicy.currentStatus(!updated.isPaused && updated.phase == SessionPhase.FOCUS)
        syncMonitorServiceState()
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
        biometricLockStatus = biometricPolicy.currentStatus(false)
        if (queuedFocusNotes.isNotEmpty()) {
            visibleFocusNote = queuedFocusNotes.removeFirst()
        }
        return true
    }

    fun returnToFocus(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        val updated = FocusEngine.returnToFocus(current, nowMs)
        activeSession = updated
        storage.saveActiveSession(updated)
        biometricLockStatus = biometricPolicy.currentStatus(true)
        if (updated.breaksRemaining == 0) {
            bannerMessage = teluguMessages.pickFor(MessageTrigger.RESIST_EXTRA_BREAK)
        }
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        if (minutes <= 0) return
        val clamped = minutes.coerceIn(1, 24 * 60)
        dailyGoalMinutes = clamped
        storage.saveDailyGoalMinutes(clamped)
    }

    fun todayFocusedMs(nowMs: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val persisted = dailyFocusMsMap[today] ?: 0L
        val live = FocusTimeAttribution.activeSessionFocusMsForDate(activeSession, today, nowMs, zone)
        return persisted + live
    }

    fun weeklyFocusProgress(nowMs: Long = System.currentTimeMillis()): List<Pair<LocalDate, Long>> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        return (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val persisted = dailyFocusMsMap[day] ?: 0L
            val live = FocusTimeAttribution.activeSessionFocusMsForDate(activeSession, day, nowMs, zone)
            day to (persisted + live)
        }
    }

    fun completeSession(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        val completed = FocusEngine.complete(current, nowMs)
        activeSession = null
        storage.clearActiveSession()
        biometricLockStatus = biometricPolicy.currentStatus(false)
        syncMonitorServiceState()

        val wasCompletedToday = streakSummary.completedToday
        storage.recordCompletedFocusIntervals(
            intervals = completed.completedFocusIntervals,
            breaksUsed = completed.breaksUsed,
            zoneId = ZoneId.systemDefault()
        )
        dailyFocusMsMap = storage.loadDailyFocusMsMap()
        streakSummary = StreakCalculator.calculate(storage.loadCompletedDates(), LocalDate.now())
        totalCompletedSessions = storage.loadTotalCompletedSessions()

        val focusedMinutes = (FocusEngine.currentFocusElapsedMs(completed, nowMs) / 60_000L).toInt().coerceAtLeast(1)
        val rewardMsg = if (!wasCompletedToday && streakSummary.currentStreak >= 2) {
            teluguMessages.pickFor(MessageTrigger.STREAK_KEPT)
        } else {
            teluguMessages.pickFor(MessageTrigger.SESSION_COMPLETE)
        }
        bannerMessage = rewardMsg
        visibleFocusNote = queuedFocusNotes.removeFirstOrNull()
            ?: FocusCompletionNote(
                badgeText = "${focusedMinutes}m completed",
                title = "Focus session complete",
                detail = "${focusedMinutes}m added to today's goal. Streak: ${streakSummary.currentStreak}d."
            )
        celebrateTrigger += 1
        RelyWidgetProvider.requestRefresh(appContext)
    }

    fun dismissFocusNote() {
        visibleFocusNote = queuedFocusNotes.removeFirstOrNull()
    }

    fun abandonSession(nowMs: Long = System.currentTimeMillis()) {
        val current = activeSession ?: return
        FocusEngine.abandon(current, nowMs)
        activeSession = null
        storage.clearActiveSession()
        biometricLockStatus = biometricPolicy.currentStatus(false)
        syncMonitorServiceState()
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
        biometricLockStatus = biometricPolicy.currentStatus(false)
        syncMonitorServiceState()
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

    // --- Part 4 & Remote Firebase Groups ---

    fun clearCircleStatus() {
        circleStatusMessage = null
        joinGroupResult = null
    }

    fun selectGroup(groupId: String) {
        selectedGroupId = groupId
    }

    fun refreshRemoteGroups() {
        if (!isFirebaseConfigured) return
        controllerScope.launch {
            isCircleBusy = true
            when (val res = firebaseCircleRepository.refreshGroups()) {
                is RemoteActionResult.Ok -> {
                    remoteGroups = res.value
                    localProfile = firebaseCircleRepository.getCachedProfile()
                    if (selectedGroupId == null || (remoteGroups.none { it.groupId == selectedGroupId } && memberGroups.none { it.groupId == selectedGroupId })) {
                        selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
                    }
                    circleStatusMessage = null
                }
                is RemoteActionResult.Error -> {
                    circleStatusMessage = res.message
                }
            }
            isCircleBusy = false
        }
    }

    fun updateProfile(displayName: String, avatarColorHex: Long, avatarIcon: AvatarIcon) {
        if (isFirebaseConfigured) {
            controllerScope.launch {
                when (val res = firebaseCircleRepository.updateProfile(displayName, avatarColorHex, avatarIcon)) {
                    is RemoteActionResult.Ok -> localProfile = res.value
                    is RemoteActionResult.Error -> circleStatusMessage = res.message
                }
            }
        } else {
            localProfile = circleRepository.updateLocalProfile(displayName, avatarColorHex, avatarIcon)
        }
    }

    fun createRemoteGroup(name: String, rocketColorHex: Long) {
        if (!isFirebaseConfigured) {
            circleStatusMessage = "Firebase is not configured yet. Add google-services.json and deploy rules/functions (see firebase/README.md) to create cross-phone groups."
            return
        }
        controllerScope.launch {
            isCircleBusy = true
            when (val res = firebaseCircleRepository.createGroup(name, rocketColorHex)) {
                is RemoteActionResult.Ok -> {
                    remoteGroups = (remoteGroups.filterNot { it.groupId == res.value.groupId } + res.value)
                        .sortedByDescending { it.createdAtMs }
                    selectedGroupId = res.value.groupId
                    circleStatusMessage = null
                    RelyWidgetProvider.requestRefresh(appContext)
                }
                is RemoteActionResult.Error -> {
                    circleStatusMessage = res.message
                }
            }
            isCircleBusy = false
        }
    }

    fun joinRemoteGroupByCode(codeOrLink: String) {
        controllerScope.launch {
            isCircleBusy = true
            val result = firebaseCircleRepository.joinGroupByCode(codeOrLink)
            joinGroupResult = result
            if (result is JoinGroupResult.Success) {
                remoteGroups = (remoteGroups.filterNot { it.groupId == result.group.groupId } + result.group)
                    .sortedByDescending { it.createdAtMs }
                selectedGroupId = result.group.groupId
                circleStatusMessage = if (result.alreadyMember) {
                    "You are already a member of ${result.group.name}."
                } else {
                    "Joined ${result.group.name}."
                }
                RelyWidgetProvider.requestRefresh(appContext)
            }
            isCircleBusy = false
        }
    }

    fun regenerateRemoteInvite(groupId: String) {
        if (!isFirebaseConfigured) return
        controllerScope.launch {
            isCircleBusy = true
            when (val res = firebaseCircleRepository.regenerateInviteCode(groupId)) {
                is RemoteActionResult.Ok -> {
                    remoteGroups = remoteGroups.map {
                        if (it.groupId == groupId) it.copy(inviteCode = res.value) else it
                    }
                    circleStatusMessage = "Generated new invite code"
                }
                is RemoteActionResult.Error -> circleStatusMessage = res.message
            }
            isCircleBusy = false
        }
    }

    fun revokeRemoteInvite(groupId: String) {
        if (!isFirebaseConfigured) return
        controllerScope.launch {
            isCircleBusy = true
            when (val res = firebaseCircleRepository.revokeInviteCode(groupId)) {
                is RemoteActionResult.Ok -> {
                    remoteGroups = remoteGroups.map {
                        if (it.groupId == groupId) it.copy(inviteCode = "") else it
                    }
                    circleStatusMessage = "Invite revoked"
                }
                is RemoteActionResult.Error -> circleStatusMessage = res.message
            }
            isCircleBusy = false
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        val isRemote = remoteGroups.any { it.groupId == groupId }
        if (isRemote) {
            controllerScope.launch {
                when (val res = firebaseCircleRepository.renameGroup(groupId, newName)) {
                    is RemoteActionResult.Ok -> {
                        remoteGroups = remoteGroups.map { if (it.groupId == groupId) it.copy(name = newName.trim()) else it }
                    }
                    is RemoteActionResult.Error -> circleStatusMessage = res.message
                }
            }
        } else {
            circleRepository.renameGroup(groupId, newName)
            memberGroups = circleRepository.getGroupsForCurrentUser()
        }
    }

    fun leaveGroup(groupId: String) {
        val isRemote = remoteGroups.any { it.groupId == groupId }
        if (isRemote) {
            controllerScope.launch {
                when (val res = firebaseCircleRepository.leaveGroup(groupId)) {
                    is RemoteActionResult.Ok -> {
                        remoteGroups = remoteGroups.filterNot { it.groupId == groupId }
                        if (selectedGroupId == groupId) {
                            selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
                        }
                    }
                    is RemoteActionResult.Error -> circleStatusMessage = res.message
                }
            }
        } else {
            circleRepository.leaveGroup(groupId)
            memberGroups = circleRepository.getGroupsForCurrentUser()
            if (selectedGroupId == groupId) {
                selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
            }
        }
    }

    fun deleteGroup(groupId: String) {
        val isRemote = remoteGroups.any { it.groupId == groupId }
        if (isRemote) {
            controllerScope.launch {
                when (val res = firebaseCircleRepository.deleteGroup(groupId)) {
                    is RemoteActionResult.Ok -> {
                        remoteGroups = remoteGroups.filterNot { it.groupId == groupId }
                        if (selectedGroupId == groupId) {
                            selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
                        }
                        RelyWidgetProvider.requestRefresh(appContext)
                    }
                    is RemoteActionResult.Error -> circleStatusMessage = res.message
                }
            }
        } else {
            circleRepository.deleteGroup(groupId)
            memberGroups = circleRepository.getGroupsForCurrentUser()
            if (selectedGroupId == groupId) {
                selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
            }
            RelyWidgetProvider.requestRefresh(appContext)
        }
    }

    fun createGroup(name: String, rocketColorHex: Long) {
        createRemoteGroup(name, rocketColorHex)
    }

    fun removeAllDemoGroups() {
        val demoIds = setOf("grp_monsoon_desk", "grp_night_owls", "grp_demo_sprint")
        demoIds.forEach { circleRepository.leaveGroup(it) }
        memberGroups = circleRepository.getGroupsForCurrentUser()
        if (selectedGroupId in demoIds) {
            selectedGroupId = remoteGroups.firstOrNull()?.groupId ?: memberGroups.firstOrNull()?.groupId
        }
        RelyWidgetProvider.requestRefresh(appContext)
    }

    fun getPrivacyForGroup(groupId: String): GroupPrivacySettings =
        if (remoteGroups.any { it.groupId == groupId }) {
            firebaseCircleRepository.getPrivacyForGroup(groupId)
        } else {
            circleRepository.getPrivacyForGroup(groupId)
        }

    fun updatePrivacyForGroup(groupId: String, settings: GroupPrivacySettings) {
        if (remoteGroups.any { it.groupId == groupId }) {
            firebaseCircleRepository.updatePrivacyForGroup(groupId, settings)
            val group = remoteGroups.firstOrNull { it.groupId == groupId } ?: return
            refreshRemoteLeaderboard(group, BattleType.FOCUS_BATTLE, LocalDate.now())
        } else {
            circleRepository.updatePrivacyForGroup(groupId, settings)
        }
    }

    fun refreshRemoteLeaderboard(group: FocusGroup, battleType: BattleType, date: LocalDate) {
        if (group.isDemo || !isFirebaseConfigured) return
        controllerScope.launch {
            val res = firebaseCircleRepository.syncAndFetchLeaderboard(
                group = group,
                battleType = battleType,
                dateIso = date.toString(),
                localMetrics = buildLocalRawMetrics(date)
            )
            if (res is RemoteActionResult.Ok) {
                remoteLeaderboards = remoteLeaderboards + ("${group.groupId}_${battleType.name}_${date}" to res.value)
            }
        }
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
    ): LeaderboardResult? {
        val remoteGroup = remoteGroups.firstOrNull { it.groupId == groupId }
        if (remoteGroup != null) {
            return remoteLeaderboards["${groupId}_${battleType.name}_${date}"]
        }
        return circleRepository.getLeaderboard(
            groupId = groupId,
            battleType = battleType,
            dateIso = date.toString(),
            localMetrics = buildLocalRawMetrics(date)
        )
    }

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
