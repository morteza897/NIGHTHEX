package com.nighthex.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class InboxItem(
    val type: String,
    val id: String,
    val title: String,
    val preview: String,
    val lastActivity: String,
    val isPrivate: Boolean
)

data class MemberDirectoryItem(
    val userId: String,
    val username: String,
    val displayName: String,
    val joinedAt: String
)

data class ConversationInfo(val kind: String, val createdBy: String)

data class ConversationMember(
    val userId: String,
    val username: String,
    val displayName: String,
    val role: String
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val body: String,
    val createdAt: String,
    val attachmentPath: String? = null,
    val attachmentMime: String? = null,
    val attachmentName: String? = null,
    val replyToMessageId: String? = null
)

data class MessageReaction(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean
)

data class ChatPoll(
    val question: String,
    val options: List<String>
)

data class PollVoteSummary(
    val counts: Map<Int, Int>,
    val myOption: Int?,
    val voters: Map<Int, List<ChatSenderProfile>> = emptyMap()
)

data class ChatSenderProfile(
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null
)

data class ChannelDetails(
    val name: String,
    val description: String,
    val isPrivate: Boolean,
    val memberCount: Int,
    val createdAt: String,
    val ownerDisplayName: String,
    val ownerUsername: String
)

data class AccountAccess(val isBlocked: Boolean, val blockReason: String?, val isAdmin: Boolean)

data class DeviceSession(val deviceId: String, val createdAt: String, val lastSeenAt: String)

data class AdminMember(
    val userId: String, val username: String, val displayName: String,
    val joinedAt: String, val isBlocked: Boolean, val blockReason: String?,
    val isRemovedFromChannel: Boolean,
    val isOnline: Boolean = false,
    val lastSeenAt: String? = null
)

data class MessageReport(
    val reportId: String, val channelId: String, val channelName: String, val postId: String,
    val reporterUsername: String, val reporterDisplayName: String,
    val reportedUserId: String, val reportedUsername: String, val reportedDisplayName: String,
    val messageText: String, val reason: String, val status: String, val createdAt: String
)

data class AdminChannelMember(
    val userId: String, val username: String, val displayName: String,
    val joinedAt: String, val isSuspended: Boolean, val expiresAt: String?
)

data class ChannelSuspension(
    val userId: String, val username: String, val displayName: String,
    val reason: String, val expiresAt: String
)


data class AccountActivity(
    val accountCreatedAt: String, val lastActivityAt: String?,
    val activeSessions: Long, val messagesSent: Long, val channelsJoined: Long
)
data class AdminMemberDetail(
    val userId: String, val username: String, val displayName: String,
    val accountCreatedAt: String, val lastActivityAt: String?,
    val activeSessions: Long, val messagesSent: Long, val channelsJoined: Long,
    val isBlocked: Boolean, val blockReason: String?
)
data class AdminMemberChannel(
    val channelId: String, val channelName: String, val isPrivate: Boolean,
    val joinedAt: String, val memberRole: String, val isMember: Boolean, val isSuspended: Boolean,
    val suspensionExpiresAt: String?, val suspensionReason: String?
)

data class RepositoryResult<T>(
    val value: T? = null,
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null && value != null
}

object MessagingRepository {
    private fun encoded(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun connection(path: String, token: String, method: String): HttpURLConnection {
        val conn = URL("${SupabaseConfig.URL}/rest/v1/$path")
            .openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("Accept", "application/json")
        return conn
    }

    private fun request(
        path: String,
        token: String,
        method: String = "GET",
        body: JSONObject? = null,
        prefer: String? = null
    ): RepositoryResult<String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = connection(path, token, method)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
            }
            if (prefer != null) conn.setRequestProperty("Prefer", prefer)
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) RepositoryResult(value = response)
            else {
                val detail = runCatching { JSONObject(response).optString("message") }.getOrNull()
                RepositoryResult(error = detail?.takeIf { it.isNotBlank() }
                    ?: "Request failed ($code).")
            }
        } catch (e: Exception) {
            RepositoryResult(error = e.message ?: "Network request failed.")
        } finally {
            conn?.disconnect()
        }
    }

    fun registerCurrentDevice(token: String, deviceId: String, reauth: Boolean = false): RepositoryResult<Boolean> {
        val result = request("rpc/register_my_device", token, "POST",
            JSONObject().put("p_device_id", deviceId).put("p_reauth", reauth))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return RepositoryResult(value = raw.trim().equals("true", ignoreCase = true))
    }

    fun releaseCurrentDevice(token: String, deviceId: String): RepositoryResult<Boolean> {
        val result = request("rpc/release_my_device", token, "POST",
            JSONObject().put("p_device_id", deviceId))
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun touchCurrentDevice(token: String, deviceId: String): RepositoryResult<Boolean> {
        val result = request("rpc/touch_my_device_session", token, "POST",
            JSONObject().put("p_device_id", deviceId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return RepositoryResult(value = raw.trim().equals("true", ignoreCase = true))
    }

    fun loadMyDeviceSessions(token: String): RepositoryResult<List<DeviceSession>> {
        val result = request("rpc/get_my_device_sessions", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                DeviceSession(
                    deviceId = row.optString("device_id"),
                    createdAt = row.optString("created_at"),
                    lastSeenAt = row.optString("last_seen_at")
                )
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Device list could not be read.")
        }
    }

    fun revokeMyDeviceSession(token: String, deviceId: String): RepositoryResult<Boolean> {
        val result = request("rpc/revoke_my_device_session", token, "POST",
            JSONObject().put("p_device_id", deviceId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return RepositoryResult(value = raw.trim().equals("true", ignoreCase = true))
    }

    fun loadAccountAccess(token: String): RepositoryResult<AccountAccess> {
        val result = request("rpc/get_my_account_access", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            if (rows.length() == 0) return RepositoryResult(error = "Account access could not be verified.")
            val row = rows.getJSONObject(0)
            RepositoryResult(value = AccountAccess(
                isBlocked = row.optBoolean("is_blocked"),
                blockReason = row.optString("block_reason").takeIf { it.isNotBlank() && it != "null" },
                isAdmin = row.optBoolean("is_admin")
            ))
        } catch (_: Exception) {
            RepositoryResult(error = "Account access response could not be read.")
        }
    }

    fun setMemberBlocked(
        token: String,
        username: String,
        blocked: Boolean,
        reason: String
    ): RepositoryResult<Boolean> {
        if (username.isBlank()) return RepositoryResult(error = "Username is required.")
        val result = request(
            "rpc/admin_set_user_blocked_by_username",
            token,
            "POST",
            JSONObject()
                .put("target_username", username.trim())
                .put("should_block", blocked)
                .put("reason", reason.trim())
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun loadAdminMembers(token: String): RepositoryResult<List<AdminMember>> {
        val result = request("rpc/admin_list_nighthex_members", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            val presenceRaw = request("rpc/admin_get_member_presence", token, "POST", JSONObject()).value
            val presence = runCatching {
                val presenceRows = JSONArray(presenceRaw ?: "[]")
                buildMap {
                    for (i in 0 until presenceRows.length()) {
                        val item = presenceRows.getJSONObject(i)
                        put(item.optString("user_id"), item)
                    }
                }
            }.getOrDefault(emptyMap())
            RepositoryResult(value = buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val presenceRow = presence[row.optString("user_id")]
                    add(AdminMember(
                        userId = row.optString("user_id"),
                        username = row.optString("username"),
                        displayName = row.optString("display_name"),
                        joinedAt = row.optString("joined_at"),
                        isBlocked = row.optBoolean("is_blocked"),
                        blockReason = row.optString("block_reason").takeIf { it.isNotBlank() && it != "null" },
                        isRemovedFromChannel = row.optBoolean("is_removed_from_channel"),
                        isOnline = presenceRow?.optBoolean("is_online") == true,
                        lastSeenAt = presenceRow?.optString("last_seen_at")?.takeIf { it.isNotBlank() && it != "null" }
                    ))
                }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Member directory response could not be read.")
        }
    }

    fun loadChannelMembers(token: String): RepositoryResult<List<MemberDirectoryItem>> {
        val channel = mainChannelId(token)
        val channelId = channel.value ?: return RepositoryResult(error = channel.error)
        val memberships = request(
            "channel_members?channel_id=eq.${encoded(channelId)}&select=user_id,joined_at&order=joined_at.asc",
            token
        )
        val membershipRaw = memberships.value
            ?: return RepositoryResult(error = memberships.error)
        return try {
            val membershipRows = JSONArray(membershipRaw)
            if (membershipRows.length() == 0) return RepositoryResult(value = emptyList())
            val userIds = buildList {
                for (i in 0 until membershipRows.length()) {
                    val id = membershipRows.getJSONObject(i).optString("user_id")
                    if (id.isNotBlank()) add(id)
                }
            }.distinct()
            if (userIds.isEmpty()) return RepositoryResult(value = emptyList())
            val idFilter = userIds.joinToString(",")
            val profiles = request(
                "user_profiles?id=in.(${encoded(idFilter)})&select=id,username,display_name",
                token
            )
            val profileRaw = profiles.value
                ?: return RepositoryResult(error = profiles.error)
            val profileRows = JSONArray(profileRaw)
            val profileById = buildMap {
                for (i in 0 until profileRows.length()) {
                    val row = profileRows.getJSONObject(i)
                    put(row.optString("id"), row)
                }
            }
            RepositoryResult(value = buildList {
                for (i in 0 until membershipRows.length()) {
                    val membership = membershipRows.getJSONObject(i)
                    val userId = membership.optString("user_id")
                    val profile = profileById[userId] ?: continue
                    add(MemberDirectoryItem(
                        userId = userId,
                        username = profile.optString("username"),
                        displayName = profile.optString("display_name"),
                        joinedAt = membership.optString("joined_at")
                    ))
                }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Member directory response could not be read.")
        }
    }

    fun createDirectConversation(token: String, recipientUsername: String): RepositoryResult<String> {
        val username = recipientUsername.trim().removePrefix("@")
        if (username.isBlank()) return RepositoryResult(error = "Username is required.")
        val result = request("rpc/create_direct_conversation", token, "POST",
            JSONObject().put("recipient_username", username))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val id = org.json.JSONTokener(raw).nextValue()?.toString().orEmpty().trim('"')
            if (id.isBlank() || id == "null") RepositoryResult(error = "Conversation could not be created.")
            else RepositoryResult(value = id)
        } catch (_: Exception) {
            RepositoryResult(error = "Conversation response could not be read.")
        }
    }

    fun loadInbox(token: String): RepositoryResult<List<InboxItem>> {
        val result = request("rpc/get_my_inbox", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val array = JSONArray(raw)
            val items = buildList {
                for (i in 0 until array.length()) {
                    val row = array.getJSONObject(i)
                    add(
                        InboxItem(
                            type = row.optString("item_type"),
                            id = row.optString("item_id"),
                            title = row.optString("title"),
                            preview = row.optString("preview"),
                            lastActivity = row.optString("last_activity"),
                            isPrivate = row.optBoolean("is_private")
                        )
                    )
                }
            }
            RepositoryResult(value = items)
        } catch (_: Exception) {
            RepositoryResult(error = "Inbox response could not be read.")
        }
    }


    fun mainChannelId(token: String): RepositoryResult<String> {
        val result = request("rpc/get_main_channel_id", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val id = org.json.JSONTokener(raw).nextValue()?.toString().orEmpty().trim('"')
            if (id.isBlank() || id == "null") RepositoryResult(error = "Main channel is not available.")
            else RepositoryResult(value = id)
        } catch (_: Exception) {
            RepositoryResult(error = "Main channel response could not be read.")
        }
    }

    fun loadMainChannelDetails(token: String): RepositoryResult<ChannelDetails> {
        val channel = mainChannelId(token)
        val id = channel.value ?: return RepositoryResult(error = channel.error)
        val channelResult = request(
            "channels?id=eq.${encoded(id)}&select=name,description,is_private,owner_id,created_at",
            token
        )
        val channelRaw = channelResult.value ?: return RepositoryResult(error = channelResult.error)
        return try {
            val channelRows = JSONArray(channelRaw)
            if (channelRows.length() == 0) return RepositoryResult(error = "Main channel details are unavailable.")
            val row = channelRows.getJSONObject(0)
            val memberResult = request(
                "channel_members?channel_id=eq.${encoded(id)}&select=user_id",
                token
            )
            val memberRaw = memberResult.value ?: return RepositoryResult(error = memberResult.error)
            val ownerId = row.optString("owner_id").takeIf { it.isNotBlank() && it != "null" }
            var ownerName = ""
            var ownerUsername = ""
            if (ownerId != null) {
                val ownerResult = request(
                    "user_profiles?id=eq.${encoded(ownerId)}&select=display_name,username",
                    token
                )
                val ownerRaw = ownerResult.value ?: return RepositoryResult(error = ownerResult.error)
                val owners = JSONArray(ownerRaw)
                if (owners.length() > 0) {
                    ownerName = owners.getJSONObject(0).optString("display_name")
                    ownerUsername = owners.getJSONObject(0).optString("username")
                        .takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                }
            }
            RepositoryResult(value = ChannelDetails(
                name = row.optString("name", "NIGHTHEX"),
                description = row.optString("description"),
                isPrivate = row.optBoolean("is_private"),
                memberCount = JSONArray(memberRaw).length(),
                createdAt = row.optString("created_at"),
                ownerDisplayName = ownerName,
                ownerUsername = ownerUsername
            ))
        } catch (_: Exception) {
            RepositoryResult(error = "Main channel details could not be read.")
        }
    }

    fun loadMainChannelPosts(token: String): RepositoryResult<List<ChatMessage>> {
        val channel = mainChannelId(token)
        val id = channel.value ?: return RepositoryResult(error = channel.error)
        return loadChannelPosts(token, id)
    }

    fun sendMainChannelPost(
        token: String,
        authorId: String,
        body: String,
        attachmentPath: String? = null,
        attachmentMime: String? = null,
        attachmentName: String? = null,
        replyToMessageId: String? = null
    ): RepositoryResult<Boolean> {
        val channel = mainChannelId(token)
        val id = channel.value ?: return RepositoryResult(error = channel.error)
        return sendChannelPost(token, id, authorId, body, attachmentPath, attachmentMime, attachmentName, replyToMessageId)
    }

    fun loadConversationMessages(token: String, conversationId: String): RepositoryResult<List<ChatMessage>> =
        loadMessages("messages?conversation_id=eq.${encoded(conversationId)}&deleted_at=is.null&select=id,sender_id,body,created_at,attachment_path,attachment_mime,attachment_name,reply_to_message_id&order=created_at.asc", token)

    fun loadChannelPosts(token: String, channelId: String): RepositoryResult<List<ChatMessage>> =
        loadMessages("channel_posts?channel_id=eq.${encoded(channelId)}&deleted_at=is.null&select=id,author_id,body,created_at,attachment_path,attachment_mime,attachment_name,reply_to_message_id&order=created_at.asc", token)

    private fun loadMessages(path: String, token: String): RepositoryResult<List<ChatMessage>> {
        val result = request(path, token)
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val array = JSONArray(raw)
            val items = buildList {
                for (i in 0 until array.length()) {
                    val row = array.getJSONObject(i)
                    add(
                        ChatMessage(
                            id = row.optString("id"),
                            senderId = row.optString("sender_id", row.optString("author_id")),
                            body = row.optString("body"),
                            createdAt = row.optString("created_at"),
                            attachmentPath = row.optString("attachment_path").takeIf { it.isNotBlank() && it != "null" },
                            attachmentMime = row.optString("attachment_mime").takeIf { it.isNotBlank() && it != "null" },
                            attachmentName = row.optString("attachment_name").takeIf { it.isNotBlank() && it != "null" },
                            replyToMessageId = row.optString("reply_to_message_id").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            RepositoryResult(value = items)
        } catch (_: Exception) {
            RepositoryResult(error = "Message response could not be read.")
        }
    }

    fun loadMessageSenderProfiles(
        token: String,
        senderIds: List<String>
    ): RepositoryResult<Map<String, ChatSenderProfile>> {
        val ids = senderIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return RepositoryResult(value = emptyMap())
        val filter = ids.joinToString(",") { encoded(it) }
        val result = request(
            "user_profiles?id=in.($filter)&select=id,display_name,username,avatar_url",
            token
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val array = JSONArray(raw)
            val profiles = buildMap {
                for (i in 0 until array.length()) {
                    val row = array.getJSONObject(i)
                    put(
                        row.optString("id"),
                        ChatSenderProfile(
                            displayName = row.optString("display_name"),
                            username = row.optString("username"),
                            avatarUrl = row.optString("avatar_url").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            RepositoryResult(value = profiles)
        } catch (_: Exception) {
            RepositoryResult(error = "Sender profiles could not be read.")
        }
    }

    fun sendConversationMessage(
        token: String,
        conversationId: String,
        senderId: String,
        body: String,
        attachmentPath: String? = null,
        attachmentMime: String? = null,
        attachmentName: String? = null,
        replyToMessageId: String? = null
    ): RepositoryResult<Boolean> = insertMessage(
        "messages",
        JSONObject().put("conversation_id", conversationId)
            .put("sender_id", senderId).put("body", body.trim())
            .put("attachment_path", attachmentPath).put("attachment_mime", attachmentMime).put("attachment_name", attachmentName)
            .put("reply_to_message_id", replyToMessageId),
        token
    )

    fun sendChannelPost(
        token: String,
        channelId: String,
        authorId: String,
        body: String,
        attachmentPath: String? = null,
        attachmentMime: String? = null,
        attachmentName: String? = null,
        replyToMessageId: String? = null
    ): RepositoryResult<Boolean> = insertMessage(
        "channel_posts",
        JSONObject().put("channel_id", channelId)
            .put("author_id", authorId).put("body", body.trim())
            .put("attachment_path", attachmentPath).put("attachment_mime", attachmentMime).put("attachment_name", attachmentName)
            .put("reply_to_message_id", replyToMessageId),
        token
    )

    private fun insertMessage(
        table: String,
        payload: JSONObject,
        token: String
    ): RepositoryResult<Boolean> {
        val body = payload.optString("body")
        if (body.isBlank() && payload.optString("attachment_path").isBlank()) return RepositoryResult(error = "Message is empty.")
        if (body.length > 4000) return RepositoryResult(error = "Message is too long (4000 characters maximum).")
        val result = request(table, token, "POST", payload, "return=minimal")
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }


    fun createPollBody(question: String, options: List<String>): String =
        "NIGHTHEX_POLL:" + JSONObject()
            .put("question", question.trim())
            .put("options", JSONArray(options.map { it.trim() }))
            .toString()

    fun parsePollBody(body: String): ChatPoll? {
        val prefix = "NIGHTHEX_POLL:"
        if (!body.startsWith(prefix)) return null
        return runCatching {
            val json = JSONObject(body.removePrefix(prefix))
            val optionsJson = json.getJSONArray("options")
            val options = List(optionsJson.length()) { optionsJson.getString(it).trim() }
            val question = json.getString("question").trim()
            if (question.isBlank() || options.size !in 2..8 || options.any { it.isBlank() }) null
            else ChatPoll(question, options)
        }.getOrNull()
    }

    fun loadPollVotes(
        token: String,
        messageType: String,
        messageIds: List<String>,
        currentUserId: String
    ): RepositoryResult<Map<String, PollVoteSummary>> {
        val type = if (messageType == "main" || messageType == "channel") "channel" else "conversation"
        val ids = messageIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return RepositoryResult(value = emptyMap())
        val filter = ids.joinToString(",") { encoded(it) }
        val result = request(
            "chat_poll_votes?message_type=eq.$type&message_id=in.($filter)&select=message_id,user_id,option_index",
            token
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            val counts = linkedMapOf<String, MutableMap<Int, Int>>()
            val mine = linkedMapOf<String, Int>()
            val voterRows = linkedMapOf<String, MutableList<Pair<String, Int>>>()
            val voterIds = linkedSetOf<String>()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val messageId = row.optString("message_id")
                val user = row.optString("user_id")
                val option = row.optInt("option_index", -1)
                if (option >= 0 && user.isNotBlank()) {
                    val byOption = counts.getOrPut(messageId) { linkedMapOf() }
                    byOption[option] = (byOption[option] ?: 0) + 1
                    voterRows.getOrPut(messageId) { mutableListOf() }.add(user to option)
                    voterIds.add(user)
                    if (user == currentUserId) mine[messageId] = option
                }
            }
            val profiles = loadMessageSenderProfiles(token, voterIds.toList()).value.orEmpty()
            RepositoryResult(value = ids.associateWith { id ->
                val byOption = linkedMapOf<Int, MutableList<ChatSenderProfile>>()
                voterRows[id].orEmpty().forEach { (voterId, option) ->
                    val profile = profiles[voterId] ?: ChatSenderProfile("عضو", voterId.take(8))
                    byOption.getOrPut(option) { mutableListOf() }.add(profile)
                }
                PollVoteSummary(counts[id].orEmpty(), mine[id], byOption)
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Poll votes could not be read.")
        }
    }

    fun voteOnPoll(
        token: String,
        messageType: String,
        messageId: String,
        userId: String,
        optionIndex: Int
    ): RepositoryResult<Boolean> {
        val type = if (messageType == "main" || messageType == "channel") "channel" else "conversation"
        if (optionIndex !in 0..7) return RepositoryResult(error = "Invalid poll option.")
        val result = request(
            "chat_poll_votes?on_conflict=message_type,message_id,user_id",
            token,
            "POST",
            JSONObject()
                .put("message_type", type)
                .put("message_id", messageId)
                .put("user_id", userId)
                .put("option_index", optionIndex),
            "resolution=merge-duplicates,return=minimal"
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun removePollVote(
        token: String,
        messageType: String,
        messageId: String,
        userId: String
    ): RepositoryResult<Boolean> {
        val type = if (messageType == "main" || messageType == "channel") "channel" else "conversation"
        val query = "chat_poll_votes?message_type=eq.$type&message_id=eq.${encoded(messageId)}&user_id=eq.${encoded(userId)}"
        val result = request(query, token, "DELETE", prefer = "return=minimal")
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun loadMessageReactions(
        token: String,
        messageType: String,
        messageIds: List<String>,
        currentUserId: String
    ): RepositoryResult<Map<String, List<MessageReaction>>> {
        val type = if (messageType == "main" || messageType == "channel") "channel" else "conversation"
        val ids = messageIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return RepositoryResult(value = emptyMap())
        val filter = ids.joinToString(",") { encoded(it) }
        val result = request(
            "message_reactions?message_type=eq.$type&message_id=in.($filter)&select=message_id,user_id,emoji",
            token
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            val grouped = linkedMapOf<String, MutableMap<String, Pair<Int, Boolean>>>()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val messageId = row.optString("message_id")
                val emoji = row.optString("emoji")
                val user = row.optString("user_id")
                val current = grouped.getOrPut(messageId) { linkedMapOf() }[emoji] ?: (0 to false)
                grouped[messageId]?.set(emoji, (current.first + 1) to (current.second || user == currentUserId))
            }
            RepositoryResult(value = grouped.mapValues { (_, reactions) ->
                reactions.map { (emoji, data) -> MessageReaction(emoji, data.first, data.second) }
                    .sortedByDescending { it.count }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Message reactions could not be read.")
        }
    }

    fun toggleMessageReaction(
        token: String,
        messageType: String,
        messageId: String,
        userId: String,
        emoji: String
    ): RepositoryResult<Boolean> {
        val type = if (messageType == "main" || messageType == "channel") "channel" else "conversation"
        val query = "message_reactions?message_type=eq.$type&message_id=eq.${encoded(messageId)}&user_id=eq.${encoded(userId)}&emoji=eq.${encoded(emoji)}"
        val existing = request(query, token)
        val raw = existing.value ?: return RepositoryResult(error = existing.error)
        return if (JSONArray(raw).length() > 0) {
            val removed = request(query, token, "DELETE", prefer = "return=minimal")
            if (removed.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = removed.error)
        } else {
            val inserted = request(
                "message_reactions",
                token,
                "POST",
                JSONObject().put("message_type", type).put("message_id", messageId)
                    .put("user_id", userId).put("emoji", emoji),
                "return=minimal"
            )
            if (inserted.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = inserted.error)
        }
    }

    fun uploadChatAttachment(
        token: String,
        userId: String,
        input: java.io.InputStream,
        contentLength: Long,
        mime: String,
        fileName: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): RepositoryResult<String> {
        if (!ChatAttachmentPolicy.isValidUserId(userId)) {
            return RepositoryResult(error = "شناسهٔ کاربر برای بارگذاری فایل معتبر نیست.")
        }
        if (contentLength == 0L) return RepositoryResult(error = "فایل خالی است.")
        if (!ChatAttachmentPolicy.isWithinLimit(contentLength)) {
            return RepositoryResult(error = "حجم فایل نباید بیشتر از ۵۰ مگابایت باشد.")
        }
        val safeName = fileName.substringAfterLast('/').substringAfterLast('\\').take(120).ifBlank { "attachment.bin" }
        val extension = safeName.substringAfterLast('.', "bin").lowercase().filter { it.isLetterOrDigit() }.take(8).ifBlank { "bin" }
        val objectPath = "${userId}_${java.util.UUID.randomUUID()}.${extension}"
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("${SupabaseConfig.URL}/storage/v1/object/nighthex-chat-media/${objectPath}")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 30000
            conn.readTimeout = 120000
            conn.doOutput = true
            if (contentLength > 0L) {
                conn.setFixedLengthStreamingMode(contentLength)
            } else {
                conn.setChunkedStreamingMode(256 * 1024)
            }
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", ChatAttachmentPolicy.safeMimeType(mime))
            conn.setRequestProperty("x-upsert", "false")
            conn.outputStream.use { output ->
                input.use { source ->
                    val buffer = ByteArray(256 * 1024)
                    var sent = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (sent > ChatAttachmentPolicy.MAX_FILE_BYTES - count) {
                            throw java.io.IOException("حجم فایل نباید بیشتر از ۵۰ مگابایت باشد.")
                        }
                        output.write(buffer, 0, count)
                        sent += count
                        onProgress(sent, contentLength)
                    }
                    if (contentLength > 0L && sent != contentLength) {
                        throw java.io.IOException("اندازهٔ فایل با مقدار اعلام‌شده مطابقت ندارد.")
                    }
                    if (sent == 0L) throw java.io.IOException("فایل خالی است.")
                    output.flush()
                }
            }
            val code = conn.responseCode
            if (code in 200..299) RepositoryResult(value = objectPath)
            else RepositoryResult(error = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Upload failed ($code).")
        } catch (e: Exception) {
            runCatching { input.close() }
            RepositoryResult(error = e.message ?: "Upload failed.")
        } finally { conn?.disconnect() }
    }

    fun deleteChatAttachment(token: String, ownerId: String, path: String): RepositoryResult<Boolean> {
        val safePath = path.trim()
        if (token.isBlank() || !ChatAttachmentPolicy.belongsToOwner(safePath, ownerId)) {
            return RepositoryResult(error = "Invalid attachment path.")
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("${SupabaseConfig.URL}/storage/v1/object/nighthex-chat-media")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use {
                it.write(JSONObject().put("prefixes", JSONArray().put(safePath)).toString().toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            if (code in 200..299) RepositoryResult(value = true)
            else RepositoryResult(error = "Could not remove unused attachment ($code).")
        } catch (e: Exception) {
            RepositoryResult(error = e.message ?: "Could not remove unused attachment.")
        } finally {
            conn?.disconnect()
        }
    }

    fun createChatAttachmentSignedUrl(token: String, path: String): RepositoryResult<String> {
        if (token.isBlank() || !ChatAttachmentPolicy.isValidObjectPath(path)) {
            return RepositoryResult(error = "Invalid attachment path.")
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("${SupabaseConfig.URL}/storage/v1/object/sign/nighthex-chat-media/${encodedPath(path)}")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(JSONObject().put("expiresIn", 900).toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) RepositoryResult(error = "Could not open attachment ($code).")
            else {
                val signed = JSONObject(response).optString("signedURL")
                if (signed.isBlank()) RepositoryResult(error = "Signed file link was not returned.")
                else RepositoryResult(value = if (signed.startsWith("http")) signed else "${SupabaseConfig.URL}/storage/v1$signed")
            }
        } catch (e: Exception) {
            RepositoryResult(error = e.message ?: "Could not open attachment.")
        } finally { conn?.disconnect() }
    }

    private fun encodedPath(path: String): String =
        path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    fun authenticatedAttachmentUrl(path: String): String =
        "${SupabaseConfig.URL}/storage/v1/object/authenticated/nighthex-chat-media/${path}"

    fun createGroupConversation(
        token: String,
        title: String,
        usernames: List<String>
    ): RepositoryResult<String> {
        val members = usernames.map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotBlank() }.distinct()
        if (members.isEmpty()) return RepositoryResult(error = "Add at least one other member.")
        if (members.size > 50) return RepositoryResult(error = "A group can include up to 50 invited members.")
        if (title.trim().length > 60) return RepositoryResult(error = "Group title is too long.")
        val result = request(
            "rpc/create_group_conversation",
            token,
            "POST",
            JSONObject().put("group_title", title.trim())
                .put("member_usernames", JSONArray(members))
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val id = org.json.JSONTokener(raw).nextValue()?.toString().orEmpty().trim('"')
            if (id.isBlank() || id == "null") RepositoryResult(error = "Group could not be created.")
            else RepositoryResult(value = id)
        } catch (_: Exception) {
            RepositoryResult(error = "Group response could not be read.")
        }
    }

    fun loadConversationInfo(token: String, conversationId: String): RepositoryResult<ConversationInfo> {
        val result = request(
            "conversations?id=eq.${encoded(conversationId)}&select=kind,created_by",
            token
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            if (rows.length() == 0) return RepositoryResult(error = "Conversation was not found.")
            val row = rows.getJSONObject(0)
            RepositoryResult(value = ConversationInfo(
                kind = row.optString("kind"),
                createdBy = row.optString("created_by")
            ))
        } catch (_: Exception) {
            RepositoryResult(error = "Conversation details could not be read.")
        }
    }

    fun loadConversationMembers(token: String, conversationId: String): RepositoryResult<List<ConversationMember>> {
        val membership = request(
            "conversation_members?conversation_id=eq.${encoded(conversationId)}&select=user_id,member_role&order=joined_at.asc",
            token
        )
        val membershipRaw = membership.value ?: return RepositoryResult(error = membership.error)
        return try {
            val rows = JSONArray(membershipRaw)
            if (rows.length() == 0) return RepositoryResult(value = emptyList())
            val ids = buildList {
                for (i in 0 until rows.length()) {
                    rows.getJSONObject(i).optString("user_id").takeIf { it.isNotBlank() }?.let(::add)
                }
            }.distinct()
            if (ids.isEmpty()) return RepositoryResult(value = emptyList())
            val profiles = request(
                "user_profiles?id=in.(${encoded(ids.joinToString(","))})&select=id,username,display_name",
                token
            )
            val profileRaw = profiles.value ?: return RepositoryResult(error = profiles.error)
            val profileRows = JSONArray(profileRaw)
            val byId = buildMap {
                for (i in 0 until profileRows.length()) {
                    val row = profileRows.getJSONObject(i)
                    put(row.optString("id"), row)
                }
            }
            RepositoryResult(value = buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val id = row.optString("user_id")
                    val profile = byId[id] ?: continue
                    add(ConversationMember(
                        userId = id,
                        username = profile.optString("username"),
                        displayName = profile.optString("display_name"),
                        role = row.optString("member_role", "member")
                    ))
                }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Group members could not be read.")
        }
    }

    fun addConversationMember(token: String, conversationId: String, username: String): RepositoryResult<Boolean> {
        val normalized = username.trim().removePrefix("@")
        if (normalized.isBlank()) return RepositoryResult(error = "Username is required.")
        val profile = request(
            "user_profiles?username=ilike.${encoded(normalized)}&select=id",
            token
        )
        val profileRaw = profile.value ?: return RepositoryResult(error = profile.error)
        val rows = runCatching { JSONArray(profileRaw) }.getOrNull()
            ?: return RepositoryResult(error = "Member lookup response could not be read.")
        if (rows.length() == 0) return RepositoryResult(error = "Member was not found.")
        val userId = rows.getJSONObject(0).optString("id")
        if (userId.isBlank()) return RepositoryResult(error = "Member was not found.")
        val inserted = request(
            "conversation_members",
            token,
            "POST",
            JSONObject()
                .put("conversation_id", conversationId)
                .put("user_id", userId)
                .put("member_role", "member"),
            "return=minimal"
        )
        return if (inserted.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = inserted.error)
    }

    fun removeConversationMember(token: String, conversationId: String, userId: String): RepositoryResult<Boolean> {
        val result = request(
            "conversation_members?conversation_id=eq.${encoded(conversationId)}&user_id=eq.${encoded(userId)}",
            token,
            "DELETE"
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun adminDeleteMainChannelPost(token: String, messageId: String): RepositoryResult<Boolean> {
        val result = request("rpc/admin_delete_nighthex_post", token, "POST",
            JSONObject().put("target_post_id", messageId))
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun adminDeleteMessage(token: String, itemType: String, messageId: String): RepositoryResult<Boolean> {
        val result = request(
            "rpc/admin_delete_message",
            token,
            "POST",
            JSONObject().put("p_item_type", itemType).put("p_message_id", messageId)
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun editMessage(
        token: String,
        itemType: String,
        messageId: String,
        newBody: String
    ): RepositoryResult<Boolean> {
        val body = newBody.trim()
        if (body.isBlank()) return RepositoryResult(error = "Message is empty.")
        if (body.length > 4000) return RepositoryResult(error = "Message is too long (4000 characters maximum).")
        val table = if (itemType == "channel" || itemType == "main") "channel_posts" else "messages"
        val result = request(
            "$table?id=eq.${encoded(messageId)}",
            token,
            "PATCH",
            JSONObject().put("body", body).put("edited_at", java.time.Instant.now().toString()),
            "return=minimal"
        )
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun deleteMessage(
        token: String,
        itemType: String,
        messageId: String,
        userId: String
    ): RepositoryResult<Boolean> {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("${SupabaseConfig.URL}/functions/v1/nighthex-delete-message")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 45000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            val payload = JSONObject()
                .put("itemType", itemType)
                .put("messageId", messageId)
            conn.outputStream.use {
                it.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val result = JSONObject(response)
                if (result.optBoolean("ok")) RepositoryResult(value = true)
                else RepositoryResult(error = "Message deletion was not confirmed.")
            } else {
                val detail = runCatching { JSONObject(response).optString("error") }.getOrNull()
                RepositoryResult(error = detail?.takeIf { it.isNotBlank() }
                    ?: "Message deletion failed ($code).")
            }
        } catch (e: Exception) {
            RepositoryResult(error = e.message ?: "Message deletion failed.")
        } finally {
            conn?.disconnect()
        }
    }

    fun reportChannelPost(token: String, postId: String, reason: String): RepositoryResult<Boolean> {
        val result = request("rpc/report_channel_post", token, "POST",
            JSONObject().put("p_post_id", postId).put("p_reason", reason.trim()))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun reportDirectMessage(
        token: String, conversationId: String, messageId: String, reason: String
    ): RepositoryResult<Boolean> {
        val result = request("rpc/report_direct_message", token, "POST",
            JSONObject().put("p_message_id", messageId).put("p_reason", reason.trim()))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun loadMessageReports(token: String): RepositoryResult<List<MessageReport>> {
        val result = request("rpc/admin_list_message_reports", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    add(MessageReport(
                        reportId = row.optString("report_id"),
                        channelId = row.optString("channel_id"),
                        channelName = row.optString("channel_name"),
                        postId = row.optString("post_id"),
                        reporterUsername = row.optString("reporter_username"),
                        reporterDisplayName = row.optString("reporter_display_name"),
                        reportedUserId = row.optString("reported_user_id"),
                        reportedUsername = row.optString("reported_username"),
                        reportedDisplayName = row.optString("reported_display_name"),
                        messageText = row.optString("message_text"),
                        reason = row.optString("reason"),
                        status = row.optString("status"),
                        createdAt = row.optString("created_at")
                    ))
                }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Report list response could not be read.")
        }
    }

    fun setMessageReportStatus(token: String, reportId: String, status: String): RepositoryResult<Boolean> {
        val result = request("rpc/admin_set_report_status", token, "POST",
            JSONObject().put("p_report_id", reportId).put("p_status", status))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun suspendChannelMember(
        token: String, channelId: String, username: String, hours: Int, reason: String
    ): RepositoryResult<String> {
        val result = request("rpc/admin_suspend_channel_member", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_username", username)
                .put("p_hours", hours).put("p_reason", reason.trim()))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return RepositoryResult(value = runCatching {
            org.json.JSONTokener(raw).nextValue()?.toString()?.trim('"').orEmpty()
        }.getOrDefault(raw))
    }

    fun loadChannelSuspensions(token: String, channelId: String): RepositoryResult<List<ChannelSuspension>> {
        val result = request("rpc/admin_list_channel_suspensions", token, "POST",
            JSONObject().put("p_channel_id", channelId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    add(ChannelSuspension(
                        userId = row.optString("user_id"),
                        username = row.optString("username"),
                        displayName = row.optString("display_name"),
                        reason = row.optString("reason"),
                        expiresAt = row.optString("expires_at")
                    ))
                }
            })
        } catch (_: Exception) {
            RepositoryResult(error = "Suspension list response could not be read.")
        }
    }

    fun unsuspendChannelMember(token: String, channelId: String, username: String): RepositoryResult<Boolean> {
        val result = request("rpc/admin_unsuspend_channel_member", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_username", username))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun loadChannelInviteCandidates(token: String, channelId: String): RepositoryResult<List<MemberDirectoryItem>> {
        val result = request("rpc/list_channel_invite_candidates", token, "POST",
            JSONObject().put("p_channel_id", channelId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                MemberDirectoryItem(row.optString("user_id"), row.optString("username"),
                    row.optString("display_name"), "")
            })
        } catch (_: Exception) { RepositoryResult(error = "Invite list could not be read.") }
    }

    fun deleteOwnedChannel(token: String, channelId: String): RepositoryResult<Boolean> {
        val result = request("rpc/delete_owned_channel", token, "POST",
            JSONObject().put("p_channel_id", channelId))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun loadOwnedChannelMembers(token: String, channelId: String): RepositoryResult<List<AdminChannelMember>> {
        val result = request("rpc/owner_list_channel_members", token, "POST",
            JSONObject().put("p_channel_id", channelId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                AdminChannelMember(
                    userId = row.optString("user_id"), username = row.optString("username"),
                    displayName = row.optString("display_name"), joinedAt = row.optString("joined_at"),
                    isSuspended = row.optBoolean("is_suspended"),
                    expiresAt = row.optString("expires_at").takeIf { it.isNotBlank() && it != "null" }
                )
            })
        } catch (_: Exception) { RepositoryResult(error = "Channel members could not be read.") }
    }

    fun ownerRemoveChannelMember(token: String, channelId: String, userId: String): RepositoryResult<Boolean> {
        val result = request("rpc/owner_remove_channel_member", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_user_id", userId))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun ownerUnsuspendChannelMember(token: String, channelId: String, userId: String): RepositoryResult<Boolean> {
        val result = request("rpc/owner_unsuspend_channel_member", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_user_id", userId))
        return if (result.isSuccess) RepositoryResult(value = true) else RepositoryResult(error = result.error)
    }

    fun ownerSuspendChannelMember(
        token: String, channelId: String, userId: String, hours: Int, reason: String
    ): RepositoryResult<String> {
        val result = request("rpc/owner_suspend_channel_member", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_user_id", userId)
                .put("p_hours", hours).put("p_reason", reason))
        return result.value?.let { RepositoryResult(value = it) } ?: RepositoryResult(error = result.error)
    }

    fun createChannel(
        token: String,
        ownerId: String,
        name: String,
        description: String,
        isPrivate: Boolean
    ): RepositoryResult<String> {
        if (name.trim().length !in 2..48) {
            return RepositoryResult(error = "Channel name must be between 2 and 48 characters.")
        }
        if (description.length > 240) {
            return RepositoryResult(error = "Channel description is too long.")
        }
        val result = request(
            "rpc/create_nighthex_channel",
            token,
            "POST",
            JSONObject()
                .put("p_name", name.trim())
                .put("p_description", description.trim())
                .put("p_is_private", isPrivate)
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val id = org.json.JSONTokener(raw).nextValue()?.toString().orEmpty().trim('"')
            if (id.isBlank() || id == "null") RepositoryResult(error = "Channel was not created.")
            else RepositoryResult(value = id)
        } catch (_: Exception) {
            RepositoryResult(error = "Channel response could not be read.")
        }
    }

    fun inviteToChannel(
        token: String,
        channelId: String,
        username: String
    ): RepositoryResult<Boolean> {
        if (username.isBlank()) return RepositoryResult(error = "Username is required.")
        val result = request(
            "rpc/invite_to_channel",
            token,
            "POST",
            JSONObject()
                .put("target_channel", channelId)
                .put("recipient_username", username.trim())
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun createDirectConversation(
        token: String,
        ownerId: String,
        recipientUsername: String
    ): RepositoryResult<String> {
        if (recipientUsername.isBlank()) return RepositoryResult(error = "Username is required.")
        // The server performs lookup, authorization and both membership inserts in one transaction.
        // ownerId is retained in the method signature for existing UI callers; auth.uid() is authoritative.
        val result = request(
            "rpc/create_direct_conversation",
            token,
            "POST",
            JSONObject().put("recipient_username", recipientUsername.trim())
        )
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val conversationId = org.json.JSONTokener(raw).nextValue()?.toString().orEmpty()
                .trim('"')
            if (conversationId.isBlank() || conversationId == "null") {
                RepositoryResult(error = "Conversation could not be created.")
            } else RepositoryResult(value = conversationId)
        } catch (_: Exception) {
            RepositoryResult(error = "Conversation response could not be read.")
        }
    }

    fun registerFcmToken(token: String, deviceId: String, fcmToken: String): RepositoryResult<Boolean> {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("${SupabaseConfig.URL}/functions/v1/nighthex-register-fcm")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            val payload = JSONObject()
                .put("device_id", deviceId)
                .put("fcm_token", fcmToken)
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) RepositoryResult(value = true)
            else RepositoryResult(error = "FCM registration failed ($code).")
        } catch (e: Exception) {
            RepositoryResult(error = e.message ?: "FCM registration failed.")
        } finally {
            conn?.disconnect()
        }
    }

    fun getNtfyTopic(token: String, deviceId: String): RepositoryResult<String> {
        val result = request("rpc/get_or_create_nighthex_ntfy_topic", token, "POST",
            JSONObject().put("p_device_id", deviceId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val topic = org.json.JSONTokener(raw).nextValue()?.toString()?.trim('"').orEmpty()
            if (topic.matches(Regex("nhx_[a-f0-9]{64}"))) RepositoryResult(value = topic)
            else RepositoryResult(error = "Notification channel response is invalid.")
        } catch (_: Exception) {
            RepositoryResult(error = "Notification channel response could not be read.")
        }
    }

    fun unregisterPushToken(token: String, deviceId: String): RepositoryResult<Boolean> {
        val result = request("rpc/unregister_nighthex_push_token", token, "POST",
            JSONObject().put("p_device_id", deviceId))
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun loadNighthexUnreadCount(token: String): RepositoryResult<Int> {
        val result = request("rpc/get_nighthex_unread_count", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return raw.trim().toIntOrNull()?.let { RepositoryResult(value = it.coerceAtLeast(0)) }
            ?: RepositoryResult(error = "Unread count response could not be read.")
    }

    fun markNighthexRead(token: String): RepositoryResult<Boolean> {
        val result = request("rpc/mark_nighthex_read", token, "POST", JSONObject())
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }

    fun markConversationRead(token: String, conversationId: String): RepositoryResult<Boolean> {
        val result = request(
            "rpc/mark_conversation_read", token, "POST",
            JSONObject().put("p_conversation_id", conversationId)
        )
        return if (result.isSuccess) RepositoryResult(value = true)
        else RepositoryResult(error = result.error)
    }


    fun loadMyAccountActivity(token: String): RepositoryResult<AccountActivity> {
        val result = request("rpc/get_my_account_activity", token, "POST", JSONObject())
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            if (rows.length() == 0) return RepositoryResult(error = "Account activity is unavailable.")
            val row = rows.getJSONObject(0)
            RepositoryResult(value = AccountActivity(
                accountCreatedAt = row.optString("account_created_at"),
                lastActivityAt = row.optString("last_activity_at").takeIf { it.isNotBlank() && it != "null" },
                activeSessions = row.optLong("active_sessions"),
                messagesSent = row.optLong("messages_sent"),
                channelsJoined = row.optLong("channels_joined")
            ))
        } catch (_: Exception) { RepositoryResult(error = "Account activity response could not be read.") }
    }

    fun loadAdminMemberDetail(token: String, userId: String): RepositoryResult<AdminMemberDetail> {
        val result = request("rpc/admin_get_member_detail", token, "POST", JSONObject().put("p_user_id", userId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            if (rows.length() == 0) return RepositoryResult(error = "Member not found.")
            val row = rows.getJSONObject(0)
            RepositoryResult(value = AdminMemberDetail(
                userId = row.optString("user_id"), username = row.optString("username"),
                displayName = row.optString("display_name"), accountCreatedAt = row.optString("account_created_at"),
                lastActivityAt = row.optString("last_activity_at").takeIf { it.isNotBlank() && it != "null" },
                activeSessions = row.optLong("active_sessions"), messagesSent = row.optLong("messages_sent"),
                channelsJoined = row.optLong("channels_joined"), isBlocked = row.optBoolean("is_blocked"),
                blockReason = row.optString("block_reason").takeIf { it.isNotBlank() && it != "null" }
            ))
        } catch (_: Exception) { RepositoryResult(error = "Member detail response could not be read.") }
    }

    fun loadAdminMemberChannels(token: String, userId: String): RepositoryResult<List<AdminMemberChannel>> {
        val result = request("rpc/admin_list_member_channel_options", token, "POST", JSONObject().put("p_user_id", userId))
        val raw = result.value ?: return RepositoryResult(error = result.error)
        return try {
            val rows = JSONArray(raw)
            RepositoryResult(value = List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                AdminMemberChannel(
                    channelId = row.optString("channel_id"), channelName = row.optString("channel_name"),
                    isPrivate = row.optBoolean("is_private"), joinedAt = row.optString("joined_at"),
                    memberRole = row.optString("member_role"), isMember = row.optBoolean("is_member"), isSuspended = row.optBoolean("is_suspended"),
                    suspensionExpiresAt = row.optString("suspension_expires_at").takeIf { it.isNotBlank() && it != "null" },
                    suspensionReason = row.optString("suspension_reason").takeIf { it.isNotBlank() && it != "null" }
                )
            })
        } catch (_: Exception) { RepositoryResult(error = "Member channels response could not be read.") }
    }

    fun adminRemoveMemberFromChannel(token: String, channelId: String, userId: String): RepositoryResult<Boolean> {
        val result = request("rpc/admin_remove_member_from_channel", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_user_id", userId).put("p_reason", JSONObject.NULL))
        return if (result.isSuccess) RepositoryResult(value = result.value?.trim()?.equals("true", true) == true)
        else RepositoryResult(error = result.error)
    }

    fun adminRestoreMemberToChannel(token: String, channelId: String, userId: String): RepositoryResult<Boolean> {
        val result = request("rpc/admin_restore_member_to_channel", token, "POST",
            JSONObject().put("p_channel_id", channelId).put("p_user_id", userId))
        return if (result.isSuccess) RepositoryResult(value = result.value?.trim()?.equals("true", true) == true)
        else RepositoryResult(error = result.error)
    }

}
