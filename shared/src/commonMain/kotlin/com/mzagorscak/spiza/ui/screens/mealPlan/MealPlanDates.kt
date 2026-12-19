package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.runtime.Composable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.number
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.meal_plan_date_format
import spiza.shared.generated.resources.meal_plan_date_range
import spiza.shared.generated.resources.meal_plan_day_label
import spiza.shared.generated.resources.meal_plan_month_april
import spiza.shared.generated.resources.meal_plan_month_august
import spiza.shared.generated.resources.meal_plan_month_december
import spiza.shared.generated.resources.meal_plan_month_february
import spiza.shared.generated.resources.meal_plan_month_january
import spiza.shared.generated.resources.meal_plan_month_july
import spiza.shared.generated.resources.meal_plan_month_june
import spiza.shared.generated.resources.meal_plan_month_march
import spiza.shared.generated.resources.meal_plan_month_may
import spiza.shared.generated.resources.meal_plan_month_november
import spiza.shared.generated.resources.meal_plan_month_october
import spiza.shared.generated.resources.meal_plan_month_september
import spiza.shared.generated.resources.meal_plan_weekday_friday
import spiza.shared.generated.resources.meal_plan_weekday_monday
import spiza.shared.generated.resources.meal_plan_weekday_saturday
import spiza.shared.generated.resources.meal_plan_weekday_sunday
import spiza.shared.generated.resources.meal_plan_weekday_thursday
import spiza.shared.generated.resources.meal_plan_weekday_tuesday
import spiza.shared.generated.resources.meal_plan_weekday_wednesday

// Weekday and month names come from the app's strings rather than the platform, so they follow the in-app language.

internal val DayOfWeek.label: StringResource
    get() = when (this) {
        DayOfWeek.MONDAY -> Res.string.meal_plan_weekday_monday
        DayOfWeek.TUESDAY -> Res.string.meal_plan_weekday_tuesday
        DayOfWeek.WEDNESDAY -> Res.string.meal_plan_weekday_wednesday
        DayOfWeek.THURSDAY -> Res.string.meal_plan_weekday_thursday
        DayOfWeek.FRIDAY -> Res.string.meal_plan_weekday_friday
        DayOfWeek.SATURDAY -> Res.string.meal_plan_weekday_saturday
        DayOfWeek.SUNDAY -> Res.string.meal_plan_weekday_sunday
    }

private val Month.shortLabel: StringResource
    get() = when (this) {
        Month.JANUARY -> Res.string.meal_plan_month_january
        Month.FEBRUARY -> Res.string.meal_plan_month_february
        Month.MARCH -> Res.string.meal_plan_month_march
        Month.APRIL -> Res.string.meal_plan_month_april
        Month.MAY -> Res.string.meal_plan_month_may
        Month.JUNE -> Res.string.meal_plan_month_june
        Month.JULY -> Res.string.meal_plan_month_july
        Month.AUGUST -> Res.string.meal_plan_month_august
        Month.SEPTEMBER -> Res.string.meal_plan_month_september
        Month.OCTOBER -> Res.string.meal_plan_month_october
        Month.NOVEMBER -> Res.string.meal_plan_month_november
        Month.DECEMBER -> Res.string.meal_plan_month_december
    }

/** The day and month, e.g. "Dec 22" / "22. 12."; the format string decides which parts each language uses. */
@Composable
internal fun LocalDate.shortDateLabel(): String =
    stringResource(Res.string.meal_plan_date_format, day, stringResource(month.shortLabel), month.number)

/** E.g. "Monday, Dec 22", for accessibility labels and the picker title. */
@Composable
internal fun LocalDate.dayLabel(): String =
    stringResource(Res.string.meal_plan_day_label, stringResource(dayOfWeek.label), shortDateLabel())

@Composable
internal fun dateRangeLabel(
    start: LocalDate,
    end: LocalDate,
): String = stringResource(Res.string.meal_plan_date_range, start.shortDateLabel(), end.shortDateLabel())
