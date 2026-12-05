package dev.foldbar.remind

import kotlinx.serialization.Serializable

@Serializable
data class Reminder(val id: Long, val text: String, val atEpochMillis: Long)
