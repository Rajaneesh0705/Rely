package com.paperflight.app.data

import android.content.Context
import com.paperflight.app.domain.AvatarIcon
import com.paperflight.app.domain.BattleType
import com.paperflight.app.domain.CompetitionEngine
import com.paperflight.app.domain.FocusGroup
import com.paperflight.app.domain.GroupPrivacySettings
import com.paperflight.app.domain.LeaderboardResult
import com.paperflight.app.domain.LocalProfile
import com.paperflight.app.domain.LocalUserRawMetrics
import com.paperflight.app.domain.SharedDailyMemberSummary
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * Backend-ready repository contract for profiles, multiple focus groups, per-group privacy,
 * invitations, and daily competitions.
 *
 * A future remote backend must verify authenticated [userId] membership in [groupId]
 * before returning any group metadata, summaries, or leaderboards.
 */
interface CircleRepository {
    fun getLocalProfile(): LocalProfile
    fun updateLocalProfile(displayName: String, avatarColorHex: Long, avatarIcon: AvatarIcon): LocalProfile

    fun getGroupsForCurrentUser(): List<FocusGroup>
    fun createGroup(name: String, rocketColorHex: Long): FocusGroup
    fun joinGroupByCode(codeOrLink: String): FocusGroup?
    fun leaveGroup(groupId: String)
    fun renameGroup(groupId: String, newName: String)
    fun deleteGroup(groupId: String)

    fun getPrivacyForGroup(groupId: String): GroupPrivacySettings
    fun updatePrivacyForGroup(groupId: String, settings: GroupPrivacySettings)

    fun getLeaderboard(
        groupId: String,
        battleType: BattleType,
        dateIso: String,
        localMetrics: LocalUserRawMetrics
    ): LeaderboardResult?

    fun getAllMemberCompetitionSummaries(
        dateIso: String,
        localMetrics: LocalUserRawMetrics
    ): List<LeaderboardResult>
}

class LocalDemoCircleRepository(context: Context) : CircleRepository {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        seedDemoIfNeeded()
    }

    override fun getLocalProfile(): LocalProfile {
        val raw = prefs.getString(KEY_PROFILE, null)
        if (raw != null) {
            runCatching {
                val o = JSONObject(raw)
                return LocalProfile(
                    userId = o.getString("userId"),
                    displayName = o.getString("displayName"),
                    avatarColorHex = o.getLong("avatarColorHex"),
                    avatarIcon = AvatarIcon.valueOf(o.getString("avatarIcon"))
                )
            }
        }
        val created = LocalProfile(
            userId = "local_${UUID.randomUUID().toString().take(8)}",
            displayName = "Paper Pilot",
            avatarColorHex = 0xFFC4573AL,
            avatarIcon = AvatarIcon.ROCKET
        )
        saveProfile(created)
        return created
    }

    override fun updateLocalProfile(
        displayName: String,
        avatarColorHex: Long,
        avatarIcon: AvatarIcon
    ): LocalProfile {
        val current = getLocalProfile()
        val updated = current.copy(
            displayName = displayName.trim().ifBlank { current.displayName },
            avatarColorHex = avatarColorHex,
            avatarIcon = avatarIcon
        )
        saveProfile(updated)
        return updated
    }

    override fun getGroupsForCurrentUser(): List<FocusGroup> {
        val userId = getLocalProfile().userId
        return loadAllGroups().filter { userId in it.memberIds }
    }

    override fun createGroup(name: String, rocketColorHex: Long): FocusGroup {
        val userId = getLocalProfile().userId
        val code = "PF-${UUID.randomUUID().toString().take(4).uppercase()}"
        val created = FocusGroup(
            groupId = "grp_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Study Desk" },
            rocketColorHex = rocketColorHex,
            ownerUserId = userId,
            inviteCode = code,
            memberIds = setOf(userId),
            createdAtMs = System.currentTimeMillis()
        )
        val all = loadAllGroups() + created
        saveAllGroups(all)
        return created
    }

    override fun joinGroupByCode(codeOrLink: String): FocusGroup? {
        val normalized = codeOrLink.trim()
            .removePrefix("paperflight://join/")
            .trim()
            .uppercase()
        if (normalized.isBlank()) return null

        val userId = getLocalProfile().userId
        val all = loadAllGroups().toMutableList()
        val idx = all.indexOfFirst { it.inviteCode.equals(normalized, ignoreCase = true) }
        if (idx >= 0) {
            val existing = all[idx]
            val updated = existing.copy(memberIds = existing.memberIds + userId)
            all[idx] = updated
            saveAllGroups(all)
            return updated
        }

        // Demo-mode convenience: allow joining a sample "PF-DEMO" invite code if not already seeded
        if (normalized == "PF-DEMO") {
            val demoGroup = FocusGroup(
                groupId = "grp_demo_sprint",
                name = "Weekend Paper Sprint (Demo)",
                rocketColorHex = 0xFF2F5D8AL,
                ownerUserId = "demo_ananya",
                inviteCode = "PF-DEMO",
                memberIds = setOf("demo_ananya", userId),
                createdAtMs = System.currentTimeMillis()
            )
            saveAllGroups(all + demoGroup)
            return demoGroup
        }
        return null
    }

    override fun leaveGroup(groupId: String) {
        val userId = getLocalProfile().userId
        val updated = loadAllGroups().mapNotNull { group ->
            if (group.groupId != groupId) {
                group
            } else {
                val remaining = group.memberIds - userId
                if (remaining.isEmpty()) null else group.copy(memberIds = remaining)
            }
        }
        saveAllGroups(updated)
    }

    override fun renameGroup(groupId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        val updated = loadAllGroups().map { group ->
            if (group.groupId == groupId) group.copy(name = clean) else group
        }
        saveAllGroups(updated)
    }

    override fun deleteGroup(groupId: String) {
        val updated = loadAllGroups().filterNot { it.groupId == groupId }
        saveAllGroups(updated)
    }

    override fun getPrivacyForGroup(groupId: String): GroupPrivacySettings {
        val map = loadPrivacyMap()
        return map[groupId] ?: GroupPrivacySettings()
    }

    override fun updatePrivacyForGroup(groupId: String, settings: GroupPrivacySettings) {
        val map = loadPrivacyMap().toMutableMap()
        map[groupId] = settings
        savePrivacyMap(map)
    }

    override fun getLeaderboard(
        groupId: String,
        battleType: BattleType,
        dateIso: String,
        localMetrics: LocalUserRawMetrics
    ): LeaderboardResult? {
        val profile = getLocalProfile()
        val group = loadAllGroups().firstOrNull {
            it.groupId == groupId && profile.userId in it.memberIds
        } ?: return null

        val privacy = getPrivacyForGroup(groupId)
        val localShared = applyPrivacy(
            groupId = groupId,
            profile = profile,
            privacy = privacy,
            raw = localMetrics
        )

        val demoSummaries = loadDemoSummaries()
            .filter { it.groupId == groupId && it.userId in group.memberIds && it.dateIso == dateIso && it.userId != profile.userId }

        return CompetitionEngine.buildLeaderboard(
            group = group,
            battleType = battleType,
            dateIso = dateIso,
            summaries = demoSummaries + localShared,
            currentUserId = profile.userId
        )
    }

    override fun getAllMemberCompetitionSummaries(
        dateIso: String,
        localMetrics: LocalUserRawMetrics
    ): List<LeaderboardResult> {
        return getGroupsForCurrentUser().mapNotNull { group ->
            getLeaderboard(
                groupId = group.groupId,
                battleType = BattleType.FOCUS_BATTLE,
                dateIso = dateIso,
                localMetrics = localMetrics
            )
        }
    }

    private fun applyPrivacy(
        groupId: String,
        profile: LocalProfile,
        privacy: GroupPrivacySettings,
        raw: LocalUserRawMetrics
    ): SharedDailyMemberSummary = SharedDailyMemberSummary(
        groupId = groupId,
        userId = profile.userId,
        displayName = profile.displayName,
        avatarColorHex = profile.avatarColorHex,
        dateIso = raw.dateIso,
        focusMinutes = if (privacy.shareFocusMinutes) raw.focusMinutes else null,
        completedSessions = if (privacy.shareCompletedSessions) raw.completedSessions else null,
        streakDays = if (privacy.shareStreakLength) raw.streakDays else null,
        shortFormCount = if (privacy.shareShortFormCount) raw.shortFormCount else null,
        shortFormIsEstimated = raw.shortFormIsEstimated
    )

    private fun seedDemoIfNeeded() {
        if (prefs.getBoolean(KEY_SEEDED, false)) return
        val localUser = getLocalProfile()
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        // Two completely separate demo groups with non-overlapping fictional members
        val group1 = FocusGroup(
            groupId = "grp_monsoon_desk",
            name = "Monsoon Study Desk",
            rocketColorHex = 0xFFC4573AL,
            ownerUserId = localUser.userId,
            inviteCode = "PF-RAIN",
            memberIds = setOf(localUser.userId, "demo_aarav", "demo_meera"),
            createdAtMs = System.currentTimeMillis() - 86_400_000L
        )
        val group2 = FocusGroup(
            groupId = "grp_night_owls",
            name = "Night Owl Readers",
            rocketColorHex = 0xFF3F6E58L,
            ownerUserId = "demo_karthik",
            inviteCode = "PF-OWLS",
            memberIds = setOf(localUser.userId, "demo_karthik", "demo_divya"),
            createdAtMs = System.currentTimeMillis() - 172_800_000L
        )
        saveAllGroups(listOf(group1, group2))

        val summaries = listOf(
            // Group 1 today
            SharedDailyMemberSummary("grp_monsoon_desk", "demo_aarav", "Aarav (Demo)", 0xFF2F5D8AL, today.toString(), 65, 2, 4, 42, true),
            SharedDailyMemberSummary("grp_monsoon_desk", "demo_meera", "Meera (Demo)", 0xFF3F6E58L, today.toString(), 50, 2, 7, 28, true),
            // Group 1 yesterday
            SharedDailyMemberSummary("grp_monsoon_desk", "demo_aarav", "Aarav (Demo)", 0xFF2F5D8AL, yesterday.toString(), 90, 3, 3, 55, true),
            SharedDailyMemberSummary("grp_monsoon_desk", "demo_meera", "Meera (Demo)", 0xFF3F6E58L, yesterday.toString(), 75, 2, 6, 31, true),

            // Group 2 today (completely distinct members)
            SharedDailyMemberSummary("grp_night_owls", "demo_karthik", "Karthik (Demo)", 0xFF8C5A3CL, today.toString(), 40, 1, 2, 64, true),
            SharedDailyMemberSummary("grp_night_owls", "demo_divya", "Divya (Demo)", 0xFF5A4E7CL, today.toString(), 80, 3, 9, null, true),
            // Group 2 yesterday
            SharedDailyMemberSummary("grp_night_owls", "demo_karthik", "Karthik (Demo)", 0xFF8C5A3CL, yesterday.toString(), 55, 2, 1, 70, true),
            SharedDailyMemberSummary("grp_night_owls", "demo_divya", "Divya (Demo)", 0xFF5A4E7CL, yesterday.toString(), 60, 2, 8, null, true)
        )
        saveDemoSummaries(summaries)
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
    }

    private fun saveProfile(profile: LocalProfile) {
        val o = JSONObject().apply {
            put("userId", profile.userId)
            put("displayName", profile.displayName)
            put("avatarColorHex", profile.avatarColorHex)
            put("avatarIcon", profile.avatarIcon.name)
        }
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    private fun loadAllGroups(): List<FocusGroup> {
        val raw = prefs.getString(KEY_GROUPS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val membersArr = o.getJSONArray("memberIds")
                    val members = buildSet {
                        for (j in 0 until membersArr.length()) add(membersArr.getString(j))
                    }
                    add(
                        FocusGroup(
                            groupId = o.getString("groupId"),
                            name = o.getString("name"),
                            rocketColorHex = o.getLong("rocketColorHex"),
                            ownerUserId = o.getString("ownerUserId"),
                            inviteCode = o.getString("inviteCode"),
                            memberIds = members,
                            createdAtMs = o.getLong("createdAtMs")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAllGroups(groups: List<FocusGroup>) {
        val arr = JSONArray()
        groups.forEach { g ->
            arr.put(JSONObject().apply {
                put("groupId", g.groupId)
                put("name", g.name)
                put("rocketColorHex", g.rocketColorHex)
                put("ownerUserId", g.ownerUserId)
                put("inviteCode", g.inviteCode)
                put("memberIds", JSONArray(g.memberIds.toList()))
                put("createdAtMs", g.createdAtMs)
            })
        }
        prefs.edit().putString(KEY_GROUPS, arr.toString()).apply()
    }

    private fun loadPrivacyMap(): Map<String, GroupPrivacySettings> {
        val raw = prefs.getString(KEY_PRIVACY, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { gid ->
                    val o = obj.getJSONObject(gid)
                    put(
                        gid,
                        GroupPrivacySettings(
                            shareFocusMinutes = o.getBoolean("shareFocusMinutes"),
                            shareCompletedSessions = o.getBoolean("shareCompletedSessions"),
                            shareStreakLength = o.getBoolean("shareStreakLength"),
                            shareShortFormCount = o.getBoolean("shareShortFormCount")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun savePrivacyMap(map: Map<String, GroupPrivacySettings>) {
        val obj = JSONObject()
        map.forEach { (gid, s) ->
            obj.put(gid, JSONObject().apply {
                put("shareFocusMinutes", s.shareFocusMinutes)
                put("shareCompletedSessions", s.shareCompletedSessions)
                put("shareStreakLength", s.shareStreakLength)
                put("shareShortFormCount", s.shareShortFormCount)
            })
        }
        prefs.edit().putString(KEY_PRIVACY, obj.toString()).apply()
    }

    private fun loadDemoSummaries(): List<SharedDailyMemberSummary> {
        val raw = prefs.getString(KEY_DEMO_SUMMARIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SharedDailyMemberSummary(
                            groupId = o.getString("groupId"),
                            userId = o.getString("userId"),
                            displayName = o.getString("displayName"),
                            avatarColorHex = o.getLong("avatarColorHex"),
                            dateIso = o.getString("dateIso"),
                            focusMinutes = if (o.isNull("focusMinutes")) null else o.getInt("focusMinutes"),
                            completedSessions = if (o.isNull("completedSessions")) null else o.getInt("completedSessions"),
                            streakDays = if (o.isNull("streakDays")) null else o.getInt("streakDays"),
                            shortFormCount = if (o.isNull("shortFormCount")) null else o.getInt("shortFormCount"),
                            shortFormIsEstimated = o.getBoolean("shortFormIsEstimated")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveDemoSummaries(list: List<SharedDailyMemberSummary>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("groupId", s.groupId)
                put("userId", s.userId)
                put("displayName", s.displayName)
                put("avatarColorHex", s.avatarColorHex)
                put("dateIso", s.dateIso)
                put("focusMinutes", s.focusMinutes ?: JSONObject.NULL)
                put("completedSessions", s.completedSessions ?: JSONObject.NULL)
                put("streakDays", s.streakDays ?: JSONObject.NULL)
                put("shortFormCount", s.shortFormCount ?: JSONObject.NULL)
                put("shortFormIsEstimated", s.shortFormIsEstimated)
            })
        }
        prefs.edit().putString(KEY_DEMO_SUMMARIES, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "paperflight_circle_prefs"
        const val KEY_SEEDED = "demo_seeded_v1"
        const val KEY_PROFILE = "local_profile_json"
        const val KEY_GROUPS = "focus_groups_json"
        const val KEY_PRIVACY = "group_privacy_json"
        const val KEY_DEMO_SUMMARIES = "demo_member_summaries_json"
    }
}
