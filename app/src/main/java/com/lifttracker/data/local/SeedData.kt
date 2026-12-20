package com.lifttracker.data.local

/** Starter content inserted on first launch (and via "Load starter lifts"). */
object SeedData {
    data class SeedCategory(val name: String, val lifts: List<String>)

    val categories = listOf(
        SeedCategory("Push", listOf("Bench Press", "Overhead Press", "Incline Dumbbell Press")),
        SeedCategory("Pull", listOf("Deadlift", "Barbell Row", "Pull-Up")),
        SeedCategory("Legs", listOf("Back Squat", "Romanian Deadlift", "Leg Press")),
        SeedCategory("Arms", listOf("Barbell Curl", "Triceps Pushdown")),
    )
}
