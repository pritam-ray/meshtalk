package com.example.meshtalk.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _groupId = MutableStateFlow("")
    val groupId: StateFlow<String> = _groupId.asStateFlow()

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _messages.asStateFlow()

    private val _group = MutableStateFlow<GroupEntity?>(null)
    val group: StateFlow<GroupEntity?> = _group.asStateFlow()

    private var groupJob: Job? = null
    private var messageJob: Job? = null

    fun loadGroup(targetGroupId: String) {
        if (_groupId.value == targetGroupId && groupJob?.isActive == true) return
        _groupId.value = targetGroupId

        groupJob?.cancel()
        messageJob?.cancel()

        groupJob = viewModelScope.launch {
            chatRepository.getGroup(targetGroupId).collect { g ->
                _group.value = g
                startObservingMessages(targetGroupId, g?.secretKey)
            }
        }

        viewModelScope.launch {
            chatRepository.markGroupRead(targetGroupId)
        }
    }

    private fun startObservingMessages(targetGroupId: String, secretKey: String?) {
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            chatRepository.getMessagesForGroup(targetGroupId).collect { rawMsgs ->
                val decryptedList = rawMsgs.map { msg ->
                    msg.copy(content = chatRepository.decryptPayload(msg.content, secretKey))
                }
                _messages.value = decryptedList
            }
        }
    }

    fun updateSecretKey(newKey: String) {
        val currentId = _groupId.value
        if (currentId.isNotBlank()) {
            viewModelScope.launch {
                chatRepository.updateGroupSecretKey(currentId, newKey)
            }
        }
    }
}
