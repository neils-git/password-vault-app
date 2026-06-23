package com.example.data.repository

import com.example.data.db.VaultDao
import com.example.data.model.VaultEntry
import kotlinx.coroutines.flow.Flow

class VaultRepository(private val vaultDao: VaultDao) {

    val allEntries: Flow<List<VaultEntry>> = vaultDao.getAllEntries()

    suspend fun insertEntry(entry: VaultEntry): Long {
        return vaultDao.insertEntry(entry)
    }

    suspend fun updateEntry(entry: VaultEntry) {
        vaultDao.updateEntry(entry)
    }

    suspend fun deleteEntryById(id: Int) {
        vaultDao.deleteEntryById(id)
    }

    suspend fun getEntryById(id: Int): VaultEntry? {
        return vaultDao.getEntryById(id)
    }

    suspend fun deleteAllEntries() {
        vaultDao.deleteAllEntries()
    }
}
