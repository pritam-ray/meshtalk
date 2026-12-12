package com.example.meshtalk.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meshtalk.database.entity.PeerEntity
import com.example.meshtalk.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _displayName = MutableStateFlow(chatRepository.getDisplayName())
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    val deviceId: String = chatRepository.getDeviceId()
    val fingerprint: String = chatRepository.getFingerprint()

    val allPeers: StateFlow<List<PeerEntity>> = chatRepository.getAllPeers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connectedPeers: StateFlow<List<PeerEntity>> = chatRepository.getConnectedPeers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateDisplayName(name: String): Boolean {
        val clean = name.trim().take(32)
        if (clean.isEmpty() || clean == _displayName.value) return false
        chatRepository.setDisplayName(clean)
        _displayName.value = clean
        return true
    }
}
