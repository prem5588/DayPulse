package com.example.daypulse

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

enum class AppThemeMode(val label: String) {
    DEFAULT("Default"),
    GREEN("Green"),
    DARK("Dark")
}

private fun getItemColor(name: String): Color = when (name) {
    // Habits
    "Workout" -> Color(0xFFFF9800)    // Orange
    "Read" -> Color(0xFF9C27B0)       // Purple
    "Meditate" -> Color(0xFF4CAF50)   // Green
    "Water" -> Color(0xFF2196F3)      // Blue
    // Symptoms / Mood
    "Headache" -> Color(0xFFE53935)   // Red
    "Great Mood" -> Color(0xFF009688) // Teal
    "Tired" -> Color(0xFFFFC107)      // Amber
    "Sick" -> Color(0xFFE91E63)       // Pink
    else -> Color(0xFF607D8B)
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
            var showWeekdays by remember {
                mutableStateOf(prefs.getBoolean("show_weekdays", true))
            }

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
                        onShowWeekdaysChange = { enabled ->
                            showWeekdays = enabled
                            prefs.edit().putBoolean("show_weekdays", enabled).apply()
                        },
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            prefs.edit().putString("theme_mode", mode.name).apply()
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
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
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
                    label = {
                        Text(
                            "Log",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.BarChart, null) },
                    label = {
                        Text(
                            "Summary",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    },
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
                    label = {
                        Text(
                            "Search",
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium
                        )
                    },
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
                    label = {
                        Text(
                            "Settings",
                            fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal
                        )
                    },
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
                    showWeekdays = showWeekdays,
                    onShowWeekdaysChange = onShowWeekdaysChange,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange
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
    onMonthChange: (YearMonth) -> Unit,
    onDateSelect: (LocalDate) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dateKey = selectedDate.toString()
    val currentLog by dao.getLogFlow(dateKey).collectAsState(initial = null)

    var noteText by remember(dateKey, currentLog) { mutableStateOf(currentLog?.note ?: "") }
    var showSavedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(showSavedBanner) {
        if (showSavedBanner) {
            delay(1500)
            showSavedBanner = false
        }
    }

    val activeHabits = currentLog?.habitsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    val activeTags = currentLog?.tagsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    val habitOptions = listOf("Workout", "Read", "Meditate", "Water")
    val tagOptions = listOf("Headache", "Great Mood", "Tired", "Sick")

    // Map each dateKey to the list of colors for its logged habits + tags
    val dateColorsMap = remember(monthLogs) {
        monthLogs.associate { log ->
            val items = (log.tagsCsv.split(",") + log.habitsCsv.split(","))
                .filter { it.isNotBlank() }
            val colors = items.map { getItemColor(it) }.distinct()
            log.dateKey to colors
        }
    }

    // Offset so the 1st of the month lands under the right S M T W T F S column
    val firstDayOfMonth = month.atDay(1)
    val startOffset = firstDayOfMonth.dayOfWeek.value % 7 // Sunday = 0, Monday = 1, ..., Saturday = 6
    val calendarCells: List<LocalDate?> = List(startOffset) { null } +
        (1..month.lengthOfMonth()).map { month.atDay(it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Month header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onMonthChange(month.minusMonths(1)) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.ChevronLeft, "Previous month")
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { onMonthChange(month.plusMonths(1)) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.ChevronRight, "Next month")
            }
        }

        // Optional Weekday Header (S M T W T F S)
        if (showWeekdays) {
            Row(modifier = Modifier.fillMaxWidth()) {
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

        // Compact Calendar Grid with color-coded dots
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp, max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            userScrollEnabled = false
        ) {
            items(calendarCells) { day ->
                if (day == null) {
                    Spacer(modifier = Modifier.aspectRatio(1.1f))
                } else {
                    val isSelected = day == selectedDate
                    val colors = dateColorsMap[day.toString()] ?: emptyList()

                    Box(
                        modifier = Modifier
                            .aspectRatio(1.1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onDateSelect(day) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = day.dayOfMonth.toString(),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                            if (colors.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    colors.take(4).forEach { dotColor ->
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) Color.White else dotColor
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

        // Selected Date Title
        Text(
            "Log for ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        // Habits row with color indicators
        Text("Habits", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            habitOptions.forEach { habit ->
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
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else itemColor)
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

        // Symptoms / Mood row with color indicators
        Text("Symptoms / Mood", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tagOptions.forEach { tag ->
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
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else itemColor)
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

        // Flexible note box that fills remaining space without pushing Save off-screen
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Daily note (e.g., had a headache, fasting, running, tired, hiking)", fontSize = 12.sp) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 64.dp),
            maxLines = 4
        )

        // Pinned Save button
        Button(
            onClick = {
                scope.launch {
                    dao.saveLog(DailyLog(dateKey, activeHabits.joinToString(","), activeTags.joinToString(","), noteText))
                    showSavedBanner = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                if (showSavedBanner) "Saved!" else "Save Note",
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
            SummaryCard(name, "$count day(s)", getItemColor(name))
        }
        item { Text("Symptoms & Moods", style = MaterialTheme.typography.titleMedium) }
        items(tagCounts.entries.toList()) { (name, count) ->
            SummaryCard(name, "$count day(s)", getItemColor(name))
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String, dotColor: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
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
            label = { Text("Search headache, workout, notes...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onResultClick(log.dateKey) }
                ) {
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
    showWeekdays: Boolean,
    onShowWeekdaysChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Display Options
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Weekdays", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Display Days (S M T W T F S) on calendar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showWeekdays,
                        onCheckedChange = onShowWeekdaysChange
                    )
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

        // About App & Developer Info
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("DayPulse — Daily habit, mood & symptom tracker", style = MaterialTheme.typography.bodyMedium)
                    Text("Version: 1.0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
