package com.fortytwoquirks.prisms.domain

/**
 * Pure-JVM smart dual-SIM selection logic.
 * Priority order:
 * 1. Explicit manual override chosen by the user (if still active)
 * 2. Most recent message in the thread whose subscriptionId is active
 * 3. Android system default SMS subscriptionId (if active)
 * 4. First active SIM slot (lowest slotIndex)
 * 5. null (fall back to platform default SmsManager)
 */
object SimSelectionHelper {

    fun resolveSmartSubscriptionId(
        availableSims: List<SimSlotInfo>,
        threadRecentSubIds: List<Int>,
        defaultSmsSubId: Int?,
        manualOverrideSubId: Int? = null
    ): Int? {
        if (availableSims.isEmpty()) return null
        val activeIds = availableSims.map { it.subscriptionId }.toSet()

        if (manualOverrideSubId != null && manualOverrideSubId in activeIds) {
            return manualOverrideSubId
        }

        val lastActiveThreadSub = threadRecentSubIds.firstOrNull { it in activeIds }
        if (lastActiveThreadSub != null) {
            return lastActiveThreadSub
        }

        if (defaultSmsSubId != null && defaultSmsSubId in activeIds) {
            return defaultSmsSubId
        }

        return availableSims.minByOrNull { it.slotIndex }?.subscriptionId
    }

    /**
     * Compact user-facing label for a SIM chip (e.g., "SIM 1 · Jio" or "SIM 2").
     */
    fun shortLabel(sim: SimSlotInfo): String {
        val base = "SIM ${sim.slotIndex + 1}"
        val carrier = sim.carrierName.trim()
        val display = sim.displayName.trim()
        val detail = when {
            carrier.isNotEmpty() && !carrier.equals("no service", ignoreCase = true) -> carrier
            display.isNotEmpty() && !display.equals(base, ignoreCase = true) && !display.equals("CARD ${sim.slotIndex + 1}", ignoreCase = true) -> display
            else -> ""
        }
        return if (detail.isNotEmpty()) "$base · ${detail.take(10)}" else base
    }
}
