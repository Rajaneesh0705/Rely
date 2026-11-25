package com.paperflight.app.domain

object CompetitionEngine {

    /**
     * Builds a leaderboard strictly from [group]'s members and summaries matching [group.groupId].
     * Uses standard competition ranking (1, 1, 3) so ties are handled fairly.
     */
    fun buildLeaderboard(
        group: FocusGroup,
        battleType: BattleType,
        dateIso: String,
        summaries: List<SharedDailyMemberSummary>,
        currentUserId: String
    ): LeaderboardResult {
        // Strict isolation: only summaries for this group AND belonging to current group members
        val scoped = summaries.filter {
            it.groupId == group.groupId && it.userId in group.memberIds && it.dateIso == dateIso
        }

        val scoreOf: (SharedDailyMemberSummary) -> Int? = { s ->
            when (battleType) {
                BattleType.FOCUS_BATTLE -> s.focusMinutes
                BattleType.SCROLL_BATTLE -> s.shortFormCount
            }
        }

        val rankedSource = scoped.filter { scoreOf(it) != null }.sortedWith(
            compareBy<SharedDailyMemberSummary> {
                val score = scoreOf(it)!!
                if (battleType == BattleType.FOCUS_BATTLE) -score else score
            }.thenBy { it.displayName.lowercase() }
        )

        val unsharedSource = scoped.filter { scoreOf(it) == null }
            .sortedBy { it.displayName.lowercase() }

        val scoreCounts = rankedSource.groupingBy { scoreOf(it)!! }.eachCount()

        val rankedEntries = mutableListOf<LeaderboardEntry>()
        var lastScore: Int? = null
        var currentRank = 0

        rankedSource.forEachIndexed { index, summary ->
            val score = scoreOf(summary)!!
            if (lastScore == null || score != lastScore) {
                currentRank = index + 1
                lastScore = score
            }
            val isTied = (scoreCounts[score] ?: 0) > 1
            val primaryLabel = when (battleType) {
                BattleType.FOCUS_BATTLE -> "${score}m focus"
                BattleType.SCROLL_BATTLE -> {
                    val est = if (summary.shortFormIsEstimated) " (est.)" else ""
                    "$score reels$est"
                }
            }
            val secondaryParts = buildList {
                summary.completedSessions?.let { add("$it sessions") }
                summary.streakDays?.let { add("${it}d streak") }
            }
            rankedEntries.add(
                LeaderboardEntry(
                    rank = currentRank,
                    userId = summary.userId,
                    displayName = summary.displayName,
                    avatarColorHex = summary.avatarColorHex,
                    primaryScoreLabel = primaryLabel,
                    secondaryLabel = secondaryParts.joinToString(" • ").ifBlank { "Shared" },
                    isCurrentUser = summary.userId == currentUserId,
                    isTied = isTied
                )
            )
        }

        val unsharedEntries = unsharedSource.map { summary ->
            LeaderboardEntry(
                rank = null,
                userId = summary.userId,
                displayName = summary.displayName,
                avatarColorHex = summary.avatarColorHex,
                primaryScoreLabel = if (battleType == BattleType.SCROLL_BATTLE) "Not shared / Unavail." else "Not shared",
                secondaryLabel = "Privacy boundary respected",
                isCurrentUser = summary.userId == currentUserId,
                isTied = false
            )
        }

        val allEntries = rankedEntries + unsharedEntries
        val userEntry = rankedEntries.firstOrNull { it.isCurrentUser }
        val userRank = userEntry?.rank
        val totalRanked = rankedEntries.size

        val summaryLine = when {
            rankedEntries.isEmpty() -> "No shared ${battleType.label.lowercase()} entries for $dateIso yet."
            userRank != null -> "You are #$userRank of $totalRanked in ${group.name} (${battleType.label})."
            else -> "Your ${battleType.label.lowercase()} metric is private for ${group.name}."
        }

        return LeaderboardResult(
            groupId = group.groupId,
            groupName = group.name,
            battleType = battleType,
            dateIso = dateIso,
            entries = allEntries,
            userRank = userRank,
            totalRanked = totalRanked,
            summaryLine = summaryLine
        )
    }
}
