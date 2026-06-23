package com.example.game

import kotlin.math.sqrt

data class Point2D(val x: Float, val y: Float)

data class Bubble(
    val colorIndex: Int, // 0 = empty, 1 = red, 2 = orange, 3 = yellow, 4 = green, 5 = blue, 6 = purple, 7 = cyan
    val isFireball: Boolean = false,
    val isBomb: Boolean = false
)

object BubblePhysics {
    const val ARENA_WIDTH = 360f
    const val ARENA_HEIGHT = 600f
    const val COLS_EVEN = 8
    const val COLS_ODD = 7
    const val BUBBLE_RADIUS = 22.5f // 360 / 8 = 45 (diameter), radius = 22.5
    const val BUBBLE_DIAMETER = BUBBLE_RADIUS * 2
    
    // Vertical distance between staggered rows is R * sqrt(3)
    val ROW_HEIGHT = BUBBLE_RADIUS * sqrt(3.0f)

    fun getBubbleCenter(row: Int, col: Int): Point2D {
        val y = row * ROW_HEIGHT + BUBBLE_RADIUS
        val isOdd = row % 2 != 0
        val x = if (isOdd) {
            // Odd row: 7 columns, offset by radius (starts at diameter = 2 * radius = 45)
            // Let's align center: col * diameter + offset (BUBBLE_RADIUS + BUBBLE_RADIUS = BUBBLE_DIAMETER)
            // Let's see: if col starts at 0, x starts at diameter = 45
            col * BUBBLE_DIAMETER + BUBBLE_DIAMETER
        } else {
            // Even row: 8 columns, starts at BUBBLE_RADIUS = 22.5
            col * BUBBLE_DIAMETER + BUBBLE_RADIUS
        }
        return Point2D(x, y)
    }

    fun getDistance(p1: Point2D, p2: Point2D): Float {
        val dx = p1.x - p2.x
        val dy = p1.y - p2.y
        return sqrt(dx * dx + dy * dy)
    }

    /**
     * Checks if a moving bubble of given radius collides with any other bubbles
     * in the grid.
     */
    fun checkCollision(
        pos: Point2D,
        grid: Map<Pair<Int, Int>, Bubble>,
        radius: Float = BUBBLE_RADIUS
    ): Boolean {
        // Safe check for top wall
        if (pos.y <= radius) return true

        // Collision threshold: sum of radiuses (diameter, since bubbles are same size)
        val collisionDist = radius * 2.0f - 4f // slight tolerance for better gameplay snapping

        for ((coords, bubble) in grid) {
            if (bubble.colorIndex > 0) {
                val center = getBubbleCenter(coords.first, coords.second)
                if (getDistance(pos, center) <= collisionDist) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Finds the closest empty grid slot for the launched bubble when collision is hit.
     */
    fun findClosestEmptyGridSlot(
        pos: Point2D,
        grid: Map<Pair<Int, Int>, Bubble>
    ): Pair<Int, Int> {
        var minDistance = Float.MAX_VALUE
        var bestSlot = Pair(0, 0)

        // Search in a reasonable range of rows and columns
        val maxEstimatedRow = ((pos.y / ROW_HEIGHT).toInt() + 1).coerceAtLeast(0)
        
        for (r in 0..(maxEstimatedRow + 1)) {
            val cols = if (r % 2 == 0) COLS_EVEN else COLS_ODD
            for (c in 0 until cols) {
                // If the slot is empty
                val isOccupied = grid[Pair(r, c)]?.let { it.colorIndex > 0 } ?: false
                if (!isOccupied) {
                    val center = getBubbleCenter(r, c)
                    val dist = getDistance(pos, center)
                    if (dist < minDistance) {
                        minDistance = dist
                        bestSlot = Pair(r, c)
                    }
                }
            }
        }
        return bestSlot
    }

    /**
     * Returns neighbors of a given slot on a staggered grid.
     */
    fun getNeighbors(row: Int, col: Int): List<Pair<Int, Int>> {
        val neighbors = mutableListOf<Pair<Int, Int>>()
        
        val left = col - 1
        val right = col + 1

        val colsThisRow = if (row % 2 == 0) COLS_EVEN else COLS_ODD

        // Same row neighbors
        if (left >= 0) neighbors.add(Pair(row, left))
        if (right < colsThisRow) neighbors.add(Pair(row, right))

        val aboveRow = row - 1
        val belowRow = row + 1

        // For rows above and below, staggered spacing applies
        if (row % 2 == 0) {
            // Even row (row size COLS_EVEN = 8, staggered rows above/below have size COLS_ODD = 7)
            // Left staggered elements are (row - 1, col - 1) and right is (row - 1, col)
            val topCols = COLS_ODD
            if (aboveRow >= 0) {
                if (col - 1 >= 0 && col - 1 < topCols) neighbors.add(Pair(aboveRow, col - 1))
                if (col >= 0 && col < topCols) neighbors.add(Pair(aboveRow, col))
            }
            if (belowRow >= 0) {
                if (col - 1 >= 0 && col - 1 < topCols) neighbors.add(Pair(belowRow, col - 1))
                if (col >= 0 && col < topCols) neighbors.add(Pair(belowRow, col))
            }
        } else {
            // Odd row (row size COLS_ODD = 7, staggered rows above/below have size COLS_EVEN = 8)
            // Neighbors are at (row - 1, col) and (row - 1, col + 1)
            val topCols = COLS_EVEN
            if (aboveRow >= 0) {
                if (col >= 0 && col < topCols) neighbors.add(Pair(aboveRow, col))
                if (col + 1 >= 0 && col + 1 < topCols) neighbors.add(Pair(aboveRow, col + 1))
            }
            if (belowRow >= 0) {
                if (col >= 0 && col < topCols) neighbors.add(Pair(belowRow, col))
                if (col + 1 >= 0 && col + 1 < topCols) neighbors.add(Pair(belowRow, col + 1))
            }
        }
        return neighbors
    }

    /**
     * Standard Floodfill depth-first search (or BFS) to find all connected matching bubbles of same color index.
     */
    fun findConnectedMatches(
        startRow: Int,
        startCol: Int,
        grid: Map<Pair<Int, Int>, Bubble>
    ): Set<Pair<Int, Int>> {
        val startBubble = grid[Pair(startRow, startCol)] ?: return emptySet()
        val targetColor = startBubble.colorIndex
        if (targetColor <= 0) return emptySet()

        val matchingNodeSet = mutableSetOf<Pair<Int, Int>>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        
        queue.add(Pair(startRow, startCol))
        matchingNodeSet.add(Pair(startRow, startCol))

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            val neighbors = getNeighbors(curr.first, curr.second)
            for (neighbor in neighbors) {
                if (neighbor !in matchingNodeSet) {
                    val neighborBubble = grid[neighbor]
                    if (neighborBubble != null && neighborBubble.colorIndex == targetColor) {
                        matchingNodeSet.add(neighbor)
                        queue.add(neighbor)
                    }
                }
            }
        }
        return matchingNodeSet
    }

    /**
     * Checks which bubbles are connected to the ceiling (directly or indirectly).
     * Any bubbles that are not connected to the top fall down.
     */
    fun findFloatingBubbles(grid: Map<Pair<Int, Int>, Bubble>): Set<Pair<Int, Int>> {
        val connectedToCeiling = mutableSetOf<Pair<Int, Int>>()
        val queue = ArrayDeque<Pair<Int, Int>>()

        // Start from all bubbles in row 0
        val colsRow0 = COLS_EVEN
        for (c in 0 until colsRow0) {
            val coords = Pair(0, c)
            val bubble = grid[coords]
            if (bubble != null && bubble.colorIndex > 0) {
                connectedToCeiling.add(coords)
                queue.add(coords)
            }
        }

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            val neighbors = getNeighbors(curr.first, curr.second)
            for (neighbor in neighbors) {
                if (neighbor !in connectedToCeiling) {
                    val neighborBubble = grid[neighbor]
                    if (neighborBubble != null && neighborBubble.colorIndex > 0) {
                        connectedToCeiling.add(neighbor)
                        queue.add(neighbor)
                    }
                }
            }
        }

        // Floating bubbles are those that are occupied but not in connectedToCeiling
        val floating = mutableSetOf<Pair<Int, Int>>()
        for ((coords, bubble) in grid) {
            if (bubble.colorIndex > 0 && coords !in connectedToCeiling) {
                floating.add(coords)
            }
        }
        return floating
    }
}
