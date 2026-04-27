package com.familytrack

data class LocationPayload(
    val user_id: Long,
    val email: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy_m: Int,
    val timestamp: String
)
