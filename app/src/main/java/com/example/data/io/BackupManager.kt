package com.example.data.io

import android.content.Context
import com.example.data.crypto.CryptoManager
import com.example.data.model.DecryptedVaultEntry
import com.example.data.model.VaultEntry
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    /**
     * Exports a list of decrypted vault entries to a standard CSV string.
     */
    fun exportToCsv(entries: List<DecryptedVaultEntry>): String {
        val sb = StringBuilder()
        // Header
        sb.append("Title,Username,Password,Website,Category,Notes,Favorite,UpdatedAt\n")
        
        for (entry in entries) {
            sb.append(escapeCsv(entry.title)).append(",")
            sb.append(escapeCsv(entry.username)).append(",")
            sb.append(escapeCsv(entry.password)).append(",")
            sb.append(escapeCsv(entry.website)).append(",")
            sb.append(escapeCsv(entry.category)).append(",")
            sb.append(escapeCsv(entry.notes)).append(",")
            sb.append(entry.isFavorite).append(",")
            sb.append(entry.updatedAt).append("\n")
        }
        return sb.toString()
    }

    /**
     * Helper to escape special characters for standard CSV format.
     */
    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\n") || clean.contains("\"")) {
            "\"$clean\""
        } else {
            clean
        }
    }

    /**
     * Exports a list of decrypted vault entries to a formatted JSON string.
     */
    fun exportToJson(entries: List<DecryptedVaultEntry>): String {
        val jsonArray = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("title", entry.title)
                put("username", entry.username)
                put("password", entry.password)
                put("website", entry.website)
                put("category", entry.category)
                put("notes", entry.notes)
                put("isFavorite", entry.isFavorite)
                put("updatedAt", entry.updatedAt)
            }
            jsonArray.put(obj)
        }
        return jsonArray.toString(4) // 4 space indent for human readability
    }

    /**
     * Generates an encrypted backup file string containing both DB entries (still encrypted) and security metadata.
     */
    fun createEncryptedBackupString(
        entries: List<VaultEntry>,
        saltBase64: String,
        verificationBase64: String
    ): String {
        val root = JSONObject().apply {
            put("app", "PasswordVaultBackup")
            put("version", 1)
            put("salt", saltBase64)
            put("verification", verificationBase64)
            
            val entriesArray = JSONArray()
            for (entry in entries) {
                val entryObj = JSONObject().apply {
                    put("encryptedTitle", entry.encryptedTitle)
                    put("encryptedUsername", entry.encryptedUsername)
                    put("encryptedPassword", entry.encryptedPassword)
                    put("encryptedNotes", entry.encryptedNotes)
                    put("encryptedWebsite", entry.encryptedWebsite)
                    put("category", entry.category)
                    put("isFavorite", entry.isFavorite)
                    put("updatedAt", entry.updatedAt)
                }
                entriesArray.put(entryObj)
            }
            put("entries", entriesArray)
        }
        return root.toString(2)
    }

    /**
     * Parses an encrypted backup string and returns the parsed metadata and list of entries if successful.
     * Throws an exception if the file format is invalid.
     */
    fun parseEncryptedBackup(backupString: String): BackupData {
        try {
            val root = JSONObject(backupString)
            val app = root.optString("app", "")
            if (app != "PasswordVaultBackup") {
                throw IllegalArgumentException("The selected file is not a valid Password Vault Backup.")
            }
            
            val salt = root.getString("salt")
            val verification = root.getString("verification")
            
            val entriesArray = root.getJSONArray("entries")
            val list = mutableListOf<VaultEntry>()
            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.getJSONObject(i)
                list.add(
                    VaultEntry(
                        encryptedTitle = obj.getString("encryptedTitle"),
                        encryptedUsername = obj.getString("encryptedUsername"),
                        encryptedPassword = obj.getString("encryptedPassword"),
                        encryptedNotes = obj.getString("encryptedNotes"),
                        encryptedWebsite = obj.getString("encryptedWebsite"),
                        category = obj.getString("category"),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
            
            return BackupData(salt, verification, list)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse backup. Ensure the file is not corrupted: ${e.message}")
        }
    }

    data class BackupData(
        val saltBase64: String,
        val verificationBase64: String,
        val entries: List<VaultEntry>
    )
}
