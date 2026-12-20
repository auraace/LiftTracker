package com.lifttracker.domain

import com.lifttracker.domain.model.SetEntry
import java.math.BigDecimal

open class DomainException(message: String) : Exception(message)

/** Thrown when saving would collide with another session of the same lift on the same date. */
class SessionConflictException(val conflictingSessionId: Long) :
    DomainException("A session already exists on that date")

/** Raw text the user typed into one set row. */
data class SetInput(val weight: String = "", val reps: String = "") {
    val isBlank: Boolean get() = weight.isBlank() && reps.isBlank()
}

data class SetRowError(val weight: String? = null, val reps: String? = null) {
    val hasError: Boolean get() = weight != null || reps != null
}

data class SessionValidation(
    val sets: List<SetEntry>,          // valid sets, renumbered 1..n with gaps removed
    val rowErrors: List<SetRowError?>, // same size as input; null = row OK or blank
    val formError: String?,
) {
    val isValid: Boolean get() = formError == null && rowErrors.all { it == null }
}

sealed interface NameValidation {
    data class Valid(val name: String) : NameValidation
    data class Invalid(val message: String) : NameValidation
}

object InputValidator {
    const val MAX_SETS = 3
    const val MAX_NAME_LENGTH = 40
    const val MAX_WEIGHT = 2_000.0
    const val MAX_REPS = 999
    const val MAX_NOTES_LENGTH = 500

    /** Trims, collapses internal whitespace, and enforces non-empty / max length. */
    fun validateName(raw: String, what: String = "Name"): NameValidation {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        return when {
            cleaned.isEmpty() -> NameValidation.Invalid("$what can't be empty")
            cleaned.length > MAX_NAME_LENGTH ->
                NameValidation.Invalid("$what must be $MAX_NAME_LENGTH characters or fewer")
            else -> NameValidation.Valid(cleaned)
        }
    }

    /** Accepts "102.5" or "102,5". Non-negative (0 = bodyweight), ≤ 2 decimals, ≤ MAX_WEIGHT. */
    fun parseWeight(text: String): Double? {
        val normalized = text.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val decimal = normalized.toBigDecimalOrNull() ?: return null
        if (decimal.signum() < 0) return null
        if (decimal.stripTrailingZeros().scale() > 2) return null
        if (decimal > BigDecimal.valueOf(MAX_WEIGHT)) return null
        return decimal.toDouble()
    }

    /** Positive whole number, 1..MAX_REPS. */
    fun parseReps(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty() || !t.all(Char::isDigit)) return null
        return t.toIntOrNull()?.takeIf { it in 1..MAX_REPS }
    }

    /**
     * Rules:
     *  - A fully blank row is skipped (partial sessions with 1–2 sets are fine).
     *  - A half-filled row is an error (both weight and reps are required).
     *  - At least one complete set is required.
     *  - Sets are renumbered contiguously, so filling rows 1 and 3 saves sets 1 and 2.
     */
    fun validateSession(inputs: List<SetInput>): SessionValidation {
        require(inputs.size <= MAX_SETS) { "At most $MAX_SETS set rows" }
        val errors = MutableList<SetRowError?>(inputs.size) { null }
        val sets = mutableListOf<SetEntry>()

        inputs.forEachIndexed { index, input ->
            if (input.isBlank) return@forEachIndexed
            val weight = parseWeight(input.weight)
            val reps = parseReps(input.reps)
            val weightError = when {
                input.weight.isBlank() -> "Enter weight"
                weight == null -> "0–${MAX_WEIGHT.toInt()}, max 2 decimals"
                else -> null
            }
            val repsError = when {
                input.reps.isBlank() -> "Enter reps"
                reps == null -> "Whole number 1–$MAX_REPS"
                else -> null
            }
            if (weightError != null || repsError != null) {
                errors[index] = SetRowError(weightError, repsError)
            } else {
                sets += SetEntry(setNumber = sets.size + 1, weight = weight!!, reps = reps!!)
            }
        }

        val formError = if (sets.isEmpty() && errors.all { it == null }) {
            "Log at least one set (weight and reps)"
        } else {
            null
        }
        return SessionValidation(sets, errors, formError)
    }

    /** Defense-in-depth check used by the repository before writing. */
    fun requireValidSets(sets: List<SetEntry>) {
        if (sets.isEmpty()) throw DomainException("A session needs at least one set")
        if (sets.size > MAX_SETS) throw DomainException("A session can have at most $MAX_SETS sets")
        sets.forEach {
            if (!it.weight.isFinite() || it.weight < 0 || it.weight > MAX_WEIGHT) {
                throw DomainException("Invalid weight: ${it.weight}")
            }
            if (it.reps !in 1..MAX_REPS) throw DomainException("Invalid reps: ${it.reps}")
        }
    }

    /** Keyboard-level filter for the weight field: digits plus one decimal separator. */
    fun filterWeightInput(raw: String): String {
        val sb = StringBuilder()
        var seenSeparator = false
        for (c in raw) {
            when {
                c.isDigit() -> sb.append(c)
                (c == '.' || c == ',') && !seenSeparator -> { sb.append('.'); seenSeparator = true }
            }
            if (sb.length >= 7) break
        }
        return sb.toString()
    }

    /** Keyboard-level filter for the reps field: up to 3 digits. */
    fun filterRepsInput(raw: String): String = raw.filter(Char::isDigit).take(3)
}
