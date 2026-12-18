package io.github.jahau.pocketrenewals.ui.subscriptions

import io.github.jahau.pocketrenewals.TestData
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class BuildRowsTest {
    private fun names(query: String = "", category: Long? = null) =
        buildRows(TestData.subscriptions, TestData.categories, query, category, TestData.TODAY).map { it.subscription.name }

    @Test
    fun `upcoming renewals first, paused last`() {
        assertEquals(
            listOf("Music streaming", "Video streaming", "Gym", "Contact lenses", "Code hosting", "Cloud storage", "News site"),
            names(),
        )
    }

    @Test
    fun `next renewal follows the month-end rule`() {
        val row = buildRows(TestData.subscriptions, TestData.categories, "video", null, LocalDate.of(2027, 2, 1)).single()
        assertEquals(LocalDate.of(2027, 2, 28), row.nextRenewal)
    }

    @Test
    fun `search covers name, notes and category, case-insensitively`() {
        assertEquals(listOf("Music streaming", "Video streaming"), names("STREAM"))
        assertEquals(listOf("Contact lenses"), names("online"))
        assertEquals(listOf("Gym", "Contact lenses"), names("health"))
        assertEquals(emptyList(), names("nothing like this"))
    }

    @Test
    fun `category filter`() {
        assertEquals(listOf("Code hosting", "Cloud storage"), names(category = 2))
        assertEquals(listOf("Cloud storage"), names("cloud", 2))
    }
}
