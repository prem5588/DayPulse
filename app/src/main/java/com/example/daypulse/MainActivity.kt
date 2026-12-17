package com.example.daypulse

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

enum class AppThemeMode(val label: String) {
    DEFAULT("Default"),
    GREEN("Green"),
    DARK("Dark")
}

private val DefaultHabits = listOf("Workout", "Read", "Meditate", "Water")
private val DefaultTags = listOf("Headache", "Great Mood", "Tired", "Sick")

private val CustomPalette = listOf(
    Color(0xFF00BCD4), // Cyan
    Color(0xFF8BC34A), // Light Green
    Color(0xFFFF5722), // Deep Orange
    Color(0xFF673AB7), // Deep Purple
    Color(0xFF3F51B5), // Indigo
    Color(0xFF795548)  // Brown
)

private fun getItemColor(name: String): Color = when (name.trim()) {
    // Default Habits
    "Workout" -> Color(0xFFFF9800)    // Orange
    "Read" -> Color(0xFF9C27B0)       // Purple
    "Meditate" -> Color(0xFF4CAF50)   // Green
    "Water" -> Color(0xFF2196F3)      // Blue
    // Default Symptoms / Mood
    "Headache" -> Color(0xFFE53935)   // Red
    "Great Mood" -> Color(0xFF009688) // Teal
    "Tired" -> Color(0xFFFFC107)      // Amber
    "Sick" -> Color(0xFFE91E63)       // Pink
    else -> {
        val idx = kotlin.math.abs(name.hashCode()) % CustomPalette.size
        CustomPalette[idx]
    }
}

private fun getItemIcon(name: String): ImageVector = when (name.trim().lowercase()) {
    "workout", "gym", "run", "running", "exercise" -> Icons.Default.FitnessCenter
    "read", "reading", "book" -> Icons.Default.MenuBook
    "meditate", "meditation", "yoga" -> Icons.Default.SelfImprovement
    "water", "hydrate", "drink" -> Icons.Default.WaterDrop
    "headache", "migraine", "pain" -> Icons.Default.Warning
    "great mood", "happy", "good" -> Icons.Default.SentimentVerySatisfied
    "tired", "sleepy", "fatigue" -> Icons.Default.Bedtime
    "sick", "fever", "cold" -> Icons.Default.MedicalServices
    "fasting", "diet" -> Icons.Default.Restaurant
    "hiking", "walk" -> Icons.Default.DirectionsWalk
    else -> Icons.Default.Label
}

private val GreenLightColorScheme = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF1B5E20),
    secondary = Color(0xFF388E3C),
    secondaryContainer = Color(0xFFA5D6A7),
    onSecondaryContainer = Color(0xFF1B5E20),
    background = Color(0xFFF3F9F3),
    surface = Color(0xFFF8FCF8),
    surfaceVariant = Color(0xFFE2EFE3),
    onSurfaceVariant = Color(0xFF2E3B2F)
)

private val DefaultLightColorScheme = lightColorScheme(
    primary = Color(0xFF3F51B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF00164E),
    secondaryContainer = Color(0xFFDCE1FF),
    onSecondaryContainer = Color(0xFF1A237E)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF003910),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondaryContainer = Color(0xFF2E4032),
    onSecondaryContainer = Color(0xFFE8F5E9),
    background = Color(0xFF121212),
    surface = Color(0xFF1A1C1A),
    surfaceVariant = Color(0xFF262B26),
    onSurfaceVariant = Color(0xFFD0DDD0)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.get(this)
        ReminderWorker.scheduleDaily(this)

        setContent {
            val context = LocalContext.current
            val prefs = remember { context.getSharedPreferences("daypulse_prefs", Context.MODE_PRIVATE) }

            var themeMode by remember {
                val saved = prefs.getString("theme_mode", AppThemeMode.DEFAULT.name)
                mutableStateOf(
                    runCatching { AppThemeMode.valueOf(saved ?: AppThemeMode.DEFAULT.name) }
                        .getOrDefault(AppThemeMode.DEFAULT)
                )
            }
            var showWeekdays by remember { mutableStateOf(prefs.getBoolean("show_weekdays", true)) }
            var showWeekNumbers by remember { mutableStateOf(prefs.getBoolean("show_week_numbers", false)) }

            var customHabits by remember {
                val saved = prefs.getString("custom_habits", "") ?: ""
                mutableStateOf(saved.split("|").filter { it.isNotBlank() })
            }
            var customTags by remember {
                val saved = prefs.getString("custom_tags", "") ?: ""
                mutableStateOf(saved.split("|").filter { it.isNotBlank() })
            }

            // Which 4 are visible on the main screen
            var visibleHabits by remember {
                val saved = prefs.getString("visible_habits", "") ?: ""
                val list = saved.split("|").filter { it.isNotBlank() }
                mutableStateOf(if (list.isEmpty()) DefaultHabits else list.take(4))
            }
            var visibleTags by remember {
                val saved = prefs.getString("visible_tags", "") ?: ""
                val list = saved.split("|").filter { it.isNotBlank() }
                mutableStateOf(if (list.isEmpty()) DefaultTags else list.take(4))
            }

            val allHabits = (DefaultHabits + customHabits).distinct()
            val allTags = (DefaultTags + customTags).distinct()

            val colorScheme = when (themeMode) {
                AppThemeMode.DEFAULT -> DefaultLightColorScheme
                AppThemeMode.GREEN -> GreenLightColorScheme
                AppThemeMode.DARK -> DarkColorScheme
            }

            MaterialTheme(colorScheme = colorScheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DayPulseApp(
                        dao = db.logDao(),
                        showWeekdays = showWeekdays,
                        onShowWeekdaysChange = {
                            showWeekdays = it
                            prefs.edit().putBoolean("show_weekdays", it).apply()
                        },
                        showWeekNumbers = showWeekNumbers,
                        onShowWeekNumbersChange = {
                            showWeekNumbers = it
                            prefs.edit().putBoolean("show_week_numbers", it).apply()
                        },
                        themeMode = themeMode,
                        onThemeModeChange = {
                            themeMode = it
                            prefs.edit().putString("theme_mode", it.name).apply()
                        },
                        allHabits = allHabits,
                        visibleHabits = visibleHabits,
                        onAddHabit = { name ->
                            val clean = name.trim()
                            if (clean.isNotEmpty() && !allHabits.contains(clean)) {
                                val updated = customHabits + clean
                                customHabits = updated
                                prefs.edit().putString("custom_habits", updated.joinToString("|")).apply()
                            }
                        },
                        onToggleVisibleHabit = { name ->
                            val updated = if (visibleHabits.contains(name)) {
                                if (visibleHabits.size > 1) visibleHabits - name else visibleHabits
                            } else {
                                if (visibleHabits.size < 4) visibleHabits + name
                                else visibleHabits.drop(1) + name
                            }
                            visibleHabits = updated
                            prefs.edit().putString("visible_habits", updated.joinToString("|")).apply()
                        },
                        allTags = allTags,
                        visibleTags = visibleTags,
                        onAddTag = { name ->
                            val clean = name.trim()
                            if (clean.isNotEmpty() && !allTags.contains(clean)) {
                                val updated = customTags + clean
                                customTags = updated
                                prefs.edit().putString("custom_tags", updated.joinToString("|")).apply()
                            }
                        },
                        onToggleVisibleTag = { name ->
                            val updated = if (visibleTags.contains(name)) {
                                if (visibleTags.size > 1) visibleTags - name else visibleTags
                            } else {
                                if (visibleTags.size < 4) visibleTags + name
                                else visibleTags.drop(1) + name
                            }
                            visibleTags = updated
                            prefs.edit().putString("visible_tags", updated.joinToString("|")).apply()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DayPulseApp(
    dao: DailyLogDao,
    showWeekdays: Boolean,
    onShowWeekdaysChange: (Boolean) -> Unit,
    showWeekNumbers: Boolean,
    onShowWeekNumbersChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    allHabits: List<String>,
    visibleHabits: List<String>,
    onAddHabit: (String) -> Unit,
    onToggleVisibleHabit: (String) -> Unit,
    allTags: List<String>,
    visibleTags: List<String>,
    onAddTag: (String) -> Unit,
    onToggleVisibleTag: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val monthPrefix = currentMonth.format(DateTimeFormatter.ofPattern("yyyy-MM"))
    val monthLogs by dao.getLogsForMonth(monthPrefix).collectAsState(initial = emptyList())

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.CalendarMonth, null) },
                    label = { Text("Log", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.BarChart, null) },
                    label = { Text("Summary", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color(0xFF2E7D32),
                        indicatorColor = Color(0xFF2E7D32),
                        unselectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedTextColor = MaterialTheme.colorScheme.primary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Search, null) },
                    label = { Text("Search", fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color(0xFF1565C0),
                        indicatorColor = Color(0xFF1565C0),
                        unselectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedTextColor = MaterialTheme.colorScheme.primary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, null) },
                    label = { Text("Settings", fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal) },
                    colors = navColors
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> CalendarLogScreen(
                    dao = dao,
                    month = currentMonth,
                    selectedDate = selectedDate,
                    monthLogs = monthLogs,
                    showWeekdays = showWeekdays,
                    showWeekNumbers = showWeekNumbers,
                    habitOptions = visibleHabits,
                    tagOptions = visibleTags,
                    onMonthChange = { currentMonth = it },
                    onDateSelect = { selectedDate = it }
                )
                1 -> MonthlySummaryScreen(currentMonth, monthLogs)
                2 -> SearchScreen(dao) { dateStr ->
                    val parsed = LocalDate.parse(dateStr)
                    currentMonth = YearMonth.from(parsed)
                    selectedDate = parsed
                    selectedTab = 0
                }
                3 -> SettingsScreen(
                    dao = dao,
                    showWeekdays = showWeekdays,
                    onShowWeekdaysChange = onShowWeekdaysChange,
                    showWeekNumbers = showWeekNumbers,
                    onShowWeekNumbersChange = onShowWeekNumbersChange,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    allHabits = allHabits,
                    visibleHabits = visibleHabits,
                    onAddHabit = onAddHabit,
                    onToggleVisibleHabit = onToggleVisibleHabit,
                    allTags = allTags,
                    visibleTags = visibleTags,
                    onAddTag = onAddTag,
                    onToggleVisibleTag = onToggleVisibleTag
                )
            }
        }
    }
}

@Composable
fun CalendarLogScreen(
    dao: DailyLogDao,
    month: YearMonth,
    selectedDate: LocalDate,
    monthLogs: List<DailyLog>,
    showWeekdays: Boolean,
    showWeekNumbers: Boolean,
    habitOptions: List<String>,
    tagOptions: List<String>,
    onMonthChange: (YearMonth) -> Unit,
    onDateSelect: (LocalDate) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val isFutureDate = selectedDate.isAfter(today)

    val dateKey = selectedDate.toString()
    val currentLog by dao.getLogFlow(dateKey).collectAsState(initial = null)

    var noteText by remember(dateKey, currentLog) { mutableStateOf(currentLog?.note ?: "") }
    var reminderTime by remember(dateKey) { mutableStateOf("09:00") }
    var showSavedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(showSavedBanner) {
        if (showSavedBanner) {
            delay(1500)
            showSavedBanner = false
        }
    }

    val activeHabits = currentLog?.habitsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    val activeTags = currentLog?.tagsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    val dateColorsMap = remember(monthLogs) {
        monthLogs.associate { log ->
            val items = (log.tagsCsv.split(",") + log.habitsCsv.split(",")).filter { it.isNotBlank() }
            log.dateKey to items.map { getItemColor(it) }.distinct()
        }
    }

    val firstDayOfMonth = month.atDay(1)
    val startOffset = firstDayOfMonth.dayOfWeek.value % 7
    val allCells: List<LocalDate?> = List(startOffset) { null } +
        (1..month.lengthOfMonth()).map { month.atDay(it) }
    val rows = allCells.chunked(7).map { row ->
        if (row.size < 7) row + List(7 - row.size) { null } else row
    }
    val weekFields = remember { WeekFields.of(Locale.getDefault()) }

    val futureYellowBg = Color(0xFFFFF176)
    val futureYellowText = Color(0xFF212121)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Month header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onMonthChange(month.minusMonths(1)) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.ChevronLeft, "Previous month")
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { onMonthChange(month.plusMonths(1)) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.ChevronRight, "Next month")
            }
        }

        // Weekday Header (S M T W T F S)
        if (showWeekdays) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (showWeekNumbers) {
                    Text(
                        "Wk",
                        modifier = Modifier.width(26.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Calendar Rows (supports Week Numbers + Yellow highlight for future dates)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (showWeekNumbers) {
                        val refDay = week.firstOrNull { it != null }
                        val wkNum = refDay?.get(weekFields.weekOfWeekBasedYear())
                        Text(
                            text = wkNum?.let { "W$it" } ?: "",
                            modifier = Modifier.width(26.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(34.dp))
                        } else {
                            val isSelected = day == selectedDate
                            val isFuture = day.isAfter(today)
                            val colors = dateColorsMap[day.toString()] ?: emptyList()

                            val bgColor = when {
                                isSelected && isFuture -> Color(0xFFFBC02D) // Stronger yellow when selected
                                isSelected -> MaterialTheme.colorScheme.primary
                                isFuture -> futureYellowBg.copy(alpha = 0.65f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val textColor = when {
                                isFuture -> futureYellowText
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bgColor)
                                    .then(
                                        if (isSelected) Modifier.border(
                                            1.5.dp,
                                            if (isFuture) Color(0xFFE65100) else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(8.dp)
                                        ) else Modifier
                                    )
                                    .clickable { onDateSelect(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        color = textColor,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected || isFuture) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (colors.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            colors.take(4).forEach { dotColor ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected && !isFuture) Color.White else dotColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

        if (isFutureDate) {
            // Future Date Reminder UI
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.NotificationsActive, null, tint = Color(0xFFE65100), modifier = Modifier.size(18.dp))
                        Text(
                            "Future Reminder — ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF212121)
                        )
                    }
                    Text(
                        "Future dates cannot have past logs. Set a reminder time and save your note below.",
                        fontSize = 11.sp,
                        color = Color(0xFF5D4037)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Time: $reminderTime", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF212121))
                        OutlinedButton(
                            onClick = {
                                val parts = reminderTime.split(":")
                                val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
                                val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                TimePickerDialog(context, { _, hour, minute ->
                                    reminderTime = String.format("%02d:%02d", hour, minute)
                                }, h, m, true).show()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp), tint = Color.Black)
                            Spacer(Modifier.width(4.dp))
                            Text("Select Time", fontSize = 12.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            // Today / Past Date: Habits + Symptoms (max 4 visible each, with icons)
            Text(
                "Log for ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Text("Habits", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                habitOptions.take(4).forEach { habit ->
                    val itemColor = getItemColor(habit)
                    val selected = activeHabits.contains(habit)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) activeHabits - habit else activeHabits + habit
                            scope.launch {
                                dao.saveLog(DailyLog(dateKey, updated.joinToString(","), activeTags.joinToString(","), noteText))
                            }
                        },
                        leadingIcon = {
                            Icon(
                                getItemIcon(habit),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (selected) Color.White else itemColor
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = itemColor,
                            selectedLabelColor = Color.White
                        ),
                        label = { Text(habit, fontSize = 12.sp) }
                    )
                }
            }

            Text("Symptoms / Mood", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tagOptions.take(4).forEach { tag ->
                    val itemColor = getItemColor(tag)
                    val selected = activeTags.contains(tag)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) activeTags - tag else activeTags + tag
                            scope.launch {
                                dao.saveLog(DailyLog(dateKey, activeHabits.joinToString(","), updated.joinToString(","), noteText))
                            }
                        },
                        leadingIcon = {
                            Icon(
                                getItemIcon(tag),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (selected) Color.White else itemColor
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = itemColor,
                            selectedLabelColor = Color.White
                        ),
                        label = { Text(tag, fontSize = 12.sp) }
                    )
                }
            }
        }

        // Daily note box (stays visible for both past/today and future reminders)
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = {
                Text(
                    if (isFutureDate) "Reminder note..."
                    else "Daily note (e.g., had a headache, fasting, running, tired, hiking)",
                    fontSize = 12.sp
                )
            },
            modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = 60.dp),
            maxLines = 4
        )

        // Pinned Save Button
        Button(
            onClick = {
                scope.launch {
                    val savedNote = if (isFutureDate && !noteText.startsWith("[Reminder ")) {
                        "[Reminder $reminderTime] $noteText".trim()
                    } else noteText
                    dao.saveLog(
                        DailyLog(
                            dateKey = dateKey,
                            habitsCsv = if (isFutureDate) "" else activeHabits.joinToString(","),
                            tagsCsv = if (isFutureDate) "" else activeTags.joinToString(","),
                            note = savedNote
                        )
                    )
                    noteText = savedNote
                    showSavedBanner = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                when {
                    showSavedBanner -> "Saved!"
                    isFutureDate -> "Save Reminder & Note"
                    else -> "Save Note"
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MonthlySummaryScreen(month: YearMonth, logs: List<DailyLog>) {
    val habitCounts = mutableMapOf<String, Int>()
    val tagCounts = mutableMapOf<String, Int>()

    logs.forEach { log ->
        log.habitsCsv.split(",").filter { it.isNotBlank() }.forEach {
            habitCounts[it] = (habitCounts[it] ?: 0) + 1
        }
        log.tagsCsv.split(",").filter { it.isNotBlank() }.forEach {
            tagCounts[it] = (tagCounts[it] ?: 0) + 1
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "${month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} Summary",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text("Total logged days: ${logs.size}", color = MaterialTheme.colorScheme.secondary)
        }
        item { Text("Habits", style = MaterialTheme.typography.titleMedium) }
        items(habitCounts.entries.toList()) { (name, count) ->
            SummaryCard(name, "$count day(s)", getItemColor(name), getItemIcon(name))
        }
        item { Text("Symptoms & Moods", style = MaterialTheme.typography.titleMedium) }
        items(tagCounts.entries.toList()) { (name, count) ->
            SummaryCard(name, "$count day(s)", getItemColor(name), getItemIcon(name))
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String, dotColor: Color, icon: ImageVector) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = dotColor, modifier = Modifier.size(20.dp))
                Text(title, fontWeight = FontWeight.Medium)
            }
            Text(value, fontWeight = FontWeight.Bold, color = dotColor)
        }
    }
}

@Composable
fun SearchScreen(dao: DailyLogDao, onResultClick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results by dao.searchLogs(query).collectAsState(initial = emptyList())

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search headache, workout, reminder, notes...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results) { log ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onResultClick(log.dateKey) }) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(log.dateKey, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (log.habitsCsv.isNotBlank()) Text("Habits: ${log.habitsCsv}")
                        if (log.tagsCsv.isNotBlank()) Text("Tags: ${log.tagsCsv}")
                        if (log.note.isNotBlank()) Text(log.note)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    dao: DailyLogDao,
    showWeekdays: Boolean,
    onShowWeekdaysChange: (Boolean) -> Unit,
    showWeekNumbers: Boolean,
    onShowWeekNumbersChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    allHabits: List<String>,
    visibleHabits: List<String>,
    onAddHabit: (String) -> Unit,
    onToggleVisibleHabit: (String) -> Unit,
    allTags: List<String>,
    visibleTags: List<String>,
    onAddTag: (String) -> Unit,
    onToggleVisibleTag: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupStatus by remember { mutableStateOf("") }
    var newHabitText by remember { mutableStateOf("") }
    var newTagText by remember { mutableStateOf("") }

    // Export backup to a chosen location
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = buildBackupJson(dao.getAllLogsOnce())
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    backupStatus = "Backup exported successfully!"
                }.onFailure {
                    backupStatus = "Export failed: ${it.message}"
                }
            }
        }
    }

    // Import backup from a JSON file
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    } ?: ""
                    val logs = parseBackupJson(json)
                    dao.saveLogs(logs)
                    backupStatus = "Imported ${logs.size} log(s) successfully!"
                }.onFailure {
                    backupStatus = "Import failed: invalid backup file."
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Calendar Display Toggles
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Weekdays", fontWeight = FontWeight.SemiBold)
                            Text("Display Days (S M T W T F S)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = showWeekdays, onCheckedChange = onShowWeekdaysChange)
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Week Numbers", fontWeight = FontWeight.SemiBold)
                            Text("Display W1–W52 next to calendar rows", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = showWeekNumbers, onCheckedChange = onShowWeekNumbersChange)
                    }
                }
            }
        }

        // Custom Habits Manager (max 4 visible on main screen)
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom Habits (pick up to 4 for main screen)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newHabitText,
                            onValueChange = { newHabitText = it },
                            label = { Text("New habit (e.g., Fasting)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Button(onClick = {
                            if (newHabitText.isNotBlank()) {
                                onAddHabit(newHabitText)
                                newHabitText = ""
                            }
                        }) { Text("Add") }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allHabits.forEach { habit ->
                            val selected = visibleHabits.contains(habit)
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleVisibleHabit(habit) },
                                leadingIcon = {
                                    Icon(getItemIcon(habit), null, modifier = Modifier.size(16.dp), tint = if (selected) Color.White else getItemColor(habit))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = getItemColor(habit),
                                    selectedLabelColor = Color.White
                                ),
                                label = { Text(habit, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // Custom Symptoms / Moods Manager (max 4 visible on main screen)
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom Symptoms / Mood (pick up to 4)", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newTagText,
                            onValueChange = { newTagText = it },
                            label = { Text("New mood/symptom") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Button(onClick = {
                            if (newTagText.isNotBlank()) {
                                onAddTag(newTagText)
                                newTagText = ""
                            }
                        }) { Text("Add") }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allTags.forEach { tag ->
                            val selected = visibleTags.contains(tag)
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleVisibleTag(tag) },
                                leadingIcon = {
                                    Icon(getItemIcon(tag), null, modifier = Modifier.size(16.dp), tint = if (selected) Color.White else getItemColor(tag))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = getItemColor(tag),
                                    selectedLabelColor = Color.White
                                ),
                                label = { Text(tag, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // Theme Selector
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("App Theme", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Backup & Restore
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Export, import, or share your logs as a JSON backup file so you never lose data when changing phones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("DayPulse_Backup.json") },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Export", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Import", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val json = buildBackupJson(dao.getAllLogsOnce())
                                        val file = File(context.cacheDir, "DayPulse_Backup.json")
                                        file.writeText(json, Charsets.UTF_8)
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share DayPulse Backup"))
                                    }.onFailure {
                                        backupStatus = "Share failed: ${it.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Share", fontSize = 12.sp)
                        }
                    }
                    if (backupStatus.isNotBlank()) {
                        Text(backupStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // About App & Developer Info
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("DayPulse — Daily habit, mood & symptom tracker", style = MaterialTheme.typography.bodyMedium)
                    Text("Version: 1.4", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text("Developer: Prem", fontWeight = FontWeight.Medium)
                    Text("ID: prem5588", style = MaterialTheme.typography.bodySmall)
                    Text("Email: prem5588s@gmail.com", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // General Privacy Policy
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Privacy Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "• Offline-First Storage: All habits, moods, symptoms, and daily notes are stored locally on your device using Room Database.\n" +
                        "• Backups & Portability: Your backup files are stored locally on your device and can be exported, imported, or shared whenever you choose.\n" +
                        "• No Data Collection: DayPulse does not collect, sell, transmit, or share your personal data with external servers or third parties.\n" +
                        "• User Control: Clearing the app's storage or uninstalling DayPulse permanently removes all saved logs.\n" +
                        "• Support: For questions or feedback, contact prem5588s@gmail.com.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun buildBackupJson(logs: List<DailyLog>): String {
    val array = JSONArray()
    logs.forEach { log ->
        val obj = JSONObject().apply {
            put("dateKey", log.dateKey)
            put("habitsCsv", log.habitsCsv)
            put("tagsCsv", log.tagsCsv)
            put("note", log.note)
        }
        array.put(obj)
    }
    return array.toString(2)
}

private fun parseBackupJson(json: String): List<DailyLog> {
    val array = JSONArray(json)
    val result = mutableListOf<DailyLog>()
    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        result.add(
            DailyLog(
                dateKey = obj.getString("dateKey"),
                habitsCsv = obj.optString("habitsCsv", ""),
                tagsCsv = obj.optString("tagsCsv", ""),
                note = obj.optString("note", "")
            )
        )
    }
    return result
}
