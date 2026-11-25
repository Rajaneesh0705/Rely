package com.paperflight.app.domain

enum class BattleType(val label: String, val ruleDescription: String) {
    FOCUS_BATTLE(
        label = "Focus Battle",
        ruleDescription = "Highest shared focus minutes wins today."
    ),
    SCROLL_BATTLE(
        label = "Scroll Battle",
        ruleDescription = "Lowest shared Shorts/Reels count wins today."
    )
}

enum class AvatarIcon(val label: String) {
    ROCKET("Rocket"),
    LEAF("Leaf"),
    BOOK("Book"),
    SUN("Sun")
}

data class LocalProfile(
    val userId: String,
    val displayName: String,
    val avatarColorHex: Long,
    val avatarIcon: AvatarIcon
)

data class GroupPrivacySettings(
    val shareFocusMinutes: Boolean = true,
    val shareCompletedSessions: Boolean = true,
    val shareStreakLength: Boolean = true,
    val shareShortFormCount: Boolean = false
)

data class FocusGroup(
    val groupId: String,
    val name: String,
    val rocketColorHex: Long,
    val ownerUserId: String,
    val inviteCode: String,
    val memberIds: Set<String>,
    val createdAtMs: Long
) {
    fun inviteLink(): String = "paperflight://join/$inviteCode"
}

data class SharedDailyMemberSummary(
    val groupId: String,
    val userId: String,
    val displayName: String,
    val avatarColorHex: Long,
    val dateIso: String,
    val focusMinutes: Int?,
    val completedSessions: Int?,
    val streakDays: Int?,
    val shortFormCount: Int?,
    val shortFormIsEstimated: Boolean
)

data class LocalUserRawMetrics(
    val dateIso: String,
    val focusMinutes: Int,
    val completedSessions: Int,
    val streakDays: Int,
    val shortFormCount: Int?,
    val shortFormIsEstimated: Boolean
)

data class LeaderboardEntry(
    val rank: Int?,
    val userId: String,
    val displayName: String,
    val avatarColorHex: Long,
    val primaryScoreLabel: String,
    val secondaryLabel: String,
    val isCurrentUser: Boolean,
    val isTied: Boolean
)

data class LeaderboardResult(
    val groupId: String,
    val groupName: String,
    val battleType: BattleType,
    val dateIso: String,
    val entries: List<LeaderboardEntry>,
    val userRank: Int?,
    val totalRanked: Int,
    val summaryLine: String
)
