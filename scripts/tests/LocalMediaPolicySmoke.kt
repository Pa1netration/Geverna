package com.geverna.studio.engine

fun main() {
    var cases = 0
    for (memory in listOf(null, false, true)) {
        for (thermal in listOf(null, 0, 1, 2, 3, 4, 5, 6)) {
            val expected = when {
                thermal in listOf(3, 4, 5, 6) -> LocalMediaPolicy.Refusal.THERMAL
                memory == true -> LocalMediaPolicy.Refusal.LOW_MEMORY
                else -> null
            }
            check(LocalMediaPolicy.admission(memory, thermal) == expected)
            check(LocalMediaPolicy.shouldStop(thermal) == (thermal in listOf(4, 5, 6)))
            cases += 2
        }
    }
    for (label in listOf("canvas", "batch", "upscale", "graph", "sample", "upscale this picture", "auto mask")) {
        check(LocalMediaPolicy.requiresAdmission(label)); cases++
    }
    for (label in listOf("health", "stop backend")) {
        check(!LocalMediaPolicy.requiresAdmission(label)); cases++
    }
    check(LocalMediaPolicy.thermalLabel(null) == "Unavailable"); cases++
    check(LocalMediaPolicy.thermalLabel(4) == "Critical"); cases++
    println("PASS: $cases local media policy checks")
}
