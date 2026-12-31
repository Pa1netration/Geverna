package com.geverna.presentation.ui.studio
fun main() {
    check(ModelIntegrityProbe.run().startsWith("PASS:"))
    println(ModelIntegrityProbe.run())
}
