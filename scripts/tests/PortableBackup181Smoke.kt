package com.geverna.data.backup

fun main() {
    val password = "unit-test-password-181".toCharArray()
    val plain = "{\"chat\":\"hello from Geverna\",\"credential\":\"fake-test-token\"}".encodeToByteArray()
    var passed = 0
    fun verify(condition: Boolean) { check(condition); passed++ }
    fun rejected(block: () -> Unit) { verify(runCatching(block).isFailure) }
    val a = PortableBackupCrypto.seal(plain, password)
    val b = PortableBackupCrypto.seal(plain, password)
    verify(PortableBackupCrypto.open(a, password).contentEquals(plain))
    verify(PortableBackupCrypto.open(b, password).contentEquals(plain))
    verify(!a.contentEquals(b))
    verify(!a.decodeToString().contains("fake-test-token"))
    rejected { PortableBackupCrypto.open(a, "wrong-test-password".toCharArray()) }
    rejected { PortableBackupCrypto.open(a.copyOf(a.size - 1), password) }
    for (index in listOf(0, 5, 6, 22, a.lastIndex)) {
        val modified = a.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }
        rejected { PortableBackupCrypto.open(modified, password) }
    }
    rejected { PortableBackupCrypto.seal(plain, "short".toCharArray()) }
    rejected { PortableBackupCrypto.open(ByteArray(12), password) }
    rejected { PortableBackupCrypto.seal(ByteArray(PortableBackupCrypto.MAX_PAYLOAD + 1), password) }
    val utf = "Selamat datang — 日本語 — 👋".encodeToByteArray()
    verify(PortableBackupCrypto.open(PortableBackupCrypto.seal(utf, password), password).contentEquals(utf))
    password.fill('\u0000'); plain.fill(0); utf.fill(0)
    println("PortableBackup181: $passed checks passed")
}
