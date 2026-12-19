package org.l2kserver.game.model.actor.position

/**
 * Heading - value from 0 to 65535,
 * where 0 is east direction, 16384 - south, 32768 - west, 49152 - north.
 */
@JvmInline
value class Heading(val value: UShort) {
    constructor(value: Int = 0) : this(value.toUShort()) // truncate to low 16 bits
    constructor(value: Double) : this(value.toInt())

    companion object {
        private const val HALF_TURN = 32768
        private const val MASK = 0xFFFF
    }

    fun deltaTo(other: Heading): Int {
        val diff = value.toInt() - other.toInt()
        return ((diff + HALF_TURN) and MASK) - HALF_TURN
    }

    operator fun plus(other: Int): Heading = Heading(value.toInt() + other)

    fun isBetween(min: Int, max: Int): Boolean {
        val minM = min and MASK
        val maxM = max and MASK

        val v = value.toInt()
        val distanceFromMin = (v - minM) and MASK
        val segmentLength = (maxM - minM) and MASK
        return distanceFromMin <= segmentLength
    }

    fun toInt() = value.toInt()

    override fun toString() = "Heading(value=$value)"
}
