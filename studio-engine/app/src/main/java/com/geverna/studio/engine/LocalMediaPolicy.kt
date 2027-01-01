package com.geverna.studio.engine

/** Resource admission policy, not a prediction that a particular model fits. */
internal object LocalMediaPolicy {
    enum class Refusal { LOW_MEMORY, THERMAL }

    // Android PowerManager.THERMAL_STATUS_SEVERE. Keep Android dependencies out of policy tests.
    private const val SEVERE = 3
    private const val CRITICAL = 4

    fun admission(lowMemory: Boolean?, thermalStatus: Int?): Refusal? = when {
        thermalStatus != null && thermalStatus >= SEVERE -> Refusal.THERMAL
        lowMemory == true -> Refusal.LOW_MEMORY
        else -> null
    }

    fun shouldStop(thermalStatus: Int?): Boolean = thermalStatus != null && thermalStatus >= CRITICAL

    // Maintenance must stay available when resources are constrained.
    fun requiresAdmission(operation: String): Boolean = operation !in setOf("health", "stop backend")

    fun thermalLabel(status: Int?): String = when (status) {
        0 -> "None"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutdown"
        else -> "Unavailable"
    }
}
