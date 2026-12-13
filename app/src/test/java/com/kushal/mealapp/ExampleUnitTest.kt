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
}