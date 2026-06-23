package com.example.data.model

import com.example.data.crypto.CryptoManager

data class DecryptedVaultEntry(
    val id: Int = 0,
    val title: String,
    val username: String,
    val password: String,
    val notes: String,
    val website: String,
    val category: String, // "Login", "Card", "Identity", "Secure Note"
    val isFavorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    /**
     * Converts a decrypted UI model into an encrypted database entity using CryptoManager.
     */
    fun toEncrypted(): VaultEntry {
        return VaultEntry(
            id = id,
            encryptedTitle = CryptoManager.encrypt(title),
            encryptedUsername = CryptoManager.encrypt(username),
            encryptedPassword = CryptoManager.encrypt(password),
            encryptedNotes = CryptoManager.encrypt(notes),
            encryptedWebsite = CryptoManager.encrypt(website),
            category = category,
            isFavorite = isFavorite,
            updatedAt = updatedAt
        )
    }

    companion object {
        /**
         * Converts an encrypted database entity into a decrypted UI model using CryptoManager.
         */
        fun fromEncrypted(entry: VaultEntry): DecryptedVaultEntry {
            return DecryptedVaultEntry(
                id = entry.id,
                title = try { CryptoManager.decrypt(entry.encryptedTitle) } catch (e: Exception) { "Decryption Error" },
                username = try { CryptoManager.decrypt(entry.encryptedUsername) } catch (e: Exception) { "" },
                password = try { CryptoManager.decrypt(entry.encryptedPassword) } catch (e: Exception) { "" },
                notes = try { CryptoManager.decrypt(entry.encryptedNotes) } catch (e: Exception) { "" },
                website = try { CryptoManager.decrypt(entry.encryptedWebsite) } catch (e: Exception) { "" },
                category = entry.category,
                isFavorite = entry.isFavorite,
                updatedAt = entry.updatedAt
            )
        }
    }
}
