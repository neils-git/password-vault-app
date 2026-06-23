package com.example.ui.viewmodel

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.crypto.CryptoManager
import com.example.data.db.VaultDatabase
import com.example.data.io.BackupManager
import com.example.data.model.DecryptedVaultEntry
import com.example.data.model.VaultEntry
import com.example.data.prefs.SecurityPrefs
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: VaultRepository
    private val prefs = SecurityPrefs(application)

    // UI States
    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _hasMasterPassword = MutableStateFlow(false)
    val hasMasterPassword: StateFlow<Boolean> = _hasMasterPassword.asStateFlow()

    private val _rawEntries = MutableStateFlow<List<VaultEntry>>(emptyList())
    
    private val _decryptedEntries = MutableStateFlow<List<DecryptedVaultEntry>>(emptyList())
    val decryptedEntries: StateFlow<List<DecryptedVaultEntry>> = _decryptedEntries.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _syncStatus = MutableStateFlow("Idle")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(0L)
    val lastSyncTime: StateFlow<Long> = _lastSyncTime.asStateFlow()

    private val _themeMode = MutableStateFlow("SYSTEM")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(false)
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _admobBannerId = MutableStateFlow("")
    val admobBannerId: StateFlow<String> = _admobBannerId.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    // Transient cached master password key for biometric simulation fallback
    private var cachedMasterPasswordKey: String? = null

    init {
        val database = VaultDatabase.getDatabase(application)
        repository = VaultRepository(database.vaultDao())
        
        _hasMasterPassword.value = prefs.hasMasterPassword()
        _isBiometricEnabled.value = prefs.isBiometricEnabled()
        _admobBannerId.value = prefs.getAdmobBannerId()
        _themeMode.value = prefs.getThemeMode()
        _lastSyncTime.value = prefs.getLastSyncTime()

        // Read entries reactively from repository
        viewModelScope.launch {
            repository.allEntries.collect { entries ->
                _rawEntries.value = entries
                if (CryptoManager.hasSession()) {
                    decryptAndLoadEntries()
                }
            }
        }
    }

    /**
     * Registers a new Master Password.
     */
    fun registerMasterPassword(password: String): Boolean {
        if (password.length < 6) {
            _errorMessage.value = "Master password must be at least 6 characters long."
            return false
        }
        return try {
            val salt = CryptoManager.generateSalt()
            val key = CryptoManager.deriveKey(password, salt)
            
            // Encrypt constant string to verify password correctness later
            val verification = CryptoManager.encryptWithKey("SafeVaultVerified", key)
            
            val saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            
            prefs.saveCredentials(saltBase64, verification)
            CryptoManager.setSessionKey(key)
            
            // Cache master password string securely (in-memory) for biometric session restoration
            cachedMasterPasswordKey = password
            
            _hasMasterPassword.value = true
            _isLocked.value = false
            
            _successMessage.value = "Vault initialized successfully!"
            decryptAndLoadEntries()
            true
        } catch (e: Exception) {
            _errorMessage.value = "Initialization failed: ${e.message}"
            false
        }
    }

    /**
     * Authenticates using the Master Password.
     */
    fun loginWithMasterPassword(password: String): Boolean {
        val saltBase64 = prefs.getSalt() ?: return false
        val verificationBase64 = prefs.getVerification() ?: return false
        
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val key = CryptoManager.deriveKey(password, salt)
            val decrypted = CryptoManager.decryptWithKey(verificationBase64, key)
            
            if (decrypted == "SafeVaultVerified") {
                CryptoManager.setSessionKey(key)
                cachedMasterPasswordKey = password
                _isLocked.value = false
                decryptAndLoadEntries()
                true
            } else {
                _errorMessage.value = "Invalid master password. Please try again."
                false
            }
        } catch (e: Exception) {
            _errorMessage.value = "Authentication error. Incorrect password or corrupted configuration."
            false
        }
    }

    /**
     * Authenticates using Simulated or Native Biometrics.
     */
    fun loginWithBiometrics(): Boolean {
        if (!prefs.isBiometricEnabled()) {
            _errorMessage.value = "Biometric authentication is not enabled."
            return false
        }
        val cachedPassword = cachedMasterPasswordKey
        if (cachedPassword != null) {
            return loginWithMasterPassword(cachedPassword)
        } else {
            // Fallback: If cached key is cleared (app process restarted), we prompt for master password
            _errorMessage.value = "Please enter your master password to unlock vault after application restart."
            return false
        }
    }

    /**
     * Decrypts all database entries using the active session key and stores them in memory.
     */
    private fun decryptAndLoadEntries() {
        viewModelScope.launch(Dispatchers.Default) {
            val decrypted = _rawEntries.value.map {
                DecryptedVaultEntry.fromEncrypted(it)
            }
            _decryptedEntries.value = decrypted
        }
    }

    /**
     * Sets the Search Query.
     */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /**
     * Filters entries by Category.
     */
    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    /**
     * Locks the vault, clearing the key session from memory.
     */
    fun lockVault() {
        CryptoManager.clearSessionKey()
        _decryptedEntries.value = emptyList()
        _isLocked.value = true
        _successMessage.value = "Vault locked."
    }

    /**
     * Adds or Updates a Vault Entry.
     */
    fun saveEntry(entry: DecryptedVaultEntry) {
        viewModelScope.launch {
            if (!CryptoManager.hasSession()) {
                _errorMessage.value = "Security session expired. Please unlock first."
                return@launch
            }
            try {
                val encrypted = entry.toEncrypted()
                if (entry.id == 0) {
                    repository.insertEntry(encrypted)
                    _successMessage.value = "Entry saved successfully."
                } else {
                    repository.updateEntry(encrypted)
                    _successMessage.value = "Entry updated successfully."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Failed to save entry: ${e.message}"
            }
        }
    }

    /**
     * Deletes a Vault Entry by ID.
     */
    fun deleteEntry(id: Int) {
        viewModelScope.launch {
            try {
                repository.deleteEntryById(id)
                _successMessage.value = "Entry deleted."
            } catch (e: Exception) {
                _errorMessage.value = "Failed to delete: ${e.message}"
            }
        }
    }

    /**
     * Toggles the Favorite status.
     */
    fun toggleFavorite(entry: DecryptedVaultEntry) {
        val updated = entry.copy(isFavorite = !entry.isFavorite)
        saveEntry(updated)
    }

    /**
     * Updates local theme configurations.
     */
    fun setThemeMode(mode: String) {
        prefs.setThemeMode(mode)
        _themeMode.value = mode
    }

    /**
     * Enables or disables biometric authentication.
     */
    fun setBiometricEnabled(enabled: Boolean) {
        prefs.setBiometricEnabled(enabled)
        _isBiometricEnabled.value = enabled
        if (enabled && cachedMasterPasswordKey == null) {
            _successMessage.value = "Biometrics configured. Ensure you enter master password once."
        }
    }

    /**
     * Updates AdMob Banner Ad ID link.
     */
    fun setAdmobBannerId(id: String) {
        val cleanId = id.trim()
        prefs.setAdmobBannerId(cleanId)
        _admobBannerId.value = cleanId
        _successMessage.value = "AdMob Link Updated."
    }

    /**
     * Triggers offline-first data synchronization simulation.
     */
    fun triggerSync() {
        viewModelScope.launch {
            _syncStatus.value = "Syncing..."
            withContext(Dispatchers.IO) {
                // Simulate network latency / backup comparison sync
                Thread.sleep(1500)
            }
            val time = System.currentTimeMillis()
            prefs.setLastSyncTime(time)
            _lastSyncTime.value = time
            _syncStatus.value = "Sync Successful"
            _successMessage.value = "Data synchronized safely!"
        }
    }

    /**
     * Exports all decrypted entries to CSV format.
     */
    fun getCsvExportString(): String {
        return BackupManager.exportToCsv(_decryptedEntries.value)
    }

    /**
     * Exports all decrypted entries to JSON format.
     */
    fun getJsonExportString(): String {
        return BackupManager.exportToJson(_decryptedEntries.value)
    }

    /**
     * Creates an encrypted backup string of the database.
     */
    fun getEncryptedBackupString(): String? {
        val salt = prefs.getSalt()
        val verification = prefs.getVerification()
        if (salt == null || verification == null) {
            _errorMessage.value = "Security keys not initialized."
            return null
        }
        return BackupManager.createEncryptedBackupString(_rawEntries.value, salt, verification)
    }

    /**
     * Restores the database from an encrypted backup string.
     */
    fun restoreFromBackupString(backupString: String): Boolean {
        return try {
            val backupData = BackupManager.parseEncryptedBackup(backupString)
            
            // Confirm master password verification
            val localVerification = prefs.getVerification()
            if (localVerification != null && localVerification != backupData.verificationBase64) {
                // The master password of the backup is different!
                _errorMessage.value = "Backup file is encrypted with a different master password."
                return false
            }
            
            // Restore entries
            viewModelScope.launch {
                repository.deleteAllEntries()
                for (entry in backupData.entries) {
                    repository.insertEntry(entry)
                }
                _successMessage.value = "Successfully restored ${backupData.entries.size} entries!"
                decryptAndLoadEntries()
            }
            true
        } catch (e: Exception) {
            _errorMessage.value = e.message ?: "Failed to restore backup."
            false
        }
    }

    /**
     * Clears error messages.
     */
    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * Clears success messages.
     */
    fun clearSuccess() {
        _successMessage.value = null
    }
}
