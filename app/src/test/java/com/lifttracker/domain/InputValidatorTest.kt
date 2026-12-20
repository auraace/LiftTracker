package com.lifttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidatorTest {

    @Test
    fun `weight parsing`() {
        assertEquals(225.0, InputValidator.parseWeight("225")!!, 0.0)
        assertEquals(102.5, InputValidator.parseWeight("102,5")!!, 0.0)
        assertEquals(0.0, InputValidator.parseWeight("0")!!, 0.0) // bodyweight
        assertEquals(1.25, InputValidator.parseWeight("1.25")!!, 0.0)
        assertNull(InputValidator.parseWeight("-5"))
        assertNull(InputValidator.parseWeight("1.255"))
        assertNull(InputValidator.parseWeight("abc"))
        assertNull(InputValidator.parseWeight("99999"))
        assertNull(InputValidator.parseWeight(""))
    }

    @Test
    fun `reps parsing`() {
        assertEquals(5, InputValidator.parseReps("5"))
        assertNull(InputValidator.parseReps("0"))
        assertNull(InputValidator.parseReps("-1"))
        assertNull(InputValidator.parseReps("2.5"))
        assertNull(InputValidator.parseReps("1000"))
    }

    @Test
    fun `blank rows are skipped and sets renumbered`() {
        val v = InputValidator.validateSession(
            listOf(SetInput("225", "5"), SetInput(), SetInput("205", "6")),
        )
        assertTrue(v.isValid)
        assertEquals(listOf(1, 2), v.sets.map { it.setNumber })
        assertEquals(205.0, v.sets[1].weight, 0.0)
    }

    @Test
    fun `half filled row is an error`() {
        val v = InputValidator.validateSession(listOf(SetInput("225", ""), SetInput(), SetInput()))
        assertFalse(v.isValid)
        assertEquals("Enter reps", v.rowErrors[0]?.reps)
        assertNull(v.formError)
    }

    @Test
    fun `all blank requires at least one set`() {
        val v = InputValidator.validateSession(List(3) { SetInput() })
        assertFalse(v.isValid)
        assertNotNull(v.formError)
    }

    @Test
    fun `name validation trims and guards empty`() {
        assertEquals(NameValidation.Valid("Bench Press"), InputValidator.validateName("  Bench   Press "))
        assertTrue(InputValidator.validateName("   ") is NameValidation.Invalid)
        assertTrue(InputValidator.validateName("x".repeat(41)) is NameValidation.Invalid)
    }

    @Test
    fun `input filters`() {
        assertEquals("102.5", InputValidator.filterWeightInput("10a2,5.3".take(6)))
        assertEquals("12", InputValidator.filterRepsInput("1-2"))
        assertEquals("123", InputValidator.filterRepsInput("12345"))
    }

    @Test(expected = DomainException::class)
    fun `repository guard rejects zero reps`() {
        InputValidator.requireValidSets(listOf(com.lifttracker.domain.model.SetEntry(1, 100.0, 0)))
    }
}
