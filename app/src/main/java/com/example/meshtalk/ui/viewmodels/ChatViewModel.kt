package com.example.meshtalk.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val currentGroupId = MutableStateFlow<String?>(null)

    val group: StateFlow<GroupEntity?> = currentGroupId
        .filterNotNull()
        .flatMapLatest { chatRepository.getGroup(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val secretKeyFlow = group
        .map { it?.secretKey }
        .distinctUntilChanged()

    val messages: StateFlow<List<MessageEntity>> = currentGroupId
        .filterNotNull()
        .flatMapLatest { id ->
            combine(chatRepository.getMessagesForGroup(id), secretKeyFlow) { rawMsgs, secretKey ->
                withContext(Dispatchers.Default) {
                    rawMsgs.map { msg ->
                        msg.copy(content = chatRepository.decryptPayload(msg.content, secretKey))
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loadGroup(targetGroupId: String) {
        if (currentGroupId.value != targetGroupId) {
            currentGroupId.value = targetGroupId
        }
        viewModelScope.launch {
            chatRepository.markGroupRead(targetGroupId)
        }
    }

    fun setChatVisible(visible: Boolean, targetGroupId: String) {
        if (visible) {
            chatRepository.activeGroupId = targetGroupId
        } else if (chatRepository.activeGroupId == targetGroupId) {
            chatRepository.activeGroupId = null
        }
    }

    fun updateSecretKey(newKey: String) {
        val id = currentGroupId.value ?: return
        viewModelScope.launch {
            chatRepository.updateGroupSecretKey(id, newKey)
        }
    }

    override fun onCleared() {
        val id = currentGroupId.value
        if (id != null && chatRepository.activeGroupId == id) {
            chatRepository.activeGroupId = null
        }
        super.onCleared()
    }
}
