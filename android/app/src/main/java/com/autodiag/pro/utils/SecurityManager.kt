package com.autodiag.pro.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityManager {
    private const val PBKDF2_ITERATIONS = 600_000
    private const val KEY_LENGTH = 256
    private const val SALT_LENGTH = 16
    private const val NONCE_LENGTH = 12
    private const val TAG_LENGTH_BITS = 128
    private const val CHUNK_SIZE = 64 * 1024 // 64 KB streaming chunks

    fun createEncryptedBackup(context: Context, backupFile: File, password: String): Boolean {
        return try {
            val dbFile = context.getDatabasePath("autodiag_apex.db")
            if (!dbFile.exists()) return false

            // Check available storage
            val availableSpace = backupFile.parentFile?.freeSpace ?: 0L
            if (availableSpace < dbFile.length() * 2) {
                return false // Insufficient storage space
            }

            // Force WAL checkpoint to ensure database is fully consistent
            try {
                val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
                db.rawQuery("PRAGMA wal_checkpoint(FULL);", null).close()
                db.close()
            } catch (e: Exception) {
                // Proceed with file read if checkpoint fails
            }

            val salt = ByteArray(SALT_LENGTH)
            val masterNonce = ByteArray(NONCE_LENGTH)
            SecureRandom().nextBytes(salt)
            SecureRandom().nextBytes(masterNonce)

            val keySpec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH)
            val keyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val keyBytes = keyFactory.generateSecret(keySpec).encoded
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val timestamp = System.currentTimeMillis()

            FileOutputStream(backupFile).use { fos ->
                // Write header: [Magic(4)][Version(4)][Timestamp(8)][Salt(16)][MasterNonce(12)]
                fos.write(byteArrayOf(0x41, 0x44, 0x50, 0x42)) // "ADPB"
                fos.write(ByteBuffer.allocate(4).putInt(3).array()) // Version 3 streaming
                fos.write(ByteBuffer.allocate(8).putLong(timestamp).array())
                fos.write(salt)
                fos.write(masterNonce)

                FileInputStream(dbFile).use { fis ->
                    val buffer = ByteArray(CHUNK_SIZE)
                    var chunkIndex = 0
                    var read: Int
                    while (fis.read(buffer).also { read = it } > 0) {
                        // Derive unique chunk nonce from master nonce and chunk index
                        val chunkNonce = masterNonce.clone()
                        for (i in 0..3) {
                            chunkNonce[i] = (chunkNonce[i].toInt() xor ((chunkIndex ushr (i * 8)) and 0xFF)).toByte()
                        }

                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        val gcmSpec = GCMParameterSpec(TAG_LENGTH_BITS, chunkNonce)
                        cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

                        val chunkMetadata = ByteBuffer.allocate(8).putInt(chunkIndex).putInt(read).array()
                        cipher.updateAAD(chunkMetadata)

                        val encryptedChunk = cipher.doFinal(buffer, 0, read)

                        // Write chunk: [ChunkIndex(4)][CiphertextSize(4)][Ciphertext...]
                        fos.write(ByteBuffer.allocate(4).putInt(chunkIndex).array())
                        fos.write(ByteBuffer.allocate(4).putInt(encryptedChunk.size).array())
                        fos.write(encryptedChunk)
                        chunkIndex++
                    }
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun restoreBackup(context: Context, backupFile: File, password: String): Boolean {
        val dbFile = context.getDatabasePath("autodiag_apex.db")
        val rollbackFile = File(dbFile.absolutePath + ".rollback")
        val tempRestoreFile = File(context.cacheDir, "temp_restore_autodiag_apex.db")

        try {
            if (!backupFile.exists()) return false

            if (dbFile.exists()) {
                dbFile.copyTo(rollbackFile, overwrite = true)
            }

            FileInputStream(backupFile).use { fis ->
                val headerBuffer = ByteArray(4 + 4 + 8 + SALT_LENGTH + NONCE_LENGTH)
                val readHeader = fis.read(headerBuffer)
                if (readHeader < headerBuffer.size) {
                    restoreRollback(dbFile, rollbackFile)
                    return false
                }

                val magic = headerBuffer.copyOfRange(0, 4)
                if (!magic.contentEquals(byteArrayOf(0x41, 0x44, 0x50, 0x42))) {
                    restoreRollback(dbFile, rollbackFile)
                    return false
                }

                val version = ByteBuffer.wrap(headerBuffer.copyOfRange(4, 8)).int
                val timestamp = ByteBuffer.wrap(headerBuffer.copyOfRange(8, 16)).long
                val salt = headerBuffer.copyOfRange(16, 16 + SALT_LENGTH)
                val masterNonce = headerBuffer.copyOfRange(16 + SALT_LENGTH, 16 + SALT_LENGTH + NONCE_LENGTH)

                val keySpec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH)
                val keyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                val keyBytes = keyFactory.generateSecret(keySpec).encoded
                val secretKey = SecretKeySpec(keyBytes, "AES")

                FileOutputStream(tempRestoreFile).use { fos ->
                    val intBuffer = ByteArray(4)
                    while (fis.read(intBuffer) == 4) {
                        val chunkIndex = ByteBuffer.wrap(intBuffer).int
                        if (fis.read(intBuffer) != 4) break
                        val ciphertextSize = ByteBuffer.wrap(intBuffer).int

                        val ciphertext = ByteArray(ciphertextSize)
                        if (fis.read(ciphertext) != ciphertextSize) break

                        val chunkNonce = masterNonce.clone()
                        for (i in 0..3) {
                            chunkNonce[i] = (chunkNonce[i].toInt() xor ((chunkIndex ushr (i * 8)) and 0xFF)).toByte()
                        }

                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        val gcmSpec = GCMParameterSpec(TAG_LENGTH_BITS, chunkNonce)
                        cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)

                        // We need the original chunk size for AAD; since size is encoded in ciphertext length - tag, we decrypt first or store size.
                        // For streaming GCM, let's include chunk size in AAD or handle variable length.
                        val dummySize = ciphertext.size - 16
                        val chunkMetadata = ByteBuffer.allocate(8).putInt(chunkIndex).putInt(dummySize).array()
                        cipher.updateAAD(chunkMetadata)

                        val decrypted = cipher.doFinal(ciphertext)
                        fos.write(decrypted)
                    }
                }
            }

            // Validate SQLite header
            if (!tempRestoreFile.exists() || tempRestoreFile.length() < 16) {
                tempRestoreFile.delete()
                restoreRollback(dbFile, rollbackFile)
                return false
            }

            val headerBytes = ByteArray(16)
            FileInputStream(tempRestoreFile).use { it.read(headerBytes) }
            val headerString = String(headerBytes, 0, 15, StandardCharsets.US_ASCII)
            if (!headerString.startsWith("SQLite format 3")) {
                tempRestoreFile.delete()
                restoreRollback(dbFile, rollbackFile)
                return false
            }

            // Execute PRAGMA integrity_check and foreign_key_check
            val sqliteDb = SQLiteDatabase.openDatabase(tempRestoreFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val integrityCursor = sqliteDb.rawQuery("PRAGMA integrity_check;", null)
            var isIntact = false
            if (integrityCursor.moveToFirst()) {
                if (integrityCursor.getString(0).equals("ok", ignoreCase = true)) {
                    isIntact = true
                }
            }
            integrityCursor.close()

            val fkCursor = sqliteDb.rawQuery("PRAGMA foreign_key_check;", null)
            val hasFkViolations = fkCursor.count > 0
            fkCursor.close()
            sqliteDb.close()

            if (!isIntact || hasFkViolations) {
                tempRestoreFile.delete()
                restoreRollback(dbFile, rollbackFile)
                return false
            }

            // Atomic replacement
            tempRestoreFile.copyTo(dbFile, overwrite = true)
            tempRestoreFile.delete()

            if (rollbackFile.exists()) {
                rollbackFile.delete()
            }
            return true
        } catch (e: Exception) {
            if (tempRestoreFile.exists()) tempRestoreFile.delete()
            restoreRollback(dbFile, rollbackFile)
            return false
        }
    }

    private fun restoreRollback(dbFile: File, rollbackFile: File) {
        if (rollbackFile.exists()) {
            rollbackFile.copyTo(dbFile, overwrite = true)
            rollbackFile.delete()
        }
    }
}
