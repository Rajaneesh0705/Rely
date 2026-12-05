package com.rely.app.domain

import android.net.Uri
import java.net.URI
import java.net.URLDecoder
import java.security.SecureRandom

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
    val createdAtMs: Long,
    val isDemo: Boolean = false
) {
    fun inviteLink(): String = "rely://join?code=${Uri.encode(inviteCode)}"
}

object InviteCodeParser {
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789" // 32 chars = 5 bits/char
    private val secureRandom = SecureRandom()

    /**
     * Generates a 130-bit (>= 128-bit) cryptographically random invite token.
     */
    fun generateUnpredictableCode(length: Int = 26): String {
        val chars = CharArray(length) {
            ALPHABET[secureRandom.nextInt(ALPHABET.length)]
        }
        return "PF-${String(chars)}"
    }

    fun normalize(codeOrLink: String): String {
        val trimmed = codeOrLink.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("rely://join", ignoreCase = true) ||
            trimmed.startsWith("rely://join", ignoreCase = true)
        ) {
            val uri = runCatching { URI(trimmed) }.getOrNull()
            val queryCode = uri?.rawQuery
                ?.split("&")
                ?.firstNotNullOfOrNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0 && pair.substring(0, idx).equals("code", ignoreCase = true)) {
                        runCatching {
                            URLDecoder.decode(pair.substring(idx + 1), Charsets.UTF_8.name())
                        }.getOrNull()
                    } else {
                        null
                    }
                }
            if (!queryCode.isNullOrBlank()) {
                return queryCode.trim().uppercase()
            }
            val pathCode = uri?.path?.removePrefix("/")
            if (!pathCode.isNullOrBlank()) {
                return pathCode.trim().uppercase()
            }
        }
        return trimmed.uppercase()
    }

    fun isDemoCode(codeOrLink: String): Boolean {
        val normalized = normalize(codeOrLink)
        return normalized == "PF-DEMO" || normalized.endsWith("-DEMO")
    }
}

sealed class JoinGroupResult {
    data class Success(val group: FocusGroup, val alreadyMember: Boolean = false) : JoinGroupResult()
    data class InvalidCode(val message: String) : JoinGroupResult()
    data class ExpiredCode(val message: String) : JoinGroupResult()
    data class AlreadyUsedCode(val message: String) : JoinGroupResult()
    data class DemoCodeRejected(val message: String) : JoinGroupResult()
    data class NetworkUnavailable(val message: String) : JoinGroupResult()
    data class AuthFailed(val message: String) : JoinGroupResult()
    data class FirebaseNotConfigured(val message: String) : JoinGroupResult()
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
