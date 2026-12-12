package com.wasl.social

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID

internal data class WaslCachedMessage(
    val localId: String,
    val serverId: String?,
    val senderId: String,
    val recipientId: String,
    val content: String,
    val createdAt: String,
    val status: String
)

internal data class WaslCachedPeer(
    val id: String,
    val username: String,
    val fullName: String,
    val avatarUrl: String?,
    val lastMessage: String,
    val lastMessageAt: String
) {
    fun asUser() = WaslUser(id, username, fullName, avatarUrl)
}

internal class WaslLocalStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "wasl_offline.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE api_cache(
              owner_id TEXT NOT NULL, cache_key TEXT NOT NULL, payload TEXT NOT NULL,
              updated_at INTEGER NOT NULL, PRIMARY KEY(owner_id, cache_key)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE direct_messages(
              owner_id TEXT NOT NULL, peer_id TEXT NOT NULL, local_id TEXT NOT NULL,
              server_id TEXT, sender_id TEXT NOT NULL, recipient_id TEXT NOT NULL,
              content TEXT NOT NULL, created_at TEXT NOT NULL, status TEXT NOT NULL,
              PRIMARY KEY(owner_id, local_id)
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX direct_messages_server_uidx ON direct_messages(owner_id, server_id) WHERE server_id IS NOT NULL")
        db.execSQL("CREATE INDEX direct_messages_peer_time_idx ON direct_messages(owner_id, peer_id, created_at)")
        db.execSQL("""
            CREATE TABLE chat_peers(
              owner_id TEXT NOT NULL, peer_id TEXT NOT NULL, username TEXT NOT NULL DEFAULT '',
              full_name TEXT NOT NULL DEFAULT '', avatar_url TEXT, last_message TEXT NOT NULL DEFAULT '',
              last_message_at TEXT NOT NULL DEFAULT '', PRIMARY KEY(owner_id, peer_id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE sync_cursors(
              owner_id TEXT NOT NULL, scope TEXT NOT NULL, cursor TEXT NOT NULL,
              PRIMARY KEY(owner_id, scope)
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun cachedResponse(ownerId: String, key: String): String? =
        readableDatabase.query("api_cache", arrayOf("payload"), "owner_id=? AND cache_key=?",
            arrayOf(ownerId, key), null, null, null).use { if (it.moveToFirst()) it.getString(0) else null }

    fun cacheResponse(ownerId: String, key: String, payload: String) {
        val values = ContentValues().apply {
            put("owner_id", ownerId); put("cache_key", key); put("payload", payload)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("api_cache", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        writableDatabase.delete("api_cache", "updated_at < ?", arrayOf((System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000).toString()))
    }

    fun getCursor(ownerId: String, scope: String): String? =
        readableDatabase.query("sync_cursors", arrayOf("cursor"), "owner_id=? AND scope=?",
            arrayOf(ownerId, scope), null, null, null).use { if (it.moveToFirst()) it.getString(0) else null }

    fun setCursor(ownerId: String, scope: String, cursor: String) {
        val values = ContentValues().apply { put("owner_id", ownerId); put("scope", scope); put("cursor", cursor) }
        writableDatabase.insertWithOnConflict("sync_cursors", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun savePeer(ownerId: String, peer: WaslUser) {
        val db = writableDatabase
        val exists = db.query("chat_peers", arrayOf("peer_id"), "owner_id=? AND peer_id=?",
            arrayOf(ownerId, peer.id), null, null, null).use { it.moveToFirst() }
        val values = ContentValues().apply {
            put("owner_id", ownerId); put("peer_id", peer.id)
            put("username", peer.username); put("full_name", peer.fullName)
            if (peer.avatarUrl == null) putNull("avatar_url") else put("avatar_url", peer.avatarUrl)
        }
        if (exists) db.update("chat_peers", values, "owner_id=? AND peer_id=?", arrayOf(ownerId, peer.id))
        else db.insert("chat_peers", null, values)
    }

    fun saveMessage(
        ownerId: String, peerId: String, localId: String, serverId: String?,
        senderId: String, recipientId: String, content: String, createdAt: String, status: String
    ) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("owner_id", ownerId); put("peer_id", peerId); put("local_id", localId)
            if (serverId == null) putNull("server_id") else put("server_id", serverId)
            put("sender_id", senderId); put("recipient_id", recipientId)
            put("content", content); put("created_at", createdAt); put("status", status)
        }
        db.insertWithOnConflict("direct_messages", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        val peerValues = ContentValues().apply {
            put("owner_id", ownerId); put("peer_id", peerId)
            put("last_message", content); put("last_message_at", createdAt)
        }
        val where = "owner_id=? AND peer_id=?"
        val updated = db.update("chat_peers", peerValues, "${where} AND (last_message_at='' OR last_message_at<=?)", arrayOf(ownerId, peerId, createdAt))
        if (updated == 0) db.insertWithOnConflict("chat_peers", null, peerValues, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun messages(ownerId: String, peerId: String): List<WaslCachedMessage> {
        val result = mutableListOf<WaslCachedMessage>()
        readableDatabase.query("direct_messages",
            arrayOf("local_id", "server_id", "sender_id", "recipient_id", "content", "created_at", "status"),
            "owner_id=? AND peer_id=?", arrayOf(ownerId, peerId), null, null, "created_at ASC, rowid ASC"
        ).use { c ->
            while (c.moveToNext()) result += WaslCachedMessage(
                c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getString(5), c.getString(6)
            )
        }
        return result
    }

    fun peers(ownerId: String): List<WaslCachedPeer> {
        val result = mutableListOf<WaslCachedPeer>()
        readableDatabase.query("chat_peers",
            arrayOf("peer_id", "username", "full_name", "avatar_url", "last_message", "last_message_at"),
            "owner_id=?", arrayOf(ownerId), null, null, "last_message_at DESC"
        ).use { c ->
            while (c.moveToNext()) result += WaslCachedPeer(
                c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)
            )
        }
        return result
    }

    fun latestServerTime(ownerId: String, peerId: String? = null): String? {
        val where = if (peerId == null) "owner_id=? AND status='sent'" else "owner_id=? AND peer_id=? AND status='sent'"
        val args = if (peerId == null) arrayOf(ownerId) else arrayOf(ownerId, peerId)
        return readableDatabase.rawQuery("SELECT MAX(created_at) FROM direct_messages WHERE $where", args).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
        }
    }

    fun pending(ownerId: String): List<WaslCachedMessage> {
        val result = mutableListOf<WaslCachedMessage>()
        readableDatabase.query("direct_messages",
            arrayOf("local_id", "server_id", "sender_id", "recipient_id", "content", "created_at", "status"),
            "owner_id=? AND status='pending'", arrayOf(ownerId), null, null, "created_at ASC"
        ).use { c ->
            while (c.moveToNext()) result += WaslCachedMessage(
                c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getString(5), c.getString(6)
            )
        }
        return result
    }

    fun markSent(ownerId: String, localId: String, serverCreatedAt: String?) {
        val values = ContentValues().apply {
            put("server_id", localId); put("status", "sent")
            if (!serverCreatedAt.isNullOrBlank()) put("created_at", serverCreatedAt)
        }
        writableDatabase.update("direct_messages", values, "owner_id=? AND local_id=?", arrayOf(ownerId, localId))
    }

    fun clearOwner(ownerId: String) {
        val db = writableDatabase
        listOf("api_cache", "direct_messages", "chat_peers", "sync_cursors").forEach { table ->
            db.delete(table, "owner_id=?", arrayOf(ownerId))
        }
    }
}

internal fun isWaslNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

internal fun enqueueWaslOutbox(context: Context) {
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val request = OneTimeWorkRequestBuilder<WaslOutboxWorker>().setConstraints(constraints).build()
    WorkManager.getInstance(context).enqueueUniqueWork("wasl-direct-message-outbox",
        ExistingWorkPolicy.KEEP, request)
}

internal class WaslOutboxWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("wasl_session", 0)
        val ownerId = prefs.getString("user_id", null).orEmpty()
        if (ownerId.isBlank()) return@withContext Result.success()
        val store = WaslLocalStore(applicationContext)
        try {
            store.pending(ownerId).forEach { message ->
                val body = JSONObject().put("id", message.localId)
                    .put("sender_id", message.senderId).put("recipient_id", message.recipientId)
                    .put("content", message.content)
                val response = apiRequestWithSessionRefresh(
                    applicationContext, "/rest/v1/messages?on_conflict=id", "POST", body,
                    "resolution=ignore-duplicates,return=representation"
                )
                val rows = runCatching { JSONArray(response) }.getOrNull()
                val serverTime = rows?.optJSONObject(0)?.optString("created_at")
                store.markSent(ownerId, message.localId, serverTime)
            }
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

internal suspend fun syncRecentDirectChats(context: Context, ownerId: String): List<WaslCachedPeer> =
    withContext(Dispatchers.IO) {
        val store = WaslLocalStore(context)
        val cursor = store.getCursor(ownerId, "direct-all")
        val encodedCursor = cursor?.let { "&created_at=gt." + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        val base = "/rest/v1/messages?select=id,sender_id,recipient_id,content,created_at&or=(sender_id.eq.$ownerId,recipient_id.eq.$ownerId)$encodedCursor&order=created_at.${if (cursor == null) "desc" else "asc"}&limit=500"
        val rows = JSONArray(apiGetWithSessionRefresh(context, base))
        val peerIds = linkedSetOf<String>()
        var newest = cursor.orEmpty()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val sender = row.optString("sender_id")
            val recipient = row.optString("recipient_id")
            val peer = if (sender == ownerId) recipient else sender
            if (peer.isBlank() || peer == ownerId) continue
            peerIds += peer
            val id = row.optString("id")
            val created = row.optString("created_at")
            store.saveMessage(ownerId, peer, id, id, sender, recipient,
                row.optString("content"), created, "sent")
            if (created > newest) newest = created
        }
        if (newest.isBlank()) newest = java.time.Instant.now().toString()
        store.setCursor(ownerId, "direct-all", newest)
        if (peerIds.isNotEmpty()) {
            val ids = peerIds.joinToString(",")
            val profiles = JSONArray(apiGetWithSessionRefresh(context,
                "/rest/v1/profiles?select=id,username,full_name,avatar_url&id=in.($ids)"))
            for (i in 0 until profiles.length()) {
                val p = profiles.optJSONObject(i) ?: continue
                store.savePeer(ownerId, WaslUser(p.optString("id"), p.optString("username"),
                    p.optString("full_name"), p.optString("avatar_url").takeIf { it.isNotBlank() }))
            }
        }
        store.peers(ownerId)
    }

internal suspend fun syncDirectConversation(context: Context, ownerId: String, peerId: String) =
    withContext(Dispatchers.IO) {
        val store = WaslLocalStore(context)
        val scope = "direct:$peerId"
        val cursor = store.getCursor(ownerId, scope)
        val mine = URLEncoder.encode(ownerId, "UTF-8")
        val peer = URLEncoder.encode(peerId, "UTF-8")
        val filter = "or=(and(sender_id.eq.$mine,recipient_id.eq.$peer),and(sender_id.eq.$peer,recipient_id.eq.$mine))"
        val since = cursor?.let { "&created_at=gt." + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        val rows = JSONArray(apiGetWithSessionRefresh(context,
            "/rest/v1/messages?select=id,sender_id,recipient_id,content,created_at&$filter$since&order=created_at.${if (cursor == null) "desc" else "asc"}&limit=300"))
        var newest = cursor.orEmpty()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.optString("id")
            val created = row.optString("created_at")
            store.saveMessage(ownerId, peerId, id, id, row.optString("sender_id"),
                row.optString("recipient_id"), row.optString("content"), created, "sent")
            if (created > newest) newest = created
        }
        if (newest.isBlank()) newest = java.time.Instant.now().toString()
        store.setCursor(ownerId, scope, newest)
    }
