package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_entries")
data class VaultEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val encryptedTitle: String,
    val encryptedUsername: String,
    val encryptedPassword: String,
    val encryptedNotes: String,
    val encryptedWebsite: String,
    val category: String, // "Login", "Card", "Identity", "Secure Note"
    val isFavorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
