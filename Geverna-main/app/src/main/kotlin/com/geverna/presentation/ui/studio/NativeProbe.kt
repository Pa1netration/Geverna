package com.geverna.presentation.ui.studio

internal object NativeProbe {
    external fun checksum(): Long
    external fun abi(): String

    @Synchronized
    fun run(): String {
        System.loadLibrary("geverna_probe")
        val actual = checksum()
        val expected = (1L..4096L).sumOf { it * it }
        check(actual == expected) { "Native arithmetic check failed" }
        return abi()
    }
}
