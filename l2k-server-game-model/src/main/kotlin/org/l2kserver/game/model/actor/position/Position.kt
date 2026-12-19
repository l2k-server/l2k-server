package org.l2kserver.game.model.actor.position

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Data class that represents object position in the game world */
data class Position(val x: Int = 0,val y: Int = 0, val z: Int = 0) {

    companion object {
        const val GEO_CELL_SIZE = 16
        const val GEO_REGION_SIZE = 32768
        const val MAP_MIN_X = -131072
        const val MAP_MIN_Y = -262144
        const val MAP_MAX_X = 229376
        const val MAP_MAX_Y = 262144
        const val MAP_MIN_Z = -16384
        const val MAP_MAX_Z = 16383
    }

    init {
        require(x in (MAP_MIN_X + 1)..< MAP_MAX_X) {
            "X coordinate must be between $MAP_MIN_X and $MAP_MAX_X (exclusively)"
        }
        require(y in (MAP_MIN_Y + 1)..< MAP_MAX_Y) {
            "Y coordinate must be between $MAP_MIN_Y and $MAP_MAX_Y (exclusively)"
        }
        require(z in (MAP_MIN_Z + 1)..< MAP_MAX_Z) {
            "Z coordinate must be between $MAP_MIN_Z and $MAP_MAX_Z (exclusively)"
        }
    }

    /** The X index of the geodata tile where this position is located */
    val regionXId = (x shr 0xF) + 20

    /** The Y index of the geodata tile where this position is located */
    val regionYId = (y shr 0xF) + 18

    /** X coordinate INSIDE of region (from 0 to [GEO_REGION_SIZE]) */
    val inRegionX = x and (GEO_REGION_SIZE - 1)

    /** Y coordinate INSIDE of region (from 0 to [GEO_REGION_SIZE]) */
    val inRegionY = y and (GEO_REGION_SIZE - 1)

    fun deltaX(other: Position) = other.x - x

    fun deltaY(other: Position) = other.y - y

    fun deltaZ(other: Position) = other.z - z

    /**
     * Calculate distance between the positions (3D)
     */
    fun distanceTo(other: Position): Int {
        val dx = deltaX(other).toFloat()
        val dy = deltaY(other).toFloat()
        val dz = deltaZ(other).toFloat()
        return sqrt(dx * dx + dy * dy + dz * dz).roundToInt()
    }

    fun headingTo(other: Position): Heading {
        val dx = deltaX(other).toDouble()
        val dy = deltaY(other).toDouble()
        val distanceXY = hypot(dx, dy)

        val sin = dy / distanceXY
        val cos = dx / distanceXY

        return Heading(atan2(-sin, -cos) * 10430.378350470453 + 32768)
    }

    /**
     * Returns true if the distance between positions is lesser than provided
     */
    fun isCloseTo(other: Position?, distance: Int = 0): Boolean {
        return other != null && distanceTo(other) <= distance + GEO_CELL_SIZE
    }

    /**
     * Calculates position between `this` and [other],
     * which is [distanceToTarget] away from [other]
     *
     * @return If [distanceToTarget] is 0 - copy of [other] position.
     * If [distanceToTarget] is greater than real distance between positions - copy of `this` position
     */
    fun positionBetween(other: Position, distanceToTarget: Int): Position {
        if (distanceToTarget == 0) {
            return Position(other.x, other.y, other.z)
        }

        val dx = deltaX(other).toDouble()
        val dy = deltaY(other).toDouble()
        val distanceXY = hypot(dx, dy)

        if (distanceXY < distanceToTarget) {
            return Position(x, y, z)
        }

        val sin = dy / distanceXY
        val cos = dx / distanceXY

        val deltaYd = ((distanceXY - distanceToTarget) * sin).roundToInt()
        val deltaXd = ((distanceXY - distanceToTarget) * cos).roundToInt()

        return Position(x + deltaXd, y + deltaYd, z)
    }

}
