package com.paperflight.app

import com.paperflight.app.domain.BattleType
import com.paperflight.app.domain.CompetitionEngine
import com.paperflight.app.domain.FocusGroup
import com.paperflight.app.domain.SharedDailyMemberSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompetitionAndIsolationTest {
    private val groupA = FocusGroup(
        groupId = "grp_a",
        name = "Group A",
        rocketColorHex = 0xFFC4573AL,
        ownerUserId = "u_me",
        inviteCode = "PF-AAAA",
        memberIds = setOf("u_me", "u_alice", "u_bob"),
        createdAtMs = 0L
    )

    @Test
    fun enforcesStrictGroupMembershipAndNoCrossGroupLeakage() {
        val summaries = listOf(
            SharedDailyMemberSummary("grp_a", "u_me", "Me", 0xFF000000L, "2026-11-25", 50, 2, 3, null, true),
            SharedDailyMemberSummary("grp_a", "u_alice", "Alice", 0xFF000000L, "2026-11-25", 70, 2, 5, 20, true),
            // Intruder in Group B or non-member with grp_a tag must never appear
            SharedDailyMemberSummary("grp_b", "u_intruder_b", "Intruder B", 0xFF000000L, "2026-11-25", 999, 9, 9, 0, true),
            SharedDailyMemberSummary("grp_a", "u_non_member", "Non Member", 0xFF000000L, "2026-11-25", 999, 9, 9, 0, true)
        )

        val result = CompetitionEngine.buildLeaderboard(
            group = groupA,
            battleType = BattleType.FOCUS_BATTLE,
            dateIso = "2026-11-25",
            summaries = summaries,
            currentUserId = "u_me"
        )

        val ids = result.entries.map { it.userId }.toSet()
        assertEquals(setOf("u_me", "u_alice"), ids)
        assertFalse("u_intruder_b" in ids)
        assertFalse("u_non_member" in ids)
        assertEquals(2, result.userRank)
    }

    @Test
    fun handlesTiesFairlyWithStandardCompetitionRanking() {
        val summaries = listOf(
            SharedDailyMemberSummary("grp_a", "u_me", "Me", 0xFF000000L, "2026-11-25", 60, 2, 3, 25, true),
            SharedDailyMemberSummary("grp_a", "u_alice", "Alice", 0xFF000000L, "2026-11-25", 60, 2, 5, 25, true),
            SharedDailyMemberSummary("grp_a", "u_bob", "Bob", 0xFF000000L, "2026-11-25", 30, 1, 1, 50, true)
        )

        val focusBoard = CompetitionEngine.buildLeaderboard(groupA, BattleType.FOCUS_BATTLE, "2026-11-25", summaries, "u_me")
        assertEquals(1, focusBoard.entries[0].rank)
        assertEquals(1, focusBoard.entries[1].rank)
        assertEquals(3, focusBoard.entries[2].rank)
        assertTrue(focusBoard.entries[0].isTied)
        assertFalse(focusBoard.entries[2].isTied)

        // Scroll battle: lowest wins
        val scrollBoard = CompetitionEngine.buildLeaderboard(groupA, BattleType.SCROLL_BATTLE, "2026-11-25", summaries, "u_bob")
        assertEquals(1, scrollBoard.entries[0].rank)
        assertEquals(1, scrollBoard.entries[1].rank)
        assertEquals(3, scrollBoard.entries[2].rank)
        assertEquals("u_bob", scrollBoard.entries[2].userId)
    }

    @Test
    fun unsharedMetricsStayOutOfRankedPositions() {
        val summaries = listOf(
            SharedDailyMemberSummary("grp_a", "u_me", "Me", 0xFF000000L, "2026-11-25", null, null, null, null, true),
            SharedDailyMemberSummary("grp_a", "u_alice", "Alice", 0xFF000000L, "2026-11-25", 45, 1, 2, 15, true)
        )
        val board = CompetitionEngine.buildLeaderboard(groupA, BattleType.FOCUS_BATTLE, "2026-11-25", summaries, "u_me")
        assertNull(board.userRank)
        assertEquals(1, board.totalRanked)
        assertEquals("u_alice", board.entries.first().userId)
        assertNull(board.entries.last().rank)
    }
}
