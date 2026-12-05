package com.rely.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.rely.app.domain.AvatarIcon
import com.rely.app.domain.BattleType
import com.rely.app.domain.CompetitionEngine
import com.rely.app.domain.FocusGroup
import com.rely.app.domain.GroupPrivacySettings
import com.rely.app.domain.InviteCodeParser
import com.rely.app.domain.JoinGroupResult
import com.rely.app.domain.LeaderboardResult
import com.rely.app.domain.LocalProfile
import com.rely.app.domain.LocalUserRawMetrics
import com.rely.app.domain.SharedDailyMemberSummary
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

object FirebaseConfigChecker {
    fun isConfigured(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isNotEmpty()) return true
        val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        if (resId == 0) return false
        return runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    }
}

sealed class RemoteActionResult<out T> {
    data class Ok<T>(val value: T) : RemoteActionResult<T>()
    data class Error(val message: String, val isNetworkError: Boolean = false) : RemoteActionResult<Nothing>()
}

/**
 * Production remote group repository backed by Firebase Anonymous Auth, Cloud Firestore,
 * and callable Cloud Functions (createGroupInvite, redeemInviteCode).
 *
 * Anonymous Firebase Auth creates a temporary installation-specific UID: it does not follow
 * a user to another phone and is lost on uninstall or app-data clear.
 *
 * Raw app-by-app usage history is NEVER uploaded; only consented daily aggregates are synced
 * per group to /groups/{groupId}/summaries/{dateIso}_{uid}.
 */
class FirebaseCircleRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isFirebaseConfigured(): Boolean = FirebaseConfigChecker.isConfigured(context)

    fun getCachedProfile(): LocalProfile {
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
            userId = "pending_anon",
            displayName = "Paper Pilot",
            avatarColorHex = 0xFF7396C8L,
            avatarIcon = AvatarIcon.ROCKET
        )
        saveCachedProfile(created)
        return created
    }

    fun getCachedRemoteGroups(): List<FocusGroup> {
        val raw = prefs.getString(KEY_CACHED_GROUPS, null) ?: return emptyList()
        return runCatching {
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
                            createdAtMs = o.getLong("createdAtMs"),
                            isDemo = false
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getPrivacyForGroup(groupId: String): GroupPrivacySettings {
        val raw = prefs.getString(KEY_PRIVACY_MAP, null) ?: return GroupPrivacySettings()
        return runCatching {
            val root = JSONObject(raw)
            if (!root.has(groupId)) return@runCatching GroupPrivacySettings()
            val o = root.getJSONObject(groupId)
            GroupPrivacySettings(
                shareFocusMinutes = o.optBoolean("shareFocusMinutes", true),
                shareCompletedSessions = o.optBoolean("shareCompletedSessions", true),
                shareStreakLength = o.optBoolean("shareStreakLength", true),
                shareShortFormCount = o.optBoolean("shareShortFormCount", false)
            )
        }.getOrDefault(GroupPrivacySettings())
    }

    fun updatePrivacyForGroup(groupId: String, settings: GroupPrivacySettings) {
        val root = runCatching {
            JSONObject(prefs.getString(KEY_PRIVACY_MAP, null) ?: "{}")
        }.getOrDefault(JSONObject())
        root.put(groupId, JSONObject().apply {
            put("shareFocusMinutes", settings.shareFocusMinutes)
            put("shareCompletedSessions", settings.shareCompletedSessions)
            put("shareStreakLength", settings.shareStreakLength)
            put("shareShortFormCount", settings.shareShortFormCount)
        })
        prefs.edit().putString(KEY_PRIVACY_MAP, root.toString()).apply()
    }

    suspend fun ensureAnonymousUid(): RemoteActionResult<String> {
        if (!isFirebaseConfigured()) {
            return RemoteActionResult.Error(
                "Firebase is not configured in this build (missing google-services.json)."
            )
        }
        return try {
            val auth = FirebaseAuth.getInstance()
            val user = auth.currentUser ?: auth.signInAnonymously().await().user
            if (user == null) {
                RemoteActionResult.Error("Anonymous sign-in returned no user.")
            } else {
                val cached = getCachedProfile()
                if (cached.userId != user.uid) {
                    saveCachedProfile(cached.copy(userId = user.uid))
                }
                RemoteActionResult.Ok(user.uid)
            }
        } catch (e: FirebaseNetworkException) {
            RemoteActionResult.Error(
                "No internet connection. Connect to sign in anonymously and sync groups.",
                isNetworkError = true
            )
        } catch (e: FirebaseAuthException) {
            RemoteActionResult.Error(
                "Firebase Anonymous Authentication failed (${e.errorCode}). Check Firebase Auth settings."
            )
        } catch (e: Exception) {
            val isNet = e is IOException || e.cause is IOException
            RemoteActionResult.Error(
                if (isNet) "Network unavailable while signing in." else "Authentication error: ${e.message ?: "Unknown error"}",
                isNetworkError = isNet
            )
        }
    }

    suspend fun updateProfile(
        displayName: String,
        avatarColorHex: Long,
        avatarIcon: AvatarIcon
    ): RemoteActionResult<LocalProfile> {
        val current = getCachedProfile()
        val updated = current.copy(
            displayName = displayName.trim().ifBlank { current.displayName },
            avatarColorHex = avatarColorHex,
            avatarIcon = avatarIcon
        )
        saveCachedProfile(updated)

        if (!isFirebaseConfigured()) {
            return RemoteActionResult.Ok(updated)
        }
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Ok(updated)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        val withUid = updated.copy(userId = uid)
        saveCachedProfile(withUid)

        return try {
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to withUid.displayName,
                        "avatarColorHex" to withUid.avatarColorHex,
                        "avatarIcon" to withUid.avatarIcon.name,
                        "updatedAtMs" to System.currentTimeMillis()
                    )
                )
                .await()
            RemoteActionResult.Ok(withUid)
        } catch (e: Exception) {
            // Local profile is still saved; remote sync will retry next time.
            RemoteActionResult.Ok(withUid)
        }
    }

    suspend fun refreshGroups(): RemoteActionResult<List<FocusGroup>> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value

        return try {
            val snap = FirebaseFirestore.getInstance()
                .collection("groups")
                .whereArrayContains("memberIds", uid)
                .get()
                .await()

            val groups = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val members = (data["memberIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                FocusGroup(
                    groupId = doc.id,
                    name = (data["name"] as? String).orEmpty().ifBlank { "Study Desk" },
                    rocketColorHex = (data["rocketColorHex"] as? Number)?.toLong() ?: 0xFFC4573AL,
                    ownerUserId = (data["ownerUserId"] as? String).orEmpty(),
                    inviteCode = (data["inviteCode"] as? String).orEmpty(),
                    memberIds = members,
                    createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: 0L,
                    isDemo = false
                )
            }.sortedByDescending { it.createdAtMs }

            saveCachedGroups(groups)
            RemoteActionResult.Ok(groups)
        } catch (e: FirebaseFirestoreException) {
            val isNet = e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            RemoteActionResult.Error(
                if (isNet) "Could not reach Firestore. Check your internet connection."
                else "Could not load groups (${e.code.name}).",
                isNetworkError = isNet
            )
        } catch (e: Exception) {
            RemoteActionResult.Error("Could not load groups: ${e.message ?: "Unknown error"}")
        }
    }

    suspend fun createGroup(name: String, rocketColorHex: Long): RemoteActionResult<FocusGroup> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        val cleanName = name.trim().ifBlank { "Study Desk" }
        val groupId = "grp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val code = InviteCodeParser.generateUnpredictableCode()
        val nowMs = System.currentTimeMillis()
        val db = FirebaseFirestore.getInstance()

        return try {
            // 1. Create the group document with the creator as owner and first member.
            db.collection("groups").document(groupId).set(
                mapOf(
                    "name" to cleanName,
                    "rocketColorHex" to rocketColorHex,
                    "ownerUserId" to uid,
                    "inviteCode" to code,
                    "memberIds" to listOf(uid),
                    "createdAtMs" to nowMs,
                    "updatedAtMs" to nowMs
                )
            ).await()

            // 2. Store the 128-bit+ invite token separately in /invites/{token}.
            db.collection("invites").document(code).set(
                mapOf(
                    "token" to code,
                    "groupId" to groupId,
                    "createdByUid" to uid,
                    "revoked" to false,
                    "createdAtMs" to nowMs
                )
            ).await()

            val created = FocusGroup(
                groupId = groupId,
                name = cleanName,
                rocketColorHex = rocketColorHex,
                ownerUserId = uid,
                inviteCode = code,
                memberIds = setOf(uid),
                createdAtMs = nowMs,
                isDemo = false
            )
            saveCachedGroups(getCachedRemoteGroups() + created)
            RemoteActionResult.Ok(created)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun regenerateInviteCode(groupId: String): RemoteActionResult<String> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        val db = FirebaseFirestore.getInstance()
        val nowMs = System.currentTimeMillis()

        return try {
            val groupRef = db.collection("groups").document(groupId)
            val groupSnap = groupRef.get().await()
            if (!groupSnap.exists()) {
                return RemoteActionResult.Error("Group not found.")
            }
            val groupName = (groupSnap.getString("name") ?: "Study Desk").ifBlank { "Study Desk" }
            val oldCode = groupSnap.getString("inviteCode").orEmpty()

            // Revoke the previous invite token if one existed
            if (oldCode.isNotBlank()) {
                runCatching {
                    db.collection("invites").document(oldCode).update(
                        mapOf("revoked" to true, "revokedAtMs" to nowMs)
                    ).await()
                }
            }

            val newCode = InviteCodeParser.generateUnpredictableCode()
            db.collection("invites").document(newCode).set(
                mapOf(
                    "token" to newCode,
                    "groupId" to groupId,
                    "createdByUid" to uid,
                    "revoked" to false,
                    "createdAtMs" to nowMs
                )
            ).await()

            groupRef.update(
                mapOf(
                    "name" to groupName,
                    "inviteCode" to newCode,
                    "updatedAtMs" to nowMs
                )
            ).await()

            val updated = getCachedRemoteGroups().map {
                if (it.groupId == groupId) it.copy(inviteCode = newCode) else it
            }
            saveCachedGroups(updated)
            RemoteActionResult.Ok(newCode)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun revokeInviteCode(groupId: String): RemoteActionResult<Unit> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val db = FirebaseFirestore.getInstance()
        val nowMs = System.currentTimeMillis()

        return try {
            val groupRef = db.collection("groups").document(groupId)
            val groupSnap = groupRef.get().await()
            val groupName = (groupSnap.getString("name") ?: "Study Desk").ifBlank { "Study Desk" }
            val oldCode = groupSnap.getString("inviteCode").orEmpty()

            if (oldCode.isNotBlank()) {
                db.collection("invites").document(oldCode).update(
                    mapOf("revoked" to true, "revokedAtMs" to nowMs)
                ).await()
            }

            groupRef.update(
                mapOf(
                    "name" to groupName,
                    "inviteCode" to "",
                    "updatedAtMs" to nowMs
                )
            ).await()

            saveCachedGroups(
                getCachedRemoteGroups().map { if (it.groupId == groupId) it.copy(inviteCode = "") else it }
            )
            RemoteActionResult.Ok(Unit)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun joinGroupByCode(codeOrLink: String): JoinGroupResult {
        if (InviteCodeParser.isDemoCode(codeOrLink)) {
            return JoinGroupResult.DemoCodeRejected(
                "PF-DEMO is a local preview code only and cannot join a real cross-phone group."
            )
        }
        val normalized = InviteCodeParser.normalize(codeOrLink)
        if (normalized.isBlank()) {
            return JoinGroupResult.InvalidCode("Enter or paste an invite code or rely://join link.")
        }
        if (!isFirebaseConfigured()) {
            return JoinGroupResult.FirebaseNotConfigured(
                "Firebase is not configured in this build yet. Add google-services.json and deploy firestore.rules (see firebase/README.md) to join groups across phones."
            )
        }

        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return if (uidResult.isNetworkError) {
                JoinGroupResult.NetworkUnavailable(uidResult.message)
            } else {
                JoinGroupResult.AuthFailed(uidResult.message)
            }
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        val db = FirebaseFirestore.getInstance()

        return try {
            // 1. Fetch the separate invite document directly.
            val inviteSnap = db.collection("invites").document(normalized).get().await()
            if (!inviteSnap.exists()) {
                return JoinGroupResult.InvalidCode("No group invite matches this code.")
            }
            if (inviteSnap.getBoolean("revoked") == true) {
                return JoinGroupResult.ExpiredCode("This invite was revoked by the group owner. Ask for a new invite.")
            }
            val groupId = inviteSnap.getString("groupId")?.takeIf { it.isNotBlank() }
                ?: return JoinGroupResult.InvalidCode("This invite is missing its group reference.")

            // 2. Check if already a member (reading group succeeds if uid is already in memberIds).
            val groupRef = db.collection("groups").document(groupId)
            val existingGroupSnap = runCatching { groupRef.get().await() }.getOrNull()
            if (existingGroupSnap != null && existingGroupSnap.exists()) {
                val existingMembers = (existingGroupSnap.get("memberIds") as? List<*>)
                    ?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                if (uid in existingMembers) {
                    val alreadyGroup = FocusGroup(
                        groupId = existingGroupSnap.id,
                        name = existingGroupSnap.getString("name").orEmpty().ifBlank { "Study Desk" },
                        rocketColorHex = existingGroupSnap.getLong("rocketColorHex") ?: 0xFF7396C8L,
                        ownerUserId = existingGroupSnap.getString("ownerUserId").orEmpty(),
                        inviteCode = existingGroupSnap.getString("inviteCode").orEmpty(),
                        memberIds = existingMembers,
                        createdAtMs = existingGroupSnap.getLong("createdAtMs") ?: System.currentTimeMillis(),
                        isDemo = false
                    )
                    saveCachedGroups((getCachedRemoteGroups().filterNot { it.groupId == alreadyGroup.groupId } + alreadyGroup).sortedByDescending { it.createdAtMs })
                    return JoinGroupResult.Success(alreadyGroup, alreadyMember = true)
                }
            }

            // 3. Add ONLY the currently signed-in uid via Firestore Rules-validated update.
            groupRef.update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "lastJoinedInviteToken" to normalized,
                    "updatedAtMs" to System.currentTimeMillis()
                )
            ).await()

            // 4. Now that uid is a member, read the private group document.
            val joinedSnap = groupRef.get().await()
            val members = (joinedSnap.get("memberIds") as? List<*>)
                ?.mapNotNull { it as? String }?.toSet() ?: setOf(uid)
            val group = FocusGroup(
                groupId = joinedSnap.id,
                name = joinedSnap.getString("name").orEmpty().ifBlank { "Study Desk" },
                rocketColorHex = joinedSnap.getLong("rocketColorHex") ?: 0xFF7396C8L,
                ownerUserId = joinedSnap.getString("ownerUserId").orEmpty(),
                inviteCode = joinedSnap.getString("inviteCode").orEmpty(),
                memberIds = members,
                createdAtMs = joinedSnap.getLong("createdAtMs") ?: System.currentTimeMillis(),
                isDemo = false
            )
            val updatedCache = (getCachedRemoteGroups().filterNot { it.groupId == group.groupId } + group)
                .sortedByDescending { it.createdAtMs }
            saveCachedGroups(updatedCache)
            JoinGroupResult.Success(group, alreadyMember = false)
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    JoinGroupResult.NetworkUnavailable(
                        "Cannot reach Firestore while offline or on a weak connection."
                    )
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    JoinGroupResult.ExpiredCode(
                        "This invite is invalid, revoked, or no longer active."
                    )
                else ->
                    JoinGroupResult.NetworkUnavailable(
                        "Could not join group (${e.code.name}). Check your connection and Firestore rules."
                    )
            }
        } catch (e: FirebaseNetworkException) {
            JoinGroupResult.NetworkUnavailable(
                "You appear to be offline. Connect to the internet to redeem an invite."
            )
        } catch (e: Exception) {
            val isNet = e is IOException || e.cause is IOException
            if (isNet) {
                JoinGroupResult.NetworkUnavailable("Network error while joining group.")
            } else {
                JoinGroupResult.AuthFailed("Could not join group: ${e.message ?: "Unknown error"}")
            }
        }
    }

    suspend fun renameGroup(groupId: String, newName: String): RemoteActionResult<Unit> {
        val clean = newName.trim()
        if (clean.isBlank()) return RemoteActionResult.Ok(Unit)
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        return try {
            FirebaseFirestore.getInstance()
                .collection("groups")
                .document(groupId)
                .update(mapOf("name" to clean, "updatedAtMs" to System.currentTimeMillis()))
                .await()
            saveCachedGroups(getCachedRemoteGroups().map { if (it.groupId == groupId) it.copy(name = clean) else it })
            RemoteActionResult.Ok(Unit)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun leaveGroup(groupId: String): RemoteActionResult<Unit> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        return try {
            FirebaseFirestore.getInstance()
                .collection("groups")
                .document(groupId)
                .update(
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "updatedAtMs" to System.currentTimeMillis()
                    )
                )
                .await()
            saveCachedGroups(getCachedRemoteGroups().filterNot { it.groupId == groupId })
            RemoteActionResult.Ok(Unit)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun deleteGroup(groupId: String): RemoteActionResult<Unit> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        return try {
            FirebaseFirestore.getInstance()
                .collection("groups")
                .document(groupId)
                .delete()
                .await()
            saveCachedGroups(getCachedRemoteGroups().filterNot { it.groupId == groupId })
            RemoteActionResult.Ok(Unit)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    suspend fun syncAndFetchLeaderboard(
        group: FocusGroup,
        battleType: BattleType,
        dateIso: String,
        localMetrics: LocalUserRawMetrics
    ): RemoteActionResult<LeaderboardResult> {
        val uidResult = ensureAnonymousUid()
        if (uidResult is RemoteActionResult.Error) {
            return RemoteActionResult.Error(uidResult.message, uidResult.isNetworkError)
        }
        val uid = (uidResult as RemoteActionResult.Ok).value
        val profile = getCachedProfile().copy(userId = uid)
        val privacy = getPrivacyForGroup(group.groupId)
        val db = FirebaseFirestore.getInstance()

        // Upload only consented aggregate fields for today; never upload raw app usage.
        val localSummary = SharedDailyMemberSummary(
            groupId = group.groupId,
            userId = uid,
            displayName = profile.displayName,
            avatarColorHex = profile.avatarColorHex,
            dateIso = dateIso,
            focusMinutes = if (privacy.shareFocusMinutes) localMetrics.focusMinutes else null,
            completedSessions = if (privacy.shareCompletedSessions) localMetrics.completedSessions else null,
            streakDays = if (privacy.shareStreakLength) localMetrics.streakDays else null,
            shortFormCount = if (privacy.shareShortFormCount) localMetrics.shortFormCount else null,
            shortFormIsEstimated = localMetrics.shortFormIsEstimated
        )

        return try {
            val summaryDocId = "${dateIso}_${uid}"
            val payload = hashMapOf<String, Any?>(
                "groupId" to group.groupId,
                "userId" to uid,
                "displayName" to profile.displayName,
                "avatarColorHex" to profile.avatarColorHex,
                "dateIso" to dateIso,
                "focusMinutes" to localSummary.focusMinutes,
                "completedSessions" to localSummary.completedSessions,
                "streakDays" to localSummary.streakDays,
                "shortFormCount" to localSummary.shortFormCount,
                "shortFormIsEstimated" to localSummary.shortFormIsEstimated,
                "updatedAtMs" to System.currentTimeMillis()
            )
            db.collection("groups").document(group.groupId)
                .collection("summaries").document(summaryDocId)
                .set(payload)
                .await()

            val snap = db.collection("groups").document(group.groupId)
                .collection("summaries")
                .whereEqualTo("dateIso", dateIso)
                .get()
                .await()

            val remoteSummaries = snap.documents.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                val memberUid = d["userId"] as? String ?: return@mapNotNull null
                if (memberUid !in group.memberIds) return@mapNotNull null
                SharedDailyMemberSummary(
                    groupId = group.groupId,
                    userId = memberUid,
                    displayName = (d["displayName"] as? String).orEmpty().ifBlank { "Member" },
                    avatarColorHex = (d["avatarColorHex"] as? Number)?.toLong() ?: 0xFF3F6E58L,
                    dateIso = dateIso,
                    focusMinutes = (d["focusMinutes"] as? Number)?.toInt(),
                    completedSessions = (d["completedSessions"] as? Number)?.toInt(),
                    streakDays = (d["streakDays"] as? Number)?.toInt(),
                    shortFormCount = (d["shortFormCount"] as? Number)?.toInt(),
                    shortFormIsEstimated = d["shortFormIsEstimated"] as? Boolean ?: true
                )
            }

            val merged = (remoteSummaries.filterNot { it.userId == uid } + localSummary)
            val result = CompetitionEngine.buildLeaderboard(
                group = group,
                battleType = battleType,
                dateIso = dateIso,
                summaries = merged,
                currentUserId = uid
            )
            RemoteActionResult.Ok(result)
        } catch (e: Exception) {
            val mapped = mapFunctionsOrFirestoreError(e)
            RemoteActionResult.Error(mapped.first, mapped.second)
        }
    }

    private fun mapFunctionsOrFirestoreError(e: Exception): Pair<String, Boolean> {
        return when (e) {
            is FirebaseNetworkException ->
                "You appear to be offline. Connect to the internet and try again." to true
            is FirebaseFirestoreException -> {
                val isNet = e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                val msg = if (isNet) {
                    "Firestore unavailable while offline. Check your connection."
                } else {
                    "Firestore permission/query error (${e.code.name})."
                }
                msg to isNet
            }
            else -> {
                val isNet = e is IOException || e.cause is IOException
                (if (isNet) "Network connection unavailable." else "Remote error: ${e.message ?: "Unknown"}") to isNet
            }
        }
    }

    private fun saveCachedProfile(profile: LocalProfile) {
        prefs.edit().putString(
            KEY_PROFILE,
            JSONObject().apply {
                put("userId", profile.userId)
                put("displayName", profile.displayName)
                put("avatarColorHex", profile.avatarColorHex)
                put("avatarIcon", profile.avatarIcon.name)
            }.toString()
        ).apply()
    }

    private fun saveCachedGroups(groups: List<FocusGroup>) {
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
        prefs.edit().putString(KEY_CACHED_GROUPS, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "rely_firebase_circle_prefs"
        const val KEY_PROFILE = "cached_profile_json"
        const val KEY_CACHED_GROUPS = "cached_remote_groups_json"
        const val KEY_PRIVACY_MAP = "remote_privacy_map_json"
    }
}
