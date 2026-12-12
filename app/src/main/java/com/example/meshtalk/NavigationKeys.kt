package com.example.meshtalk

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Navigation route keys implementing NavKey for Navigation 3
@Serializable
data object Permissions : NavKey

@Serializable
data object Home : NavKey

@Serializable
data object CreateGroup : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data class Chat(val groupId: String) : NavKey

@Serializable
data class GroupInfo(val groupId: String) : NavKey
