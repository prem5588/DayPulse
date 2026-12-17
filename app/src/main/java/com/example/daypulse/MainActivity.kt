package com.example.daypulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.get(this)
        ReminderWorker.scheduleDaily(this)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DayPulseApp(db.logDao())
                }
            }
        }
    }
}

@Composable
fun DayPulseApp(dao: DailyLogDao) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val monthPrefix = currentMonth.format(DateTimeFormatter.ofPattern("yyyy-MM"))
    val monthLogs by dao.getLogsForMonth(monthPrefix).collectAsState(initial = emptyList())

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.CalendarMonth, null) },
                    label = { Text("Log") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.BarChart, null) },
                    label = { Text("Summary") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Search, null) },
                    label = { Text("Search") }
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
    onMonthChange: (YearMonth) -> Unit,
    onDateSelect: (LocalDate) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dateKey = selectedDate.toString()
    val currentLog by dao.getLogFlow(dateKey).collectAsState(initial = null)

    var noteText by remember(dateKey, currentLog) { mutableStateOf(currentLog?.note ?: "") }
    val activeHabits = currentLog?.habitsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    val activeTags = currentLog?.tagsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    val habitOptions = listOf("Workout", "Read", "Meditate", "Water")
    val tagOptions = listOf("Headache", "Great Mood", "Tired", "Sick")
    val loggedDates = monthLogs.filter { it.habitsCsv.isNotBlank() || it.tagsCsv.isNotBlank() || it.note.isNotBlank() }
        .map { it.dateKey }.toSet()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(Icons.Default.ChevronLeft, "Previous month")
                }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(Icons.Default.ChevronRight, "Next month")
                }
            }
        }

        item {
            val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(230.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(days) { day ->
                    val isSelected = day == selectedDate
                    val hasData = loggedDates.contains(day.toString())
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(CircleShape)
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
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (hasData) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Log for ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text("Habits", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                habitOptions.forEach { habit ->
                    FilterChip(
                        selected = activeHabits.contains(habit),
                        onClick = {
                            val updated = if (activeHabits.contains(habit)) activeHabits - habit else activeHabits + habit
                            scope.launch {
                                dao.saveLog(DailyLog(dateKey, updated.joinToString(","), activeTags.joinToString(","), noteText))
                            }
                        },
                        label = { Text(habit) }
                    )
                }
            }
        }

        item {
            Text("Symptoms / Mood", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tagOptions.forEach { tag ->
                    FilterChip(
                        selected = activeTags.contains(tag),
                        onClick = {
                            val updated = if (activeTags.contains(tag)) activeTags - tag else activeTags + tag
                            scope.launch {
                                dao.saveLog(DailyLog(dateKey, activeHabits.joinToString(","), updated.joinToString(","), noteText))
                            }
                        },
                        label = { Text(tag) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Daily note (e.g., had a headache)") },
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        dao.saveLog(DailyLog(dateKey, activeHabits.joinToString(","), activeTags.joinToString(","), noteText))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Note")
            }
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
            SummaryCard(name, "$count day(s)")
        }
        item { Text("Symptoms & Moods", style = MaterialTheme.typography.titleMedium) }
        items(tagCounts.entries.toList()) { (name, count) ->
            SummaryCard(name, "$count day(s)")
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
