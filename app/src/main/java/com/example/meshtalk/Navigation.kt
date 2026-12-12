package com.example.meshtalk

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import kotlinx.coroutines.flow.flowOf
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.meshtalk.mesh.MeshService
import com.example.meshtalk.mesh.MeshStatus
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
    val context = LocalContext.current
    val initialRoute = remember {
        if (MeshService.hasPermissions(context)) Home else Permissions
    }
    val backStack = rememberNavBackStack(initialRoute)
    val meshStatusFlow = remember(meshService) {
        meshService?.meshStatus ?: flowOf(MeshStatus.DISCONNECTED)
    }
    val meshStatus by meshStatusFlow.collectAsState(initial = MeshStatus.DISCONNECTED)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<Permissions> {
                PermissionScreen(
                    onAllGranted = {
                        MeshService.startService(context)
                        meshService?.restartMesh()
                        backStack.clear()
                        backStack.add(Home)
                    },
                    modifier = Modifier.safeDrawingPadding()
                )
            }

            entry<Home> {
                val viewModel: HomeViewModel = hiltViewModel()
                HomeScreen(
                    viewModel = viewModel,
                    meshStatus = meshStatus,
                    onGroupClick = { groupId -> backStack.add(Chat(groupId)) },
                    onCreateGroup = { backStack.add(CreateGroup) },
                    onSettings = { backStack.add(Settings) }
                )
            }

            entry<Chat> { chat ->
                val viewModel: ChatViewModel = hiltViewModel()
                ChatScreen(
                    viewModel = viewModel,
                    groupId = chat.groupId,
                    meshService = meshService,
                    onBack = { backStack.removeLastOrNull() }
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
                    onDisplayNameChanged = { meshService?.restartMesh() },
                    onBack = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
