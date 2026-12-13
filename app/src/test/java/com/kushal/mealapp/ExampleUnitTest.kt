package com.kushal.mealapp

import database.evaluateMathExpression
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun smartCalculator_evaluatesPercentAndImplicitMultiplication() {
        assertEquals(100.0, evaluateMathExpression("1000*10%")!!, 1e-6)
        assertEquals(1100.0, evaluateMathExpression("1000+10%")!!, 1e-6)
        assertEquals(900.0, evaluateMathExpression("1000-10%")!!, 1e-6)
        assertEquals(0.3, evaluateMathExpression("10%+20%")!!, 1e-6)
        assertEquals(40.0, evaluateMathExpression("5(6+2)")!!, 1e-6)
        assertEquals(40.0, evaluateMathExpression("(6+2)5")!!, 1e-6)
        assertEquals(25.0, evaluateMathExpression("(2+3)(4+1)")!!, 1e-6)
        assertEquals(6.0, evaluateMathExpression("2√9")!!, 1e-6)
        assertEquals(25.0, evaluateMathExpression("5²")!!, 1e-6)
    }

    @Test
    fun constructionCalculator_areaVolumeTilesAndBricks() {
        // 10 ft x 10 ft floor, 0.5 ft thickness = 100 sq ft, 50 cu ft
        val av = computeConstructionAreaVolume("10", "ft", "10", "ft", "0.5", "ft")!!
        assertEquals(100.0, constructionSqMetersToArea(av.areaSqM, "sq ft"), 1e-6)
        assertEquals(50.0, constructionCuMetersToVolume(av.volumeCuM, "cu ft"), 1e-6)

        // 10 ft x 10 ft floor with 1 sq ft tile = 100 tiles
        val oneSqFtTiles = computeTileRequirement(
            surfaceByArea = false,
            surfaceLengthStr = "10", surfaceLengthUnit = "ft",
            surfaceWidthStr = "10", surfaceWidthUnit = "ft",
            surfaceAreaStr = "", surfaceAreaUnit = "sq ft",
            tileByArea = true,
            tileLengthStr = "", tileLengthUnit = "ft",
            tileWidthStr = "", tileWidthUnit = "ft",
            tileAreaStr = "1", tileAreaUnit = "sq ft",
            wastagePercentStr = "0"
        )!!
        assertEquals(100, oneSqFtTiles.totalTilesNeeded)

        // 10 ft x 10 ft floor with 2 sq ft tile = 50 tiles
        val twoSqFtTiles = computeTileRequirement(
            surfaceByArea = false,
            surfaceLengthStr = "10", surfaceLengthUnit = "ft",
            surfaceWidthStr = "10", surfaceWidthUnit = "ft",
            surfaceAreaStr = "", surfaceAreaUnit = "sq ft",
            tileByArea = true,
            tileLengthStr = "", tileLengthUnit = "ft",
            tileWidthStr = "", tileWidthUnit = "ft",
            tileAreaStr = "2", tileAreaUnit = "sq ft",
            wastagePercentStr = "0"
        )!!
        assertEquals(50, twoSqFtTiles.totalTilesNeeded)

        // Mixed units: 10 ft x 10 ft floor (9.290304 m²) with 60 cm x 60 cm tiles (0.36 m²) -> ceil(25.8064) = 26
        val cmTiles = computeTileRequirement(
            surfaceByArea = false,
            surfaceLengthStr = "10", surfaceLengthUnit = "ft",
            surfaceWidthStr = "10", surfaceWidthUnit = "ft",
            surfaceAreaStr = "", surfaceAreaUnit = "sq ft",
            tileByArea = false,
            tileLengthStr = "60", tileLengthUnit = "cm",
            tileWidthStr = "60", tileWidthUnit = "cm",
            tileAreaStr = "", tileAreaUnit = "sq ft",
            wastagePercentStr = "0"
        )!!
        assertEquals(26, cmTiles.totalTilesNeeded)

        // Brick calculation: 10 ft x 10 ft x 9 in wall (75 cu ft) with 9x4.5x3 in bricks, 0 mortar, 0 wastage
        // Each brick = 9*4.5*3 = 121.5 cu in; 75 cu ft = 129600 cu in -> 129600 / 121.5 = 1066.666 -> ceil = 1067
        val bricks = computeBrickRequirement(
            wallLengthStr = "10", wallLengthUnit = "ft",
            wallHeightStr = "10", wallHeightUnit = "ft",
            wallThicknessStr = "9", wallThicknessUnit = "in",
            brickLengthStr = "9", brickWidthStr = "4.5", brickHeightStr = "3", brickUnit = "in",
            mortarThicknessMmStr = "0",
            wastagePercentStr = "0"
        )!!
        assertEquals(1067, bricks.totalBricksNeeded)
    }
}