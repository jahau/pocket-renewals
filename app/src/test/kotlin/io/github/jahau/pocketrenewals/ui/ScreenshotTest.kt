package io.github.jahau.pocketrenewals.ui

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.jahau.pocketrenewals.TestData
import io.github.jahau.pocketrenewals.core.summary.Spending
import io.github.jahau.pocketrenewals.data.ThemeMode
import io.github.jahau.pocketrenewals.ui.calendar.CalendarScreen
import io.github.jahau.pocketrenewals.ui.calendar.CalendarUiState
import io.github.jahau.pocketrenewals.ui.edit.EditForm
import io.github.jahau.pocketrenewals.ui.edit.EditScreen
import io.github.jahau.pocketrenewals.ui.edit.EditUiState
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsScreen
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsUiState
import io.github.jahau.pocketrenewals.ui.subscriptions.buildRows
import io.github.jahau.pocketrenewals.ui.summary.SummaryScreen
import io.github.jahau.pocketrenewals.ui.summary.SummaryUiState
import io.github.jahau.pocketrenewals.ui.theme.PocketRenewalsTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Year
import java.time.YearMonth

/**
 * Renders the real screens with synthetic data into docs/screenshots. Images are written only when
 * recording: `./gradlew :app:recordRoborazziDebug`. A normal test run renders without saving.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ScreenshotTest {
    private val dir = System.getProperty("screenshotDir") ?: "build/screenshots"
    private val month = YearMonth.from(TestData.TODAY)

    private fun capture(name: String, theme: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
        captureRoboImage("$dir/$name.png") { PocketRenewalsTheme(theme) { content() } }
    }

    private val listState = SubscriptionsUiState(
        loading = false,
        rows = buildRows(TestData.subscriptions, TestData.categories, "", null, TestData.TODAY),
        categories = TestData.categories,
    )

    @Test
    fun subscriptions() = capture("subscriptions") { SubscriptionsScreen(listState, {}, {}, {}, {}, {}) }

    @Test
    fun subscriptionsDark() = capture("subscriptions-dark", ThemeMode.DARK) { SubscriptionsScreen(listState, {}, {}, {}, {}, {}) }

    @Test
    @Config(qualifiers = "+fi")
    fun subscriptionsFinnish() = capture("subscriptions-fi") { SubscriptionsScreen(listState, {}, {}, {}, {}, {}) }

    @Test
    fun calendar() = capture("calendar") {
        CalendarScreen(
            CalendarUiState(
                month = month,
                today = TestData.TODAY,
                renewals = Spending.renewals(TestData.subscriptions, month.atDay(1), month.atEndOfMonth()),
                totals = Spending.monthTotals(TestData.subscriptions, month),
            ),
            {}, {}, {},
        )
    }

    @Test
    fun summary() = capture("summary") {
        SummaryScreen(
            SummaryUiState(
                month = month,
                monthTotals = Spending.monthTotals(TestData.subscriptions, month),
                yearTotals = Spending.yearTotals(TestData.subscriptions, Year.of(month.year)),
                averageMonthly = Spending.averageMonthly(TestData.subscriptions, TestData.TODAY),
                activeCount = TestData.subscriptions.count { it.active },
            ),
        ) {}
    }

    @Test
    fun edit() = capture("edit") {
        EditScreen(
            EditUiState(form = EditForm.from(TestData.subscriptions.first()), categories = TestData.categories),
            {}, {}, {}, {}, {},
        )
    }
}
