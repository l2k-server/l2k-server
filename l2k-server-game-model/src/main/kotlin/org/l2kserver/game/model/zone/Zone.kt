package org.l2kserver.game.model.zone

import org.l2kserver.game.model.actor.position.Position
import java.awt.Shape
import java.awt.geom.Point2D
import java.util.concurrent.ThreadLocalRandom

data class Point(val x: Int, val y: Int)

abstract class Zone(
    val zMin: Int,
    val zMax: Int,
    val shape: Shape
) {
    init {
        require(zMin <= zMax) { "Minimal Z coordinate of zone cannot be greater than maximum" }
    }

    fun contains(position: Position): Boolean {
        val point = Point2D.Double(position.x.toDouble(), position.y.toDouble())
        return shape.contains(point) && zMin <= position.z && zMax >= position.z
    }

    fun getRandomPosition(): Position {
        val random = ThreadLocalRandom.current()
        val z = if (this.zMin == this.zMax) this.zMin else random.nextInt(this.zMin, this.zMax)

        val rect = shape.bounds
        var x: Int
        var y: Int

        do {
            x = random.nextInt(rect.x, rect.x + rect.width)
            y = random.nextInt(rect.y, rect.y + rect.height)
        } while (!shape.contains(x.toDouble(), y.toDouble()))

        return Position(x, y, z)
    }

}
