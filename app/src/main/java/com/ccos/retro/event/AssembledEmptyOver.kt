package com.ccos.retro.event

/**
 * vc161: masking decisions for charcoal-over after assembled hull draws.
 * Pure Kotlin (no Android types) so JVM unit tests can lock the contract
 * without constructing VehicleDraw / Canvas.
 *
 * Ada DIAGNOSIS 2026-11-09: post-sep assembled path drew hull PNGs with baked
 * tank colour over the correct empty level. Call paintEmptyCharcoalOverHull
 * after each assembled hull with separated=true (own tanks only).
 */
object AssembledEmptyOver {

    /**
     * Families that use continuous hull pre-sep and assembled parts post-sep
     * (mirrors VehicleDraw.drawAssembledParts pre-sep return-null list).
     * f9 never assembled. Baked windows (cz12 / cz6a / h3) need charcoal-over.
     */
    val POST_SEP_FLEET = setOf(
        "cz12", "cz2d", "kz11", "cz8a", "cz6a", "sr75", "nuri", "h3",
        "zq3", "gravity1", "kinetica1", "pallas1", "electron", "fh"
    )

    fun needsAssembledEmptyOver(artId: String): Boolean = artId in POST_SEP_FLEET

    /**
     * Which tank-mask stages charcoal-over paints for one hull part draw.
     * Assembled post-sep passes separated=true so each part paints only its own tanks.
     */
    fun emptyOverMaskStages(stage: Int, separated: Boolean): Pair<Boolean, Boolean> {
        val drawS1 = stage == 1
        val drawS2 = stage == 2 || (stage == 1 && !separated)
        return drawS1 to drawS2
    }

    /** Fraction of the tank band that should be painted empty (black) over baked hull art. */
    fun emptyBandFraction(fuelLevel: Float): Float = 1f - fuelLevel.coerceIn(0f, 1f)
}
