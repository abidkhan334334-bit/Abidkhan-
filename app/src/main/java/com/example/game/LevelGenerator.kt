package com.example.game

import java.util.Random

object LevelGenerator {

    /**
     * Generates a repeatable puzzle grid of bubbles for any level ID.
     * Higher levels use more colors, complex shapes, and more filled rows.
     */
    fun generateLevel(levelId: Int): Map<Pair<Int, Int>, Bubble> {
        val grid = mutableMapOf<Pair<Int, Int>, Bubble>()
        val rand = Random(levelId.toLong() * 9527L) // Deterministic seed

        // Level parameters
        // Low levels are easy (fewer colors, fewer rows)
        // High levels are harder (more colors, more rows)
        val numColors = when {
            levelId <= 2 -> 3  // Red, Orange, Yellow
            levelId <= 5 -> 4  // + Green
            levelId <= 10 -> 5 // + Blue
            levelId <= 15 -> 6 // + Purple
            else -> 7          // + Cyan
        }

        val numRows = when {
            levelId <= 1 -> 4
            levelId <= 3 -> 5
            levelId <= 8 -> 6
            else -> 7
        }.coerceAtMost(9)

        // Select game styles procedurally:
        // 0 = Horizontal lines / stripes
        // 1 = Symmetrical Columns
        // 2 = Heart/Diamond outline
        // 3 = Random clusters
        val layoutStyle = rand.nextInt(4)

        for (r in 0 until numRows) {
            val cols = if (r % 2 == 0) BubblePhysics.COLS_EVEN else BubblePhysics.COLS_ODD
            for (c in 0 until cols) {
                val colorIndex = when (layoutStyle) {
                    0 -> {
                        // Horizontal stripes: same color for the row, or alternating every 2 rows
                        val stripeColor = (r % numColors) + 1
                        stripeColor
                    }
                    1 -> {
                        // Symmetrical columns: mirror left & right
                        val mid = cols / 2
                        val colDist = if (c <= mid) c else (cols - 1 - c)
                        val symColor = (colDist % numColors) + 1
                        symColor
                    }
                    2 -> {
                        // Diamond shape or hollow center
                        val rCenter = numRows / 2
                        val cCenter = cols / 2
                        val rDist = Math.abs(r - rCenter)
                        val cDist = Math.abs(c - cCenter)
                        val distSum = rDist + cDist
                        if (distSum > 4) {
                            // Empty corners/edges
                            0
                        } else {
                            // Ring color
                            val ringColor = (distSum % numColors) + 1
                            ringColor
                        }
                    }
                    else -> {
                        // Random beautiful blobs / clusters using simple Perlin-like cellular noise
                        // We cluster based on adjacent cells or deterministic randomness
                        val noiseVal = rand.nextInt(100)
                        if (noiseVal < 12) {
                            0 // Make some empty crevices to shoot through
                        } else {
                            // Get random color
                            val randomColor = rand.nextInt(numColors) + 1
                            randomColor
                        }
                    }
                }
                
                if (colorIndex > 0) {
                    grid[Pair(r, c)] = Bubble(colorIndex)
                }
            }
        }

        // Add some fun initial empty spaces if needed, but ensure at least 8 bubbles exist
        val activeCount = grid.values.count { it.colorIndex > 0 }
        if (activeCount < 8) {
            // Fallback fill to make sure level has bubbles so we can play it
            for (r in 0 until 3) {
                val cols = if (r % 2 == 0) BubblePhysics.COLS_EVEN else BubblePhysics.COLS_ODD
                for (c in 0 until cols) {
                    grid[Pair(r, c)] = Bubble((c % numColors) + 1)
                }
            }
        }

        return grid
    }
}
