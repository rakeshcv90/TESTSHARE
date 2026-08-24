package com.example.data.model

data class PeerDevice(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int = 8888,
    val avatarColor: Long = 0xFF00C6FF,
    val deviceType: String = "Android",
    val signalStrength: Int = 95,
    val isOnline: Boolean = true
)
