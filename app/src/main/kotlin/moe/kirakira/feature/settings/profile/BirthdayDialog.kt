package moe.kirakira.feature.settings.profile

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.rememberHazeState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import moe.kirakira.R
import moe.kirakira.ui.components.button.FlatTextButton
import moe.kirakira.ui.components.button.pressToRoundButtonShapes
import moe.kirakira.ui.components.overlay.LocalMenuHazeState
import moe.kirakira.ui.components.overlay.MenuPopup
import moe.kirakira.ui.components.overlay.menuHazeSource
import moe.kirakira.ui.components.overlay.menuItemColors
import moe.kirakira.ui.components.overlay.menuItemShapes
import moe.kirakira.ui.components.scaffold.StatusBarScrollToTopPauseEffect
import moe.kirakira.ui.components.text.dateOnlyText
import moe.kirakira.ui.theme.KIRAKIRATheme

private enum class LunarPickerMode {
    DAYS,
    YEARS,
    MONTHS,
}

private val LunarPickerBodyHeight = 288.dp
private const val LUNAR_DAYS_PER_WEEK = 7
private const val LUNAR_MAX_CALENDAR_ROWS = 6

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BirthdayDialog(
    value: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    StatusBarScrollToTopPauseEffect()
    val today = remember { LocalDate.now() }
    val minLunarDate = remember { ChineseLunarCalendar.minLunarDate }
    val initial = remember(value) { parseProfileBirthday(value) }

    var calendar by rememberSaveable { mutableStateOf(initial?.calendar ?: BirthdayCalendar.GREGORIAN) }
    var selectedEpochDay by rememberSaveable { mutableStateOf(initial?.date?.toEpochDay()) }
    var displayedMonthStartEpochDay by rememberSaveable {
        val base = clampBirthdayDate(initial?.date ?: today, minLunarDate, today)
        mutableLongStateOf(ChineseLunarCalendar.monthContaining(base).startDate.toEpochDay())
    }
    var lunarMode by rememberSaveable { mutableStateOf(LunarPickerMode.DAYS) }

    val selectedDate = selectedEpochDay?.let(LocalDate::ofEpochDay)
    val activeMin = if (calendar == BirthdayCalendar.CHINESE) minLunarDate else MIN_GREGORIAN_BIRTHDAY
    val canConfirm = selectedDate != null && selectedDate in activeMin..today
    val dateColors = DatePickerDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surface,
        dividerColor = Color.Transparent,
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = dateColors,
        confirmButton = {
            FlatTextButton(
                onClick = {
                    selectedDate?.let { onSelect(formatProfileBirthdayWire(it, calendar, value)) }
                },
                enabled = canConfirm,
            ) {
                Text(stringResource(R.string.profile_done))
            }
        },
        dismissButton = {
            Row {
                FlatTextButton(onClick = { onSelect("") }) {
                    Text(stringResource(R.string.profile_clear))
                }
                FlatTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.account_cancel))
                }
            }
        },
    ) {
        val menuHazeState = rememberHazeState()
        CompositionLocalProvider(LocalMenuHazeState provides menuHazeState) {
            Column(modifier = Modifier.menuHazeSource(menuHazeState)) {
                BirthdayCalendarDropdown(
                    calendar = calendar,
                    onSelectCalendar = { nextCalendar ->
                        if (nextCalendar != calendar) {
                            val targetMin = if (nextCalendar == BirthdayCalendar.CHINESE) {
                                minLunarDate
                            } else {
                                MIN_GREGORIAN_BIRTHDAY
                            }
                            val nextSelected = selectedDate?.let { clampBirthdayDate(it, targetMin, today) }
                            selectedEpochDay = nextSelected?.toEpochDay()
                            if (nextCalendar == BirthdayCalendar.CHINESE) {
                                val displayTarget = clampBirthdayDate(nextSelected ?: today, minLunarDate, today)
                                displayedMonthStartEpochDay = ChineseLunarCalendar
                                    .monthContaining(displayTarget)
                                    .startDate
                                    .toEpochDay()
                                lunarMode = LunarPickerMode.DAYS
                            }
                            calendar = nextCalendar
                        }
                    },
                )
                when (calendar) {
                    BirthdayCalendar.GREGORIAN -> GregorianBirthdayPicker(
                        selectedDate = selectedDate,
                        today = today,
                        dateColors = dateColors,
                        onSelectDate = { date -> selectedEpochDay = date?.toEpochDay() },
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                    BirthdayCalendar.CHINESE -> {
                        val displayedMonth = remember(displayedMonthStartEpochDay) {
                            ChineseLunarCalendar.monthContaining(LocalDate.ofEpochDay(displayedMonthStartEpochDay))
                        }
                        ChineseLunarBirthdayPicker(
                            selectedDate = selectedDate,
                            displayedMonth = displayedMonth,
                            mode = lunarMode,
                            minDate = minLunarDate,
                            maxDate = today,
                            today = today,
                            onSelectDate = { date -> selectedEpochDay = date.toEpochDay() },
                            onDisplayedMonthChange = { month ->
                                displayedMonthStartEpochDay = month.startDate.toEpochDay()
                            },
                            onModeChange = { nextMode -> lunarMode = nextMode },
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    }
                }
            }
        }
    }
}

private fun BirthdayCalendar.labelRes(): Int = when (this) {
    BirthdayCalendar.GREGORIAN -> R.string.profile_birthday_calendar_gregorian
    BirthdayCalendar.CHINESE -> R.string.profile_birthday_calendar_chinese
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthdayCalendarDropdown(
    calendar: BirthdayCalendar,
    onSelectCalendar: (BirthdayCalendar) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "birthdayCalendarChevron",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 8.dp, end = 12.dp),
    ) {
        Box {
            FlatTextButton(
                onClick = { expanded = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(calendar.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_icon_chevron_right),
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation),
                )
            }
            MenuPopup(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                val colors = menuItemColors()
                val shapes = menuItemShapes()
                BirthdayCalendar.entries.forEach { entry ->
                    SelectableDropdownMenuItem(
                        selected = calendar == entry,
                        text = { Text(stringResource(entry.labelRes())) },
                        onClick = {
                            expanded = false
                            onSelectCalendar(entry)
                        },
                        shapes = shapes,
                        colors = colors,
                        trailingContent = if (calendar == entry) {
                            { Icon(painterResource(R.drawable.ic_icon_check), contentDescription = null) }
                        } else null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GregorianBirthdayPicker(
    selectedDate: LocalDate?,
    today: LocalDate,
    dateColors: DatePickerColors,
    onSelectDate: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialSelectedMillis = selectedDate
        ?.takeIf { it in MIN_GREGORIAN_BIRTHDAY..today }
        ?.toUtcStartOfDayMillis()
    val initialDisplayedMonthMillis = clampBirthdayDate(
        date = selectedDate ?: today,
        min = MIN_GREGORIAN_BIRTHDAY,
        max = today,
    ).toUtcStartOfDayMillis()
    val selectableDates = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = utcMillisToLocalDate(utcTimeMillis)
                return date in MIN_GREGORIAN_BIRTHDAY..today
            }

            override fun isSelectableYear(year: Int): Boolean = year in MIN_BIRTHDAY_YEAR..today.year
        }
    }

    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = initialSelectedMillis,
        initialDisplayedMonthMillis = initialDisplayedMonthMillis,
        yearRange = MIN_BIRTHDAY_YEAR..today.year,
        selectableDates = selectableDates,
    )

    var hadSelection by remember { mutableStateOf(initialSelectedMillis != null) }
    LaunchedEffect(dateState.selectedDateMillis) {
        val millis = dateState.selectedDateMillis
        if (millis != null) {
            hadSelection = true
            val picked = utcMillisToLocalDate(millis)
            if (picked != selectedDate) onSelectDate(picked)
        } else if (hadSelection) {
            onSelectDate(null)
        }
    }

    DatePicker(
        state = dateState,
        title = null,
        showModeToggle = true,
        colors = dateColors,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChineseLunarBirthdayPicker(
    selectedDate: LocalDate?,
    displayedMonth: LunarMonthInfo,
    mode: LunarPickerMode,
    minDate: LocalDate,
    maxDate: LocalDate,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onDisplayedMonthChange: (LunarMonthInfo) -> Unit,
    onModeChange: (LunarPickerMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val headlineText = remember(selectedDate, locale) {
        selectedDate?.let { ChineseLunarCalendar.formatDate(it, locale) }
    }
    val yearMonthLabel = remember(displayedMonth, locale) {
        ChineseLunarCalendar.formatYearMonth(displayedMonth, locale)
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (mode == LunarPickerMode.DAYS) 90f else -90f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "lunarModeChevron",
    )
    val headlineStyle = MaterialTheme.typography.headlineMedium
    val headlineAutoSize = remember(headlineStyle.fontSize) {
        TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = headlineStyle.fontSize)
    }
    val gregorianSubtitle = selectedDate?.let { dateOnlyText(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        ) {
            Text(
                text = headlineText ?: stringResource(R.string.profile_birthday_select_date),
                style = headlineStyle,
                autoSize = headlineAutoSize,
                color = if (headlineText != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = gregorianSubtitle.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (gregorianSubtitle == null) {
                    Modifier.clearAndSetSemantics {}
                } else {
                    Modifier
                },
            )
        }
        HorizontalDivider(color = Color.Transparent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val toggleDescription = stringResource(
                if (mode == LunarPickerMode.DAYS) {
                    R.string.profile_birthday_choose_year
                } else {
                    R.string.profile_birthday_back_to_calendar
                },
            )
            FlatTextButton(
                onClick = {
                    onModeChange(
                        if (mode == LunarPickerMode.DAYS) LunarPickerMode.YEARS else LunarPickerMode.DAYS,
                    )
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { contentDescription = "$yearMonthLabel, $toggleDescription" },
            ) {
                Text(
                    text = yearMonthLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_icon_chevron_right),
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation),
                )
            }
            if (mode == LunarPickerMode.DAYS) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onDisplayedMonthChange(ChineseLunarCalendar.previousMonth(displayedMonth)) },
                        enabled = displayedMonth.startDate > minDate,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_icon_chevron_right),
                            contentDescription = stringResource(R.string.profile_birthday_previous_month),
                            modifier = Modifier.rotate(180f),
                        )
                    }
                    IconButton(
                        onClick = { onDisplayedMonthChange(ChineseLunarCalendar.nextMonth(displayedMonth)) },
                        enabled = displayedMonth.endDate < maxDate,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_icon_chevron_right),
                            contentDescription = stringResource(R.string.profile_birthday_next_month),
                        )
                    }
                }
            }
        }
        when (mode) {
            LunarPickerMode.DAYS -> LunarDaysGrid(
                displayedMonth = displayedMonth,
                selectedDate = selectedDate,
                minDate = minDate,
                maxDate = maxDate,
                today = today,
                onSelectDate = onSelectDate,
            )
            LunarPickerMode.YEARS -> LunarYearsGrid(
                displayedMonth = displayedMonth,
                minDate = minDate,
                maxDate = maxDate,
                onSelectYear = { year ->
                    val yearMonths = ChineseLunarCalendar.monthsInYear(year)
                    val preferred = yearMonths.firstOrNull {
                        it.month == displayedMonth.month && it.isLeapMonth == displayedMonth.isLeapMonth
                    } ?: yearMonths.firstOrNull {
                        it.month == displayedMonth.month
                    } ?: yearMonths.first()
                    val validMonths = yearMonths.filter { it.endDate >= minDate && it.startDate <= maxDate }
                    val target = when {
                        validMonths.isEmpty() -> preferred
                        preferred.endDate < minDate -> validMonths.first()
                        preferred.startDate > maxDate -> validMonths.last()
                        else -> preferred
                    }
                    onDisplayedMonthChange(target)
                    onModeChange(LunarPickerMode.MONTHS)
                },
            )
            LunarPickerMode.MONTHS -> LunarMonthsGrid(
                displayedMonth = displayedMonth,
                minDate = minDate,
                maxDate = maxDate,
                onSelectMonth = { month ->
                    onDisplayedMonthChange(month)
                    onModeChange(LunarPickerMode.DAYS)
                },
            )
        }
    }
}

@Composable
private fun LunarDaysGrid(
    displayedMonth: LunarMonthInfo,
    selectedDate: LocalDate?,
    minDate: LocalDate,
    maxDate: LocalDate,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val firstDayOfWeek = remember(locale) { ChineseLunarCalendar.firstDayOfWeek(locale) }
    val weekdays = remember(firstDayOfWeek, locale) {
        List(LUNAR_DAYS_PER_WEEK) { offset ->
            val dayOfWeek = DayOfWeek.of(((firstDayOfWeek.value - 1 + offset) % LUNAR_DAYS_PER_WEEK) + 1)
            dayOfWeek.getDisplayName(TextStyle.NARROW, locale) to
                dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        }
    }
    val dayCells = remember(displayedMonth, locale) {
        ChineseLunarCalendar.formatMonthDayCells(displayedMonth, locale)
    }
    val dayDescriptions = remember(displayedMonth, locale) {
        ChineseLunarCalendar.formatMonthDayDescriptions(displayedMonth, locale)
    }
    val firstDayOffset = remember(displayedMonth, firstDayOfWeek) {
        (displayedMonth.startDate.dayOfWeek.value - firstDayOfWeek.value + LUNAR_DAYS_PER_WEEK) %
            LUNAR_DAYS_PER_WEEK
    }
    val dayTextStyle = MaterialTheme.typography.bodyMedium
    val dayAutoSize = remember(dayTextStyle.fontSize) {
        TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = dayTextStyle.fontSize)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(LunarPickerBodyHeight)
            .padding(horizontal = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            weekdays.forEach { (narrow, full) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = full },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = narrow,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        for (row in 0 until LUNAR_MAX_CALENDAR_ROWS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (col in 0 until LUNAR_DAYS_PER_WEEK) {
                    val cellIndex = row * LUNAR_DAYS_PER_WEEK + col
                    val dayIndex = cellIndex - firstDayOffset
                    if (dayIndex in 0 until displayedMonth.dayCount) {
                        val cellDate = displayedMonth.startDate.plusDays(dayIndex.toLong())
                        val enabled = cellDate in minDate..maxDate
                        val isSelected = cellDate == selectedDate
                        val isToday = cellDate == today
                        val description = dayDescriptions[dayIndex]
                        val containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        }
                        val contentColor = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        }.let { if (enabled) it else it.copy(alpha = 0.38f) }
                        val border = if (isToday && !isSelected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                selected = isSelected,
                                onClick = { onSelectDate(cellDate) },
                                enabled = enabled,
                                shape = CircleShape,
                                color = containerColor,
                                contentColor = contentColor,
                                border = border,
                                modifier = Modifier.semantics {
                                    contentDescription = description
                                    role = Role.Button
                                },
                            ) {
                                Box(
                                    modifier = Modifier.requiredSize(40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = dayCells[dayIndex],
                                        style = dayTextStyle,
                                        autoSize = dayAutoSize,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 2.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LunarYearsGrid(
    displayedMonth: LunarMonthInfo,
    minDate: LocalDate,
    maxDate: LocalDate,
    onSelectYear: (Int) -> Unit,
) {
    val minYear = remember(minDate) { ChineseLunarCalendar.fromGregorian(minDate).relatedYear }
    val maxYear = remember(maxDate) { ChineseLunarCalendar.fromGregorian(maxDate).relatedYear }
    val years = remember(minYear, maxYear) { (minYear..maxYear).toList() }
    val selectedIndex = years.indexOf(displayedMonth.relatedYear).coerceAtLeast(0)
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (selectedIndex - 3).coerceAtLeast(0),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier
            .fillMaxWidth()
            .height(LunarPickerBodyHeight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items = years, key = { _, year -> year }) { _, year ->
            val isSelected = year == displayedMonth.relatedYear
            LunarGridPillButton(
                text = year.toString(),
                selected = isSelected,
                enabled = true,
                onClick = { onSelectYear(year) },
            )
        }
    }
}

@Composable
private fun LunarMonthsGrid(
    displayedMonth: LunarMonthInfo,
    minDate: LocalDate,
    maxDate: LocalDate,
    onSelectMonth: (LunarMonthInfo) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val yearMonths = remember(displayedMonth.relatedYear) {
        ChineseLunarCalendar.monthsInYear(displayedMonth.relatedYear)
    }
    val monthLabels = remember(yearMonths, locale) {
        ChineseLunarCalendar.formatYearMonthLabels(yearMonths, locale)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier
            .fillMaxWidth()
            .height(LunarPickerBodyHeight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = yearMonths,
            key = { _, month -> "${month.relatedYear}-${month.month}-${month.isLeapMonth}" },
        ) { index, month ->
            val enabled = month.endDate >= minDate && month.startDate <= maxDate
            val isSelected = month == displayedMonth
            LunarGridPillButton(
                text = monthLabels[index],
                selected = isSelected,
                enabled = enabled,
                onClick = { onSelectMonth(month) },
            )
        }
    }
}

@Composable
private fun LunarGridPillButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val textStyle = MaterialTheme.typography.bodyLarge
    val autoSize = remember(textStyle.fontSize) {
        TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = textStyle.fontSize)
    }
    val shapes = pressToRoundButtonShapes(40.dp)
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shapes = shapes,
        colors = if (selected) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .semantics { this.selected = selected },
    ) {
        Text(
            text = text,
            style = textStyle,
            autoSize = autoSize,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "Lunar Picker · English", locale = "en", showBackground = true)
@Preview(name = "农历选择器 · 中文", locale = "zh", showBackground = true)
@Preview(name = "Lunar Picker · Dark", locale = "zh", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Lunar Picker · Large text", locale = "zh", fontScale = 2f, showBackground = true)
@Composable
private fun ChineseLunarBirthdayPickerPreview() {
    val sampleDate = LocalDate.of(2000, 2, 5)
    val sampleToday = LocalDate.of(2026, 12, 3)
    val sampleMonth = ChineseLunarCalendar.monthContaining(sampleDate)
    KIRAKIRATheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            ChineseLunarBirthdayPicker(
                selectedDate = sampleDate,
                displayedMonth = sampleMonth,
                mode = LunarPickerMode.DAYS,
                minDate = ChineseLunarCalendar.minLunarDate,
                maxDate = sampleToday,
                today = sampleToday,
                onSelectDate = {},
                onDisplayedMonthChange = {},
                onModeChange = {},
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
