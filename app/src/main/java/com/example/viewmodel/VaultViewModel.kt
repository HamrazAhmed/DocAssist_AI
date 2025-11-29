package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAiService
import com.example.data.local.BillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.LabResultEntity
import com.example.data.local.ReceiptEntity
import com.example.data.model.DocType
import com.example.data.repository.VaultRepository
import com.example.engine.LockMethod
import com.example.engine.LockTimeout
import com.example.engine.SearchEngine
import com.example.engine.SearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(application: Application) : AndroidViewModel(application) {
    val repository = VaultRepository(application)

    val documents: StateFlow<List<DocumentEntity>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val receipts: StateFlow<List<ReceiptEntity>> = repository.allReceipts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDocId = MutableStateFlow<String?>(null)
    val selectedDocId: StateFlow<String?> = _selectedDocId.asStateFlow()

    val selectedDocument: StateFlow<DocumentEntity?> = _selectedDocId
        .flatMapLatest { id -> if (id != null) repository.getDocumentFlow(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedBill: StateFlow<BillEntity?> = _selectedDocId
        .flatMapLatest { id -> if (id != null) repository.getBillFlow(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedReceipt: StateFlow<ReceiptEntity?> = _selectedDocId
        .flatMapLatest { id -> if (id != null) repository.getReceiptFlow(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedLabResults: StateFlow<List<LabResultEntity>> = _selectedDocId
        .flatMapLatest { id -> if (id != null) repository.getLabResults(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = _selectedDocId
        .flatMapLatest { id -> if (id != null) repository.getChatMessages(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val searchResults: StateFlow<List<SearchResult>> = _searchResults.asStateFlow()

    // Processing status indicator
    private val _processingMessage = MutableStateFlow<String?>(null)
    val processingMessage: StateFlow<String?> = _processingMessage.asStateFlow()

    // App Lock state
    private val _isLocked = MutableStateFlow(repository.securityManager.shouldPromptLock())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    // Connectivity state
    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    init {
        // Monitor network
        setupNetworkMonitoring(application)

        // Seed initial documents if vault is empty
        viewModelScope.launch {
            repository.seedInitialDataIfEmpty()
        }
    }

    private fun setupNetworkMonitoring(context: Application) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(active)
        _isOffline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOffline.value = false
            }

            override fun onLost(network: Network) {
                _isOffline.value = true
            }
        })
    }

    fun selectDocument(id: String) {
        _selectedDocId.value = id
        repository.securityManager.recordUserActivity()
    }

    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
        if (q.isBlank()) {
            _searchResults.value = emptyList()
        } else {
            _searchResults.value = SearchEngine.search(documents.value, receipts.value, q)
        }
    }

    fun processNewDocument(
        name: String,
        bitmap: Bitmap?,
        forcedType: DocType? = null,
        onDone: (DocumentEntity) -> Unit
    ) {
        viewModelScope.launch {
            _processingMessage.value = "Reading document with OCR..."
            val doc = repository.processAndSaveDocument(name, bitmap, forcedType)
            _processingMessage.value = "Analyzing with AI..."
            _selectedDocId.value = doc.id
            _processingMessage.value = null
            onDone(doc)
        }
    }

    fun sendChatMessage(question: String) {
        val doc = selectedDocument.value ?: return
        viewModelScope.launch {
            repository.sendChatMessage(
                docId = doc.id,
                question = question,
                docType = doc.docType,
                ocrText = doc.ocrText
            )
        }
    }

    fun explainSnippet(snippet: String, onResult: (String) -> Unit) {
        val doc = selectedDocument.value
        viewModelScope.launch {
            val result = GeminiAiService.explainSelection(snippet, doc?.ocrText ?: "")
            onResult(result.getOrDefault("\"$snippet\" is recorded in your document."))
        }
    }

    fun updateNotes(docId: String, notes: String, tags: String, category: String) {
        viewModelScope.launch {
            repository.updateDocumentNotes(docId, notes, tags, category)
        }
    }

    fun toggleFavorite(docId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(docId)
        }
    }

    fun deleteDocument(docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(docId)
            if (_selectedDocId.value == docId) {
                _selectedDocId.value = null
            }
        }
    }

    fun saveReceipt(receipt: ReceiptEntity) {
        viewModelScope.launch {
            repository.saveReceipt(receipt)
        }
    }

    // App Lock & Auth
    fun verifyPin(pin: String): Boolean {
        val success = repository.securityManager.verifyPin(pin)
        if (success) {
            _isLocked.value = false
        }
        return success
    }

    fun unlockWithBiometric() {
        repository.securityManager.unlockWithBiometric()
        _isLocked.value = false
    }

    fun lockNow() {
        repository.securityManager.lockNow()
        _isLocked.value = true
    }

    fun configureAppLock(enabled: Boolean, method: LockMethod, timeout: LockTimeout, pin: String? = null) {
        if (enabled && pin != null) {
            repository.securityManager.setPin(pin)
        }
        repository.securityManager.isLockEnabled = enabled
        repository.securityManager.lockMethod = method
        repository.securityManager.lockTimeout = timeout
    }

    fun saveSession(email: String, name: String, localOnly: Boolean) {
        repository.syncManager.saveSession(email, name, localOnly)
    }

    fun signOut() {
        repository.syncManager.signOut(keepData = true)
    }

    fun onResumeActivity() {
        repository.securityManager.onAppResume()
        _isLocked.value = repository.securityManager.shouldPromptLock()
    }
}
