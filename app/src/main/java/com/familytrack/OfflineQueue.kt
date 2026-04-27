package com.familytrack

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class OfflineQueue(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<LocationPayload>>() {}.type

    @Synchronized
    fun enqueue(payload: LocationPayload) {
        val queue = dequeueAll().toMutableList()
        queue.add(payload)
        prefs.edit()
            .putString(KEY_QUEUE, gson.toJson(queue))
            .apply()
    }

    @Synchronized
    fun dequeueAll(): List<LocationPayload> {
        val json = prefs.getString(KEY_QUEUE, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<LocationPayload>>(json, listType)
        }.getOrNull().orEmpty()
    }

    @Synchronized
    fun clear() {
        prefs.edit()
            .remove(KEY_QUEUE)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "offline_queue"
        const val KEY_QUEUE = "queue"
    }
}
