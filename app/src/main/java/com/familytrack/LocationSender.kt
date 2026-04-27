package com.familytrack

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class LocationSender {
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun send(payload: LocationPayload, queue: OfflineQueue): Boolean {
        flushQueue(queue)

        val sent = postWithRetries(payload)
        if (!sent) {
            queue.enqueue(payload)
        }
        return sent
    }

    private suspend fun flushQueue(queue: OfflineQueue) {
        val pending = queue.dequeueAll()
        if (pending.isEmpty()) return

        queue.clear()
        pending.forEach { queuedPayload ->
            runCatching {
                if (!postWithRetries(queuedPayload)) {
                    queue.enqueue(queuedPayload)
                }
            }
        }
    }

    private suspend fun postWithRetries(payload: LocationPayload): Boolean {
        repeat(Config.MAX_RETRIES) { attempt ->
            if (post(payload)) {
                return true
            }

            val isLastAttempt = attempt == Config.MAX_RETRIES - 1
            if (!isLastAttempt) {
                delay(1_000L shl attempt)
            }
        }
        return false
    }

    private suspend fun post(payload: LocationPayload): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = gson.toJson(payload).toRequestBody(JSON)
            val request = Request.Builder()
                .url(Config.WEBHOOK_URL)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        }.getOrDefault(false)
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
