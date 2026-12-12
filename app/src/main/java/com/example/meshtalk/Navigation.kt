package com.example.meshtalk

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.meshtalk.mesh.MeshService
import com.example.meshtalk.ui.screens.ChatScreen
import com.example.meshtalk.ui.screens.CreateGroupScreen
import com.example.meshtalk.ui.screens.HomeScreen
import com.example.meshtalk.ui.screens.PermissionScreen
import com.example.meshtalk.ui.screens.SettingsScreen
import com.example.meshtalk.ui.viewmodels.ChatViewModel
import com.example.meshtalk.ui.viewmodels.CreateGroupViewModel
import com.example.meshtalk.ui.viewmodels.HomeViewModel
import com.example.meshtalk.ui.viewmodels.SettingsViewModel

@Composable
fun MainNavigation(meshService: MeshService?) {
    val backStack = rememberNavBackStack(Permissions)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Permissions> {
                PermissionScreen(
                    onAllGranted = {
                        meshService?.restartMesh()
                        backStack.clear()
                        backStack.add(Home)
                    },
                    modifier = Modifier.safeDrawingPadding()
                )
            }

            entry<Home> {
                val viewModel: HomeViewModel = hiltViewModel()
                LaunchedEffect(meshService) {
                    meshService?.restartMesh()
                }
                HomeScreen(
                    viewModel = viewModel,
                    onGroupClick = { groupId ->
                        backStack.add(Chat(groupId))
                    },
                    onCreateGroup = {
                        backStack.add(CreateGroup)
                    },
                    onSettings = {
                        backStack.add(Settings)
                    }
                )
            }

            entry<Chat> { chat ->
                val viewModel: ChatViewModel = hiltViewModel()
                ChatScreen(
                    viewModel = viewModel,
                    groupId = chat.groupId,
                    meshService = meshService,
                    onBack = { backStack.removeLastOrNull() },
                    onInfo = { /* TODO: group info screen */ }
                )
            }

            entry<CreateGroup> {
                val viewModel: CreateGroupViewModel = hiltViewModel()
                CreateGroupScreen(
                    viewModel = viewModel,
                    onBack = { backStack.removeLastOrNull() },
                    onGroupCreated = { groupId ->
                        backStack.removeLastOrNull()
                        backStack.add(Chat(groupId))
                    }
                )
            }

            entry<Settings> {
                val viewModel: SettingsViewModel = hiltViewModel()
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
