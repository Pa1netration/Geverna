package com.geverna.data.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned authenticated envelope. Only ciphertext is written to a document provider. */
internal object PortableBackupCrypto {
    const val MAX_PAYLOAD = 16 * 1024 * 1024
    private val magic = byteArrayOf(71, 69, 86, 66, 75, 1) // GEVBK, version 1
    private const val SALT = 16
    private const val IV = 12
    private const val TAG = 16
    private const val HEADER = 6 + SALT + IV
    const val MAX_FILE = MAX_PAYLOAD + HEADER + TAG

    fun seal(plain: ByteArray, password: CharArray): ByteArray {
        require(plain.size <= MAX_PAYLOAD && password.size in 12..256)
        val random = SecureRandom()
        val header = magic + ByteArray(SALT + IV).also(random::nextBytes)
        return header + cipher(Cipher.ENCRYPT_MODE, header, password).doFinal(plain)
    }

    fun open(file: ByteArray, password: CharArray): ByteArray {
        require(file.size in (HEADER + TAG)..MAX_FILE && password.size in 12..256)
        require(file.copyOfRange(0, magic.size).contentEquals(magic))
        val header = file.copyOfRange(0, HEADER)
        return cipher(Cipher.DECRYPT_MODE, header, password).doFinal(file, HEADER, file.size - HEADER)
    }

    private fun cipher(mode: Int, header: ByteArray, password: CharArray): Cipher {
        val salt = header.copyOfRange(magic.size, magic.size + SALT)
        val iv = header.copyOfRange(magic.size + SALT, HEADER)
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                updateAAD(header)
            }
        } finally { key.fill(0) }
    }
}
