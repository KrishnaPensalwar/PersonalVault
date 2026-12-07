package com.example.sample.security

import android.content.Context
import com.example.sample.data.local.VaultDatabase
import java.io.File
import kotlinx.coroutines.runBlocking

/** Removes documents, passwords, and family members. The vault lock and its key stay. */
class VaultWiper(
    private val context: Context,
    private val database: VaultDatabase,
) {
    fun wipe() {
        runBlocking { database.clearAllTables() }
        File(context.filesDir, "vault").deleteRecursively()
        File(context.cacheDir, "vault-share").deleteRecursively()
        File(context.cacheDir, "scans").deleteRecursively()
    }
}
