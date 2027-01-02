package com.geverna.presentation.ui.studio

/** Charge acknowledgement only; never changes credentials or the generation safety pipeline. */
internal data class CloudImageChargePolicy(val acknowledged: Boolean = false, val remembered: Boolean = false) {
    val needsConfirmation: Boolean get() = !acknowledged && !remembered
    fun proceed(dontAskAgain: Boolean) = copy(acknowledged = true, remembered = remembered || dontAskAgain)
    fun reset() = CloudImageChargePolicy()
}
