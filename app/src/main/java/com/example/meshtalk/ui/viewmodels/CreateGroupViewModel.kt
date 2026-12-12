package com.example.meshtalk.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _navigationEvent = MutableSharedFlow<GroupEntity>(extraBufferCapacity = 1)
    val navigationEvent: SharedFlow<GroupEntity> = _navigationEvent.asSharedFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun createGroup(name: String, description: String, type: String, secretKey: String? = null) {
        if (name.isBlank()) {
            _error.value = "Group name cannot be empty"
            return
        }
        viewModelScope.launch {
            try {
                val group = chatRepository.createGroup(name, description, type, secretKey)
                _navigationEvent.emit(group)
            } catch (e: Exception) {
                _error.value = "Failed to create group: ${e.message}"
            }
        }
    }

    fun joinGroup(joinCode: String, secretKey: String? = null) {
        if (joinCode.length < 6) {
            _error.value = "Join code must be 6 characters"
            return
        }
        viewModelScope.launch {
            try {
                val code = joinCode.uppercase()
                val group = chatRepository.joinGroupByCode(code, secretKey)
                if (group != null) {
                    _navigationEvent.emit(group)
                } else {
                    val newGroup = chatRepository.joinGroupDirect(
                        groupId = code,
                        groupName = "Group $code",
                        joinCode = code,
                        secretKey = secretKey
                    )
                    _navigationEvent.emit(newGroup)
                }
            } catch (e: Exception) {
                _error.value = "Failed to join group: ${e.message}"
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun resetState() {
        _error.value = null
    }
}
