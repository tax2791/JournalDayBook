@file:OptIn(ExperimentalMaterial3Api::class)

package database

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.GlobalCalculatorOverlay
import java.text.SimpleDateFormat
import java.util.*

@SuppressLint("SimpleDateFormat")
@Composable
fun SmartNoteScreen(viewModel: MealViewModel) {
    val context = LocalContext.current
    val allNotes by viewModel.allSmartNotes.collectAsState(initial = emptyList())

    // Check and request Notification permission on Android 13+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(context, "Please allow Notifications permission to receive Reminder Alarms", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // --- Search & Filter States ---
    var searchQuery by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("All") }
    var globalFontScale by remember { mutableFloatStateOf(1.0f) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    var fromDateStr by remember { mutableStateOf("") }
    var toDateStr by remember { mutableStateOf("") }

    // --- Dialog States for View / Add / Edit / Delete / Reminder ---
    var noteToViewId by remember { mutableStateOf<Long?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var startNoteWithVoice by remember { mutableStateOf(false) }
    var noteToEdit by remember { mutableStateOf<SmartNote?>(null) }
    var noteToDelete by remember { mutableStateOf<SmartNote?>(null) }
    var noteForReminder by remember { mutableStateOf<SmartNote?>(null) }

    // --- Available Tags ---
    val defaultTags = listOf("General", "Personal", "Work", "Urgent", "Finance", "Ideas")
    val allAvailableTags by remember(allNotes) {
        derivedStateOf {
            val customFromDb = allNotes.asSequence()
                .map { parseNoteDesign(it.tag).cleanTag }
                .filter { it.isNotBlank() && (it !in defaultTags) }
                .distinct()
                .toList()
            listOf("All") + defaultTags + customFromDb
        }
    }

    // --- Filter Logic ---
    val filteredNotes by remember(allNotes, searchQuery, selectedTag, fromDateStr, toDateStr) {
        derivedStateOf {
            allNotes.filter { note ->
                val noteDateStr = dateFormat.format(note.date)
                val cleanTag = parseNoteDesign(note.tag).cleanTag

                val matchesSearch = searchQuery.isBlank() ||
                        note.title.contains(searchQuery, ignoreCase = true) ||
                        note.content.contains(searchQuery, ignoreCase = true)

                val matchesTag = selectedTag == "All" || cleanTag.equals(selectedTag, ignoreCase = true)

                val matchesDate = (fromDateStr.isEmpty() || noteDateStr >= fromDateStr) &&
                        (toDateStr.isEmpty() || noteDateStr <= toDateStr)

                matchesSearch && matchesTag && matchesDate
            }
        }
    }

    fun showDatePicker(initialDateStr: String, onDateSelected: (String) -> Unit) {
        val calendar = Calendar.getInstance()
        if (initialDateStr.isNotEmpty()) {
            try {
                dateFormat.parse(initialDateStr)?.let { calendar.time = it }
            } catch (_: Exception) {}
        }
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selected = Calendar.getInstance().apply { set(year, month, dayOfMonth) }.time
                onDateSelected(dateFormat.format(selected))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        containerColor = Color(0xFFF4F6F9),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "📝 Smart Notes & Reminders",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF002B49)
                        )
                        Text(
                            text = "⚡ Auto-Syncs with Google Drive",
                            fontSize = 11.sp,
                            color = Color(0xFF2E7D32),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                actions = {},
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        noteToEdit = null
                        startNoteWithVoice = true
                        showNoteDialog = true
                    },
                    containerColor = Color(0xFFE11D48),
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "New Voice Note"
                    )
                }

                ExtendedFloatingActionButton(
                    onClick = {
                        noteToEdit = null
                        startNoteWithVoice = false
                        showNoteDialog = true
                    },
                    containerColor = Color(0xFF1565C0),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Note")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Note", fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF4F6F9))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BannerAdView()
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            ActiveNoteAlarmBanner()

            // --- Search Bar ---
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search notes by title or content...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color.White,
                    focusedContainerColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // --- Filter Panel (Date Range & Tag Chips) ---
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    // Date Filter Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker(fromDateStr) { fromDateStr = it } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (fromDateStr.isEmpty()) "From Date" else "From: $fromDateStr",
                                fontSize = 12.sp,
                                color = Color(0xFF0D47A1)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.DateRange, contentDescription = "From Date", modifier = Modifier.size(16.dp))
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        OutlinedButton(
                            onClick = { showDatePicker(toDateStr) { toDateStr = it } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (toDateStr.isEmpty()) "To Date" else "To: $toDateStr",
                                fontSize = 12.sp,
                                color = Color(0xFF0D47A1)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.DateRange, contentDescription = "To Date", modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Font Zoom & Reset Control Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Zoom Text:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFE3F2FD),
                                border = BorderStroke(0.5.dp, Color(0xFF90CAF9)),
                                modifier = Modifier.clickable {
                                    globalFontScale = (globalFontScale - 0.15f).coerceAtLeast(0.7f)
                                }
                            ) {
                                Text("A- Minimise", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0), modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                            }

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFE3F2FD),
                                border = BorderStroke(0.5.dp, Color(0xFF90CAF9)),
                                modifier = Modifier.clickable {
                                    globalFontScale = (globalFontScale + 0.15f).coerceAtMost(1.5f)
                                }
                            ) {
                                Text("A+ Maximise", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0), modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                            }
                        }

                        if (fromDateStr.isNotEmpty() || toDateStr.isNotEmpty() || selectedTag != "All" || searchQuery.isNotEmpty() || globalFontScale != 1.0f) {
                            TextButton(
                                onClick = {
                                    fromDateStr = ""
                                    toDateStr = ""
                                    selectedTag = "All"
                                    searchQuery = ""
                                    globalFontScale = 1.0f
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Reset Filters", fontSize = 12.sp, color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Tag Filter Scrollable Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allAvailableTags.forEach { tag ->
                            val isSelected = selectedTag == tag

                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedTag = tag },
                                label = {
                                    Text(
                                        text = if (tag == "All") "🏷️ All Notes" else "# $tag",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF1565C0),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // --- Notes List Area ---
            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📝", fontSize = 42.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (allNotes.isEmpty()) "No notes created yet." else "No notes match the selected filters.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.Gray
                        )
                        Text(
                            text = "Tap '+ New Note' to create a smart note.",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredNotes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            dateFormat = dateFormat,
                            globalFontScale = globalFontScale,
                            onOpenFullScreen = {
                                noteToViewId = note.id
                            },
                            onEdit = {
                                noteToEdit = note
                                showNoteDialog = true
                            },
                            onDelete = {
                                noteToDelete = note
                            },
                            onSetReminder = {
                                noteForReminder = note
                            },
                            onToggleCheckbox = { lineIndex ->
                                val updatedContent = toggleCheckboxInContent(note.content, lineIndex)
                                if (updatedContent != note.content) {
                                    viewModel.updateSmartNote(note.copy(content = updatedContent), context)
                                }
                            }
                        )
                    }
                }
            }
        }

        // --- Full-Screen Note Viewer / Reader Dialog ---
        val viewingNote = remember(noteToViewId, allNotes) {
            noteToViewId?.let { id -> allNotes.firstOrNull { it.id == id } }
        }
        viewingNote?.let { note ->
            FullScreenNoteViewerDialog(
                note = note,
                dateFormat = dateFormat,
                globalFontScale = globalFontScale,
                onMinimize = { noteToViewId = null },
                onEdit = {
                    noteToEdit = note
                    showNoteDialog = true
                },
                onDelete = {
                    noteToDelete = note
                    noteToViewId = null
                },
                onSetReminder = {
                    noteForReminder = note
                },
                onToggleCheckbox = { lineIndex ->
                    val updatedContent = toggleCheckboxInContent(note.content, lineIndex)
                    if (updatedContent != note.content) {
                        viewModel.updateSmartNote(note.copy(content = updatedContent), context)
                    }
                }
            )
        }

        // --- Add / Edit Note Dialog ---
        if (showNoteDialog) {
            AddEditNoteDialog(
                initialNote = noteToEdit,
                defaultTags = defaultTags,
                dateFormat = dateFormat,
                autoStartVoice = startNoteWithVoice,
                onDismiss = {
                    showNoteDialog = false
                    startNoteWithVoice = false
                },
                onSave = { title, content, encodedTag, date ->
                    if (noteToEdit != null) {
                        val updated = noteToEdit!!.copy(
                            title = title,
                            content = content,
                            tag = encodedTag,
                            date = date
                        )
                        viewModel.updateSmartNote(updated, context)
                        Toast.makeText(context, "Note updated & synced ✅", Toast.LENGTH_SHORT).show()
                    } else {
                        val newNote = SmartNote(
                            title = title,
                            content = content,
                            tag = encodedTag,
                            date = date
                        )
                        viewModel.addSmartNote(newNote, context)
                        Toast.makeText(context, "Note saved & synced ✅", Toast.LENGTH_SHORT).show()
                    }
                    showNoteDialog = false
                    startNoteWithVoice = false
                }
            )
        }

        // --- Delete Confirmation Dialog ---
        noteToDelete?.let { note ->
            AlertDialog(
                onDismissRequest = { noteToDelete = null },
                title = {
                    Text("🗑️ Delete Note", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                },
                text = {
                    Text("Are you sure you want to delete note \"${note.title}\"?\nThis will update your Google Drive backup automatically.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteSmartNote(note, context)
                            Toast.makeText(context, "Note deleted & synced ✅", Toast.LENGTH_SHORT).show()
                            noteToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                    ) {
                        Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { noteToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // --- Reminder Dialog ---
        noteForReminder?.let { note ->
            SetReminderDialog(
                note = note,
                dateFormat = dateFormat,
                onReminderSaved = { reminderMillis, repeatMode ->
                    val currentDesign = parseNoteDesign(note.tag)
                    val updatedTag = encodeNoteDesign(
                        tag = currentDesign.cleanTag,
                        themeIdx = currentDesign.themeIdx,
                        fontIdx = currentDesign.fontIdx,
                        textColorIdx = currentDesign.textColorIdx,
                        hasReminder = true,
                        fontSizeIdx = currentDesign.fontSizeIdx,
                        reminderDateMillis = reminderMillis,
                        repeatMode = repeatMode
                    )
                    viewModel.updateSmartNote(note.copy(tag = updatedTag), context)
                    Toast.makeText(context, "Reminder saved & synced ✅", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { noteForReminder = null }
            )
        }

        GlobalCalculatorOverlay()
    }
}

// --- Note Palette & Design Helpers ---

data class NoteDesignConfig(
    val cleanTag: String,
    val themeIdx: Int,
    val fontIdx: Int,
    val textColorIdx: Int,
    val hasReminder: Boolean,
    val fontSizeIdx: Int,
    val reminderDateMillis: Long = 0L,
    val repeatMode: String = "One-Time"
)

fun parseNoteDesign(rawTag: String): NoteDesignConfig {
    if (!rawTag.contains("|")) {
        return NoteDesignConfig(rawTag.ifBlank { "General" }, 0, 0, 0, false, 1, 0L, "One-Time")
    }

    val parts = rawTag.split("|")
    val cleanTag = parts.firstOrNull()?.ifBlank { "General" } ?: "General"

    var theme = 0
    var font = 0
    var textColor = 0
    var hasReminder = false
    var fontSize = 1 // Default 1 = Regular 14sp
    var reminderDateMillis = 0L
    var repeatMode = "One-Time"

    parts.drop(1).forEach { part ->
        val kv = part.split(":")
        if (kv.size == 2) {
            when (kv[0].lowercase(Locale.getDefault())) {
                "theme" -> theme = kv[1].toIntOrNull() ?: 0
                "font" -> font = kv[1].toIntOrNull() ?: 0
                "text" -> textColor = kv[1].toIntOrNull() ?: 0
                "rem" -> hasReminder = kv[1] == "1" || kv[1].equals("true", ignoreCase = true)
                "size" -> fontSize = kv[1].toIntOrNull() ?: 1
                "remdate" -> reminderDateMillis = kv[1].toLongOrNull() ?: 0L
                "remrepeat" -> repeatMode = kv[1].ifBlank { "One-Time" }
            }
        }
    }

    return NoteDesignConfig(cleanTag, theme, font, textColor, hasReminder, fontSize, reminderDateMillis, repeatMode)
}

fun encodeNoteDesign(
    tag: String,
    themeIdx: Int,
    fontIdx: Int,
    textColorIdx: Int,
    hasReminder: Boolean,
    fontSizeIdx: Int = 1,
    reminderDateMillis: Long = 0L,
    repeatMode: String = "One-Time"
): String {
    val remFlag = if (hasReminder) "1" else "0"
    val remDatePart = if (hasReminder && reminderDateMillis > 0L) "|remDate:$reminderDateMillis" else ""
    val remRepeatPart = if (hasReminder) "|remRepeat:${repeatMode.ifBlank { "One-Time" }}" else ""
    return "${tag.trim()}|theme:$themeIdx|font:$fontIdx|text:$textColorIdx|rem:$remFlag|size:$fontSizeIdx$remDatePart$remRepeatPart"
}

data class NotePalette(
    val cardBg: Color,
    val borderColor: Color,
    val defaultTitleColor: Color,
    val tagBg: Color,
    val tagColor: Color,
    val name: String
)

val cardThemes = listOf(
    NotePalette(Color(0xFFFFF0F3), Color(0xFFFFCCD5), Color(0xFF880E4F), Color(0xFFFF4081).copy(alpha = 0.2f), Color(0xFFC2185B), "Soft Rose 🌸"),
    NotePalette(Color(0xFFE8F5E9), Color(0xFFC8E6C9), Color(0xFF1B5E20), Color(0xFF4CAF50).copy(alpha = 0.2f), Color(0xFF2E7D32), "Mint Green 🌿"),
    NotePalette(Color(0xFFFFF3E0), Color(0xFFFFCC80), Color(0xFFE65100), Color(0xFFFF9800).copy(alpha = 0.2f), Color(0xFFF57C00), "Peach 🍊"),
    NotePalette(Color(0xFFE8EAF6), Color(0xFFC5CAE9), Color(0xFF1A237E), Color(0xFF3F51B5).copy(alpha = 0.2f), Color(0xFF303F9F), "Lavender 🌊"),
    NotePalette(Color(0xFFF3E5F5), Color(0xFFCE93D8), Color(0xFF4A148C), Color(0xFF9C27B0).copy(alpha = 0.2f), Color(0xFF7B1FA2), "Soft Purple 💜"),
    NotePalette(Color(0xFFE0F7FA), Color(0xFF80DEEA), Color(0xFF004D40), Color(0xFF00BCD4).copy(alpha = 0.2f), Color(0xFF00838F), "Soft Cyan 🩵"),
    NotePalette(Color(0xFFFFFDE7), Color(0xFFFFF59D), Color(0xFFF57F17), Color(0xFFFFEB3B).copy(alpha = 0.25f), Color(0xFFF57F17), "Sunshine ☀️"),
    NotePalette(Color(0xFF1E293B), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF3B82F6).copy(alpha = 0.25f), Color(0xFF60A5FA), "Dark Midnight 🖤"),
    NotePalette(Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFF0F172A), Color(0xFF64748B).copy(alpha = 0.14f), Color(0xFF334155), "Pure White 🤍"),
    NotePalette(Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFF0C4A6E), Color(0xFF0284C7).copy(alpha = 0.18f), Color(0xFF0369A1), "Sky Blue 💧"),
    NotePalette(Color(0xFFFFFBEB), Color(0xFFFDE68A), Color(0xFF78350F), Color(0xFFD97706).copy(alpha = 0.18f), Color(0xFFB45309), "Warm Cream 🍦"),
    NotePalette(Color(0xFFECFDF5), Color(0xFF6EE7B7), Color(0xFF064E3B), Color(0xFF10B981).copy(alpha = 0.18f), Color(0xFF047857), "Sage Mist 🍃"),
    NotePalette(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFFE0F2FE), Color(0xFF38BDF8).copy(alpha = 0.22f), Color(0xFF7DD3FC), "Deep Navy 🌌"),
    NotePalette(Color(0xFF14261C), Color(0xFF166534), Color(0xFFDCFCE7), Color(0xFF4ADE80).copy(alpha = 0.22f), Color(0xFF86EFAC), "Forest Night 🌲"),
    NotePalette(Color(0xFF231932), Color(0xFF6B21A8), Color(0xFFF3E8FF), Color(0xFFC084FC).copy(alpha = 0.22f), Color(0xFFD8B4FE), "Plum Night 🍇"),
    NotePalette(Color(0xFF18181B), Color(0xFF3F3F46), Color(0xFFFAFAFA), Color(0xFFA1A1AA).copy(alpha = 0.22f), Color(0xFFE4E4E7), "Charcoal Dark 🌑")
)

val fontFamilies = listOf(
    FontFamily.SansSerif to "Sans-Serif 📐",
    FontFamily.Serif to "Serif ✒️",
    FontFamily.Monospace to "Monospace 💻",
    FontFamily.Cursive to "Cursive 🎨"
)

val textColors = listOf(
    Color.Unspecified to "Auto",
    Color(0xFF0D47A1) to "Royal Blue",
    Color(0xFF1B5E20) to "Forest Green",
    Color(0xFFB71C1C) to "Ruby Red",
    Color(0xFF4A148C) to "Deep Purple",
    Color(0xFFE65100) to "Amber",
    Color(0xFF0F172A) to "Ink Black",
    Color(0xFFF8FAFC) to "Crisp White",
    Color(0xFF0284C7) to "Ocean Blue",
    Color(0xFF0F766E) to "Teal",
    Color(0xFFBE185D) to "Rose Pink",
    Color(0xFFCA8A04) to "Gold"
)

val fontSizesList = listOf(
    Pair(14.sp, 12.sp) to "Small 🔠",
    Pair(16.sp, 14.sp) to "Regular 🔠",
    Pair(19.sp, 17.sp) to "Large 🔠",
    Pair(23.sp, 20.sp) to "XL 🔠"
)

data class FormattedLine(
    val type: LineType,
    val text: String,
    val isChecked: Boolean = false,
    val number: Int = 1,
    val lineIndex: Int = 0
)

enum class LineType {
    PLAIN,
    BULLET,
    SQUARE,
    CHECKBOX,
    NUMBERED
}

fun toggleCheckboxInContent(rawContent: String, lineIndex: Int): String {
    val lines = rawContent.split("\n").toMutableList()
    if (lineIndex !in lines.indices) return rawContent
    val line = lines[lineIndex]
    val leadingWhitespace = line.takeWhile { it.isWhitespace() }
    val trimmed = line.trim()
    val updatedTrimmed = when {
        trimmed.startsWith("☑") -> "☐" + trimmed.drop(1)
        trimmed.startsWith("☐") -> "☑" + trimmed.drop(1)
        trimmed.startsWith("[x]", ignoreCase = true) -> "[ ]" + trimmed.drop(3)
        trimmed.startsWith("[ ]") -> "[x]" + trimmed.drop(3)
        else -> trimmed
    }
    lines[lineIndex] = leadingWhitespace + updatedTrimmed
    return lines.joinToString("\n")
}

fun parseFormattedContent(rawContent: String): List<FormattedLine> {
    if (rawContent.isBlank()) return emptyList()

    val lines = rawContent.split("\n")
    var numberCounter = 1

    return lines.mapIndexed { index, line ->
        val trimmed = line.trim()
        when {
            trimmed.startsWith("☐") || trimmed.startsWith("☑") -> {
                val isChecked = trimmed.startsWith("☑")
                val text = trimmed.drop(1).trim()
                FormattedLine(LineType.CHECKBOX, text, isChecked = isChecked, lineIndex = index)
            }
            trimmed.startsWith("[ ]") || trimmed.startsWith("[x]", ignoreCase = true) -> {
                val isChecked = trimmed.startsWith("[x]", ignoreCase = true)
                val text = trimmed.drop(3).trim()
                FormattedLine(LineType.CHECKBOX, text, isChecked = isChecked, lineIndex = index)
            }
            trimmed.startsWith("■ ") || trimmed.startsWith("▪ ") || trimmed.startsWith("▫ ") -> {
                val text = trimmed.drop(2).trim()
                FormattedLine(LineType.SQUARE, text, lineIndex = index)
            }
            trimmed.startsWith("• ") || trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                val text = trimmed.drop(2).trim()
                FormattedLine(LineType.BULLET, text, lineIndex = index)
            }
            trimmed.matches(Regex("^\\d+[.)]\\s+.*")) -> {
                val text = trimmed.replaceFirst(Regex("^\\d+[.)]\\s+"), "").trim()
                val num = trimmed.findAnyOf(listOf(".", ")"))?.let { (idx, _) ->
                    trimmed.substring(0, idx).toIntOrNull()
                } ?: numberCounter
                numberCounter = num + 1
                FormattedLine(LineType.NUMBERED, text, number = num, lineIndex = index)
            }
            else -> {
                numberCounter = 1
                FormattedLine(LineType.PLAIN, line, lineIndex = index)
            }
        }
    }
}

@Composable
fun NoteContentFormatted(
    rawContent: String,
    bodyFontSize: TextUnit,
    bodyColor: Color,
    fontFamily: FontFamily,
    maxHeight: Dp = 240.dp,
    scrollable: Boolean = true,
    onToggleCheckbox: (Int) -> Unit = {}
) {
    val formattedLines = remember(rawContent) { parseFormattedContent(rawContent) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (scrollable) {
                    Modifier
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                } else {
                    Modifier
                }
            )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            formattedLines.forEach { line ->
                val isCheckbox = line.type == LineType.CHECKBOX
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isCheckbox) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onToggleCheckbox(line.lineIndex) }
                                    .padding(vertical = 2.dp)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    when (line.type) {
                        LineType.CHECKBOX -> {
                            Text(
                                text = if (line.isChecked) "☑ " else "☐ ",
                                fontSize = bodyFontSize,
                                fontWeight = FontWeight.Bold,
                                color = if (line.isChecked) Color(0xFF2E7D32) else bodyColor,
                                fontFamily = fontFamily
                            )
                            Text(
                                text = line.text,
                                fontSize = bodyFontSize,
                                color = if (line.isChecked) Color.Gray else bodyColor,
                                textDecoration = if (line.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                fontFamily = fontFamily
                            )
                        }
                        LineType.BULLET -> {
                            Text("• ", fontSize = bodyFontSize, fontWeight = FontWeight.Bold, color = bodyColor, fontFamily = fontFamily)
                            Text(line.text, fontSize = bodyFontSize, color = bodyColor, fontFamily = fontFamily)
                        }
                        LineType.SQUARE -> {
                            Text("▪ ", fontSize = bodyFontSize, fontWeight = FontWeight.Bold, color = bodyColor, fontFamily = fontFamily)
                            Text(line.text, fontSize = bodyFontSize, color = bodyColor, fontFamily = fontFamily)
                        }
                        LineType.NUMBERED -> {
                            Text("${line.number}. ", fontSize = bodyFontSize, fontWeight = FontWeight.Bold, color = bodyColor, fontFamily = fontFamily)
                            Text(line.text, fontSize = bodyFontSize, color = bodyColor, fontFamily = fontFamily)
                        }
                        LineType.PLAIN -> {
                            Text(line.text, fontSize = bodyFontSize, color = bodyColor, fontFamily = fontFamily)
                        }
                    }
                }
            }
        }
    }
}

// --- Note Card Item Component ---

@Composable
fun NoteCard(
    note: SmartNote,
    dateFormat: SimpleDateFormat,
    globalFontScale: Float = 1.0f,
    onOpenFullScreen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetReminder: () -> Unit,
    onToggleCheckbox: (Int) -> Unit = {}
) {
    val design = remember(note.tag) { parseNoteDesign(note.tag) }
    val palette = cardThemes.getOrElse(design.themeIdx) { cardThemes[0] }
    val fontFamily = fontFamilies.getOrElse(design.fontIdx) { fontFamilies[0] }.first
    val customTextColor = textColors.getOrElse(design.textColorIdx) { textColors[0] }.first

    val sizePair = fontSizesList.getOrElse(design.fontSizeIdx) { fontSizesList[1] }.first
    val titleFontSize = (sizePair.first.value * globalFontScale).sp
    val bodyFontSize = (sizePair.second.value * globalFontScale).sp

    val isDarkCard = palette.cardBg.luminance() < 0.35f
    val titleColor = if (customTextColor != Color.Unspecified) customTextColor else palette.defaultTitleColor
    val bodyColor = if (customTextColor != Color.Unspecified) customTextColor else if (isDarkCard) Color(0xFFE2E8F0) else Color(0xFF263238)
    val subtleColor = if (isDarkCard) Color(0xFF94A3B8) else Color(0xFF64748B)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
        border = BorderStroke(1.dp, palette.borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenFullScreen() }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .animateContentSize()
        ) {
            // Header Row: Tag Badge & Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.tagBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = "Tag",
                            tint = palette.tagColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = design.cleanTag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.tagColor,
                            fontFamily = fontFamily
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onOpenFullScreen,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Expand Note",
                            tint = titleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Note", tint = titleColor, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Note", tint = Color(0xFFD32F2F), modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Note Title
            Text(
                text = note.title,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                fontFamily = fontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                // Compact Note Content Preview (tap card for full-screen view)
                NoteContentFormatted(
                    rawContent = note.content,
                    bodyFontSize = bodyFontSize,
                    bodyColor = bodyColor,
                    fontFamily = fontFamily,
                    maxHeight = 112.dp,
                    scrollable = true,
                    onToggleCheckbox = onToggleCheckbox
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.borderColor, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(7.dp))

            // Note Footer Date, Reminder Badge & Open Hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📅 ${dateFormat.format(note.date)}",
                    fontSize = 11.sp,
                    color = subtleColor,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )

                if (design.hasReminder) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val reminderLabel = if (design.reminderDateMillis > 0L) {
                        val remDateStr = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(design.reminderDateMillis))
                        val remTimeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(design.reminderDateMillis))
                        val freq = design.repeatMode.ifBlank { "One-Time" }
                        if (freq == "One-Time") "⏰ $remDateStr • $remTimeStr" else "⏰ $freq • $remTimeStr"
                    } else {
                        "⏰ Reminder Active"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = titleColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.5.dp, titleColor.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onSetReminder() }
                    ) {
                        Text(
                            text = reminderLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Tap to read",
                        fontSize = 10.sp,
                        color = subtleColor.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

// --- Full-Screen Note Viewer / Reader Dialog ---

@Composable
fun FullScreenNoteViewerDialog(
    note: SmartNote,
    dateFormat: SimpleDateFormat,
    globalFontScale: Float = 1.0f,
    onMinimize: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetReminder: () -> Unit,
    onToggleCheckbox: (Int) -> Unit = {}
) {
    val design = remember(note.tag) { parseNoteDesign(note.tag) }
    val palette = cardThemes.getOrElse(design.themeIdx) { cardThemes[0] }
    val fontFamily = fontFamilies.getOrElse(design.fontIdx) { fontFamilies[0] }.first
    val customTextColor = textColors.getOrElse(design.textColorIdx) { textColors[0] }.first

    val sizePair = fontSizesList.getOrElse(design.fontSizeIdx) { fontSizesList[1] }.first
    val titleFontSize = ((sizePair.first.value + 4f) * globalFontScale).sp
    val bodyFontSize = ((sizePair.second.value + 1f) * globalFontScale).sp

    val isDarkCard = palette.cardBg.luminance() < 0.35f
    val titleColor = if (customTextColor != Color.Unspecified) customTextColor else palette.defaultTitleColor
    val bodyColor = if (customTextColor != Color.Unspecified) customTextColor else if (isDarkCard) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val subtleColor = if (isDarkCard) Color(0xFF94A3B8) else Color(0xFF64748B)
    val surfaceBg = palette.cardBg

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            color = surfaceBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sleek Top Action Bar with Minimize Button
                Surface(
                    color = if (isDarkCard) Color(0xFF1E293B) else Color.White.copy(alpha = 0.85f),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Minimize Pill Button
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkCard) Color.White.copy(alpha = 0.12f) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, palette.borderColor),
                            modifier = Modifier.clickable { onMinimize() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloseFullscreen,
                                    contentDescription = "Minimize Note",
                                    tint = titleColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Minimize",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                            }
                        }

                        // Quick Actions: Reminder | Edit | Delete
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onSetReminder,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (design.hasReminder) titleColor.copy(alpha = 0.14f) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = "Set Reminder",
                                    tint = titleColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Note",
                                    tint = titleColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Note",
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Spacious Full-Screen Reading Area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Tag & Date Metadata Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.tagBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = null,
                                    tint = palette.tagColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = design.cleanTag,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.tagColor,
                                    fontFamily = fontFamily
                                )
                            }
                        }

                        Text(
                            text = "📅 ${dateFormat.format(note.date)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = subtleColor,
                            fontFamily = fontFamily
                        )
                    }

                    // Full Note Title
                    Text(
                        text = note.title,
                        fontSize = titleFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = (titleFontSize.value + 6f).sp,
                        color = titleColor,
                        fontFamily = fontFamily
                    )

                    // Reminder Banner (if active)
                    if (design.hasReminder) {
                        val reminderLabel = if (design.reminderDateMillis > 0L) {
                            val remDateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(design.reminderDateMillis))
                            val remTimeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(design.reminderDateMillis))
                            val freq = design.repeatMode.ifBlank { "One-Time" }
                            if (freq == "One-Time") {
                                "⏰ Reminder: $remDateStr at $remTimeStr (One-Time)"
                            } else {
                                "⏰ Reminder: $freq at $remTimeStr (From $remDateStr)"
                            }
                        } else {
                            "⏰ Reminder Active"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = titleColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, titleColor.copy(alpha = 0.3f)),
                            modifier = Modifier.clickable { onSetReminder() }
                        ) {
                            Text(
                                text = reminderLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor,
                                fontFamily = fontFamily,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.borderColor, thickness = 0.8.dp)

                    // Full-height interactive formatted content (no nested scroll)
                    if (note.content.isBlank()) {
                        Text(
                            text = "No details added yet. Tap Edit to start writing.",
                            fontSize = 14.sp,
                            color = subtleColor,
                            fontFamily = fontFamily
                        )
                    } else {
                        NoteContentFormatted(
                            rawContent = note.content,
                            bodyFontSize = bodyFontSize,
                            bodyColor = bodyColor,
                            fontFamily = fontFamily,
                            scrollable = false,
                            onToggleCheckbox = onToggleCheckbox
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

// --- Add / Edit Note Dialog Component ---

@Composable
fun AddEditNoteDialog(
    initialNote: SmartNote?,
    defaultTags: List<String>,
    dateFormat: SimpleDateFormat,
    defaultDate: Date = Date(),
    autoStartVoice: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, encodedTag: String, date: Date) -> Unit
) {
    val context = LocalContext.current

    val initialDesign = remember(initialNote) { parseNoteDesign(initialNote?.tag ?: "") }

    var title by remember { mutableStateOf(initialNote?.title ?: "") }
    var contentValue by remember {
        mutableStateOf(
            TextFieldValue(normalizeCheckboxesForEditor(initialNote?.content ?: ""))
        )
    }
    val content = contentValue.text
    var selectedTag by remember { mutableStateOf(initialDesign.cleanTag) }
    var customTag by remember { mutableStateOf("") }

    var selectedThemeIdx by remember { mutableIntStateOf(initialDesign.themeIdx) }
    var selectedFontIdx by remember { mutableIntStateOf(initialDesign.fontIdx) }
    var selectedTextColorIdx by remember { mutableIntStateOf(initialDesign.textColorIdx) }
    var selectedFontSizeIdx by remember { mutableIntStateOf(initialDesign.fontSizeIdx) }

    var selectedDate by remember { mutableStateOf(initialNote?.date ?: defaultDate) }
    var dateText by remember { mutableStateOf(dateFormat.format(selectedDate)) }

    val initialReminderCal = remember(initialNote, initialDesign.reminderDateMillis) {
        Calendar.getInstance().apply {
            when {
                initialDesign.reminderDateMillis > 0L -> timeInMillis = initialDesign.reminderDateMillis
                initialNote != null -> time = initialNote.date
            }
        }
    }
    var reminderDate by remember { mutableStateOf(initialReminderCal.time) }
    var isReminderEnabled by remember { mutableStateOf(initialDesign.hasReminder) }
    var reminderHourText by remember { mutableStateOf((initialReminderCal.get(Calendar.HOUR_OF_DAY) % 12).let { if (it == 0) 12 else it }.toString()) }
    var reminderMinuteText by remember { mutableStateOf(String.format(Locale.getDefault(), "%02d", initialReminderCal.get(Calendar.MINUTE))) }
    var reminderIsPm by remember { mutableStateOf(initialReminderCal.get(Calendar.AM_PM) == Calendar.PM) }
    var reminderRepeatMode by remember { mutableStateOf(initialDesign.repeatMode) }
    var isFlashAlert by remember { mutableStateOf(true) }

    val isCustomTag = selectedTag == "Custom"
    var showDesignOptions by remember { mutableStateOf(false) }
    var showOptionsDrawer by remember { mutableStateOf(false) }
    var voiceTarget by remember { mutableStateOf("content") }
    var autoVoiceTriggered by remember { mutableStateOf(false) }

    val startVoiceInput = rememberVoiceInputLauncher { spoken ->
        if (voiceTarget == "title") {
            val trimmed = title.trim()
            title = if (trimmed.isEmpty()) spoken else "$trimmed $spoken"
        } else {
            contentValue = insertDictatedText(contentValue, spoken)
        }
    }

    LaunchedEffect(autoStartVoice) {
        if (autoStartVoice && !autoVoiceTriggered) {
            autoVoiceTriggered = true
            voiceTarget = "content"
            startVoiceInput("Speak your note...")
        }
    }

    val activePalette = cardThemes.getOrElse(selectedThemeIdx) { cardThemes[0] }
    val activeFontFamily = fontFamilies.getOrElse(selectedFontIdx) { fontFamilies[0] }.first
    val activeTextColor = textColors.getOrElse(selectedTextColorIdx) { textColors[0] }.first
    val activeSizePair = fontSizesList.getOrElse(selectedFontSizeIdx) { fontSizesList[1] }.first
    val activeTitleFontSize = activeSizePair.first
    val activeBodyFontSize = activeSizePair.second
    val activeBodyLineHeight = (activeBodyFontSize.value + 7f).sp
    val isDarkEditor = activePalette.cardBg.luminance() < 0.35f
    val editorBg = activePalette.cardBg
    val editorPrimaryText = if (activeTextColor != Color.Unspecified) activeTextColor else activePalette.defaultTitleColor
    val editorBodyText = if (activeTextColor != Color.Unspecified) activeTextColor else if (isDarkEditor) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val editorHintText = if (isDarkEditor) Color(0xFF94A3B8) else Color(0xFF94A3B8)

    fun saveNote() {
        if (title.isBlank()) {
            Toast.makeText(context, "Please enter a note title", Toast.LENGTH_SHORT).show()
            return
        }
        val baseTag = if (isCustomTag) customTag.trim().ifBlank { "General" } else selectedTag
        var reminderMillisToSave = 0L

        if (isReminderEnabled) {
            val hour = reminderHourText.toIntOrNull() ?: 9
            val minute = reminderMinuteText.toIntOrNull() ?: 0

            var hour24 = hour % 12
            if (reminderIsPm) hour24 += 12

            val triggerCal = Calendar.getInstance().apply {
                time = reminderDate
                set(Calendar.HOUR_OF_DAY, hour24)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (triggerCal.timeInMillis <= System.currentTimeMillis()) {
                triggerCal.add(Calendar.DAY_OF_YEAR, 1)
            }

            reminderMillisToSave = triggerCal.timeInMillis

            val repeatHours = when (reminderRepeatMode) {
                "1 Hour" -> 1
                "6 Hours" -> 6
                "12 Hours" -> 12
                "Daily" -> 24
                else -> 0
            }

            val idToUse = initialNote?.id ?: System.currentTimeMillis()
            NoteReminderReceiver.scheduleReminder(
                context = context,
                noteId = idToUse,
                noteTitle = title.trim(),
                noteContent = content.trim(),
                triggerTimeMillis = triggerCal.timeInMillis,
                isFlashAlert = isFlashAlert,
                repeatIntervalHours = repeatHours
            )
        }

        val finalEncodedTag = encodeNoteDesign(
            baseTag,
            selectedThemeIdx,
            selectedFontIdx,
            selectedTextColorIdx,
            isReminderEnabled,
            selectedFontSizeIdx,
            reminderMillisToSave,
            reminderRepeatMode
        )

        onSave(title.trim(), content.trim(), finalEncodedTag, selectedDate)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
            color = editorBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sleek Full-Screen Editor Top Bar
                Surface(
                    color = if (isDarkEditor) Color(0xFF1E293B) else Color.White,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel",
                                    tint = editorPrimaryText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = if (initialNote != null) "Edit Note" else "New Note",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = editorPrimaryText
                            )
                        }

                        Button(
                            onClick = { saveNote() },
                            enabled = title.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1565C0),
                                disabledContainerColor = Color(0xFFCBD5E1)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // Scrollable Main Writing Area (Slim Title + Spacious Vertical Content)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    // Slim Title Field + Title Voice Mic Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Note title",
                                    fontSize = activeTitleFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = editorHintText,
                                    fontFamily = activeFontFamily
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { title = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = activeTitleFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = editorPrimaryText,
                                    fontFamily = activeFontFamily
                                ),
                                cursorBrush = SolidColor(if (isDarkEditor) Color(0xFF60A5FA) else Color(0xFF1565C0)),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFE4E6),
                            modifier = Modifier
                                .size(30.dp)
                                .clickable {
                                    voiceTarget = "title"
                                    startVoiceInput("Speak note title...")
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Speak Note Title",
                                    tint = Color(0xFFE11D48),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = activePalette.borderColor.copy(alpha = 0.8f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    // Spacious Vertical Content Editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 280.dp)
                            .padding(top = 4.dp)
                    ) {
                        if (content.isEmpty()) {
                            Text(
                                text = "Write your note here…",
                                fontSize = activeBodyFontSize,
                                lineHeight = activeBodyLineHeight,
                                color = editorHintText,
                                fontFamily = activeFontFamily
                            )
                        }
                        BasicTextField(
                            value = contentValue,
                            onValueChange = { newValue ->
                                contentValue = handleNoteContentEnter(contentValue, newValue)
                            },
                            textStyle = TextStyle(
                                fontSize = activeBodyFontSize,
                                lineHeight = activeBodyLineHeight,
                                color = editorBodyText,
                                fontFamily = activeFontFamily
                            ),
                            cursorBrush = SolidColor(if (isDarkEditor) Color(0xFF60A5FA) else Color(0xFF1565C0)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 280.dp)
                        )
                    }
                }

                // Collapsible Options Drawer (Tag, Theme & Font, Date, Reminder)
                if (showOptionsDrawer) {
                    Surface(
                        color = if (isDarkEditor) Color(0xFF1E293B) else Color(0xFFF8FAFC),
                        shadowElevation = 6.dp,
                        border = BorderStroke(0.5.dp, Color(0xFFCBD5E1))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Tag Selector Row
                            Text("Tag / Category", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (defaultTags + "Custom").forEach { tag ->
                                    val isSelected = selectedTag == tag
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedTag = tag },
                                        label = { Text(tag, fontSize = 11.sp) }
                                    )
                                }
                            }

                            if (isCustomTag) {
                                OutlinedTextField(
                                    value = customTag,
                                    onValueChange = { customTag = it },
                                    label = { Text("Specify Custom Tag", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }

                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                            // Optional Design & Theme Customizer (Collapsible)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDesignOptions = !showDesignOptions }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (showDesignOptions) "🎨 Hide Theme & Font ▴" else "🎨 Theme & Font (Optional) ▾",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1565C0)
                                )
                            }

                            if (showDesignOptions) {
                                Text(
                                    text = "Note Text Size (Live Preview):",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkEditor) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    fontSizesList.forEachIndexed { idx, sizeItem ->
                                        FilterChip(
                                            selected = selectedFontSizeIdx == idx,
                                            onClick = { selectedFontSizeIdx = idx },
                                            label = { Text(sizeItem.second, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                // Visual Background Color Swatch Picker
                                Text(
                                    text = "Background Theme (${activePalette.name}):",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkEditor) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    cardThemes.forEachIndexed { idx, theme ->
                                        val isSelected = selectedThemeIdx == idx
                                        val swatchIsDark = theme.cardBg.luminance() < 0.35f
                                        Surface(
                                            shape = CircleShape,
                                            color = theme.cardBg,
                                            border = BorderStroke(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color(0xFF2563EB) else theme.borderColor
                                            ),
                                            shadowElevation = if (isSelected) 3.dp else 0.dp,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clickable { selectedThemeIdx = idx }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = theme.name,
                                                        tint = if (swatchIsDark) Color.White else theme.defaultTitleColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = "Font Style:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkEditor) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    fontFamilies.forEachIndexed { idx, fontItem ->
                                        FilterChip(
                                            selected = selectedFontIdx == idx,
                                            onClick = { selectedFontIdx = idx },
                                            label = { Text(fontItem.second, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                // Visual Text Color Swatch Picker
                                val activeTextName = textColors.getOrElse(selectedTextColorIdx) { textColors[0] }.second
                                Text(
                                    text = "Text Color ($activeTextName):",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkEditor) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    textColors.forEachIndexed { idx, (swatchColor, label) ->
                                        val isSelected = selectedTextColorIdx == idx
                                        val isAuto = swatchColor == Color.Unspecified
                                        val displayColor = if (isAuto) {
                                            if (isDarkEditor) Color(0xFFE2E8F0) else Color(0xFF334155)
                                        } else swatchColor
                                        val checkTint = if (displayColor.luminance() > 0.6f) Color(0xFF0F172A) else Color.White
                                        Surface(
                                            shape = CircleShape,
                                            color = displayColor,
                                            border = BorderStroke(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color(0xFF2563EB) else Color(0xFF94A3B8)
                                            ),
                                            shadowElevation = if (isSelected) 3.dp else 0.dp,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clickable { selectedTextColorIdx = idx }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = label,
                                                        tint = checkTint,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                } else if (isAuto) {
                                                    Text(
                                                        text = "A",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = checkTint
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                            // Note Date Selector
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val calendar = Calendar.getInstance().apply { time = selectedDate }
                                        android.app.DatePickerDialog(
                                            context,
                                            { _, year, month, dayOfMonth ->
                                                val selected = Calendar.getInstance().apply { set(year, month, dayOfMonth) }.time
                                                selectedDate = selected
                                                dateText = dateFormat.format(selected)
                                            },
                                            calendar.get(Calendar.YEAR),
                                            calendar.get(Calendar.MONTH),
                                            calendar.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color(0xFF1565C0), modifier = Modifier.size(16.dp))
                                    Text("Note Date", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isDarkEditor) Color.White else Color(0xFF002B49))
                                }
                                Text(dateText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
                            }

                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                            // Reminder & Alarm Toggle Section
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isReminderEnabled = !isReminderEnabled }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Alarm,
                                        contentDescription = "Alarm",
                                        tint = Color(0xFF1565C0),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Set Alarm / Reminder",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkEditor) Color.White else Color(0xFF002B49)
                                    )
                                }
                                Switch(
                                    checked = isReminderEnabled,
                                    onCheckedChange = { isReminderEnabled = it }
                                )
                            }

                            if (isReminderEnabled) {
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("⚡ Instant Test Alarms:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val triggerTime = System.currentTimeMillis() + 10000L
                                                    NoteReminderReceiver.scheduleReminder(
                                                        context = context,
                                                        noteId = initialNote?.id ?: System.currentTimeMillis(),
                                                        noteTitle = title.ifBlank { "Smart Note" },
                                                        noteContent = content.ifBlank { "Reminder" },
                                                        triggerTimeMillis = triggerTime,
                                                        isFlashAlert = isFlashAlert,
                                                        repeatIntervalHours = 0
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                            ) {
                                                Text("⚡ 10s Test", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }

                                            Button(
                                                onClick = {
                                                    val triggerTime = System.currentTimeMillis() + 60000L
                                                    NoteReminderReceiver.scheduleReminder(
                                                        context = context,
                                                        noteId = initialNote?.id ?: System.currentTimeMillis(),
                                                        noteTitle = title.ifBlank { "Smart Note" },
                                                        noteContent = content.ifBlank { "Reminder" },
                                                        triggerTimeMillis = triggerTime,
                                                        isFlashAlert = isFlashAlert,
                                                        repeatIntervalHours = 0
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                            ) {
                                                Text("⏱️ 1 Min Test", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Text("Reminder Date", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                                        OutlinedButton(
                                            onClick = {
                                                val cal = Calendar.getInstance().apply { time = reminderDate }
                                                android.app.DatePickerDialog(
                                                    context,
                                                    { _, year, month, dayOfMonth ->
                                                        reminderDate = Calendar.getInstance().apply { set(year, month, dayOfMonth) }.time
                                                    },
                                                    cal.get(Calendar.YEAR),
                                                    cal.get(Calendar.MONTH),
                                                    cal.get(Calendar.DAY_OF_MONTH)
                                                ).show()
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Default.DateRange, contentDescription = "Select Reminder Date", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Date: ${dateFormat.format(reminderDate)}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }

                                        Text("Alarm Time (Hour : Min)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = reminderHourText,
                                                onValueChange = { reminderHourText = it },
                                                label = { Text("Hour") },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(6.dp)
                                            )

                                            Text(":", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                                            OutlinedTextField(
                                                value = reminderMinuteText,
                                                onValueChange = { reminderMinuteText = it },
                                                label = { Text("Min") },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(6.dp)
                                            )

                                            FilterChip(
                                                selected = reminderIsPm,
                                                onClick = { reminderIsPm = !reminderIsPm },
                                                label = { Text(if (reminderIsPm) "PM" else "AM", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                                            )
                                        }

                                        Text("Repeat Interval", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                                        val intervals = listOf("One-Time", "1 Hour", "6 Hours", "12 Hours", "Daily")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            intervals.forEach { mode ->
                                                FilterChip(
                                                    selected = reminderRepeatMode == mode,
                                                    onClick = { reminderRepeatMode = mode },
                                                    label = { Text(mode, fontSize = 10.sp) }
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatReminderScheduleSummary(
                                                date = reminderDate,
                                                hourText = reminderHourText,
                                                minuteText = reminderMinuteText,
                                                isPm = reminderIsPm,
                                                repeatMode = reminderRepeatMode
                                            ),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF0D47A1)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Formatting & Options Toolbar (always easy to reach with one thumb)
                Surface(
                    color = if (isDarkEditor) Color(0xFF1E293B) else Color.White,
                    shadowElevation = 4.dp,
                    border = BorderStroke(0.5.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = true,
                            onClick = {
                                voiceTarget = "content"
                                startVoiceInput("Speak your note...")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Dictate Note",
                                    tint = Color(0xFFE11D48),
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Voice",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFBE123C)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFFE4E6)
                            )
                        )

                        FilterChip(
                            selected = false,
                            onClick = { contentValue = insertFormatPrefix(contentValue, "• ") },
                            label = { Text("• Bullet", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { contentValue = insertFormatPrefix(contentValue, "▪ ") },
                            label = { Text("▪ Square", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { contentValue = insertFormatPrefix(contentValue, "1. ") },
                            label = { Text("1. List", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { contentValue = insertFormatPrefix(contentValue, "☐ ") },
                            label = { Text("☐ Task", fontSize = 11.sp) }
                        )

                        Spacer(modifier = Modifier.width(2.dp))

                        FilterChip(
                            selected = showOptionsDrawer,
                            onClick = { showOptionsDrawer = !showOptionsDrawer },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Style & Options",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (showOptionsDrawer) "Hide Options" else "Tag • Theme • Alarm",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun normalizeCheckboxesForEditor(rawContent: String): String {
    if (rawContent.isEmpty()) return rawContent
    return rawContent.split("\n").joinToString("\n") { line ->
        val leading = line.takeWhile { it == ' ' || it == '\t' }
        val trimmed = line.drop(leading.length)
        when {
            trimmed.startsWith("[x] ", ignoreCase = true) || trimmed.equals("[x]", ignoreCase = true) ->
                leading + "☑" + trimmed.drop(3)
            trimmed.startsWith("[ ] ") || trimmed == "[ ]" ->
                leading + "☐" + trimmed.drop(3)
            else -> line
        }
    }
}

private fun insertFormatPrefix(current: TextFieldValue, prefix: String): TextFieldValue {
    val text = current.text
    val insertion = if (text.isEmpty() || text.endsWith("\n")) prefix else "\n$prefix"
    val updated = text + insertion
    return TextFieldValue(
        text = updated,
        selection = TextRange(updated.length)
    )
}

private fun handleNoteContentEnter(oldValue: TextFieldValue, newValue: TextFieldValue): TextFieldValue {
    if (!newValue.selection.collapsed || newValue.text.length <= oldValue.text.length) {
        return newValue
    }
    val cursor = newValue.selection.start
    if (cursor <= 0 || newValue.text[cursor - 1] != '\n') {
        return newValue
    }
    if (newValue.text.count { it == '\n' } <= oldValue.text.count { it == '\n' }) {
        return newValue
    }

    val prevLineStart = if (cursor >= 2) newValue.text.lastIndexOf('\n', cursor - 2) + 1 else 0
    val prevLine = newValue.text.substring(prevLineStart, cursor - 1)
    val leadingSpaces = prevLine.takeWhile { it == ' ' || it == '\t' }
    val trimmed = prevLine.trimStart()

    val nextPrefix: String?
    val isEmptyItem: Boolean

    when {
        trimmed.startsWith("☐") || trimmed.startsWith("☑") -> {
            isEmptyItem = trimmed.drop(1).isBlank()
            nextPrefix = "$leadingSpaces☐ "
        }
        trimmed.startsWith("[ ] ") || trimmed.startsWith("[x] ", ignoreCase = true) ||
            trimmed == "[ ]" || trimmed.equals("[x]", ignoreCase = true) -> {
            isEmptyItem = trimmed.drop(3).isBlank()
            nextPrefix = "$leadingSpaces☐ "
        }
        trimmed.startsWith("▪ ") || trimmed.startsWith("■ ") || trimmed.startsWith("▫ ") -> {
            isEmptyItem = trimmed.drop(1).isBlank()
            nextPrefix = "$leadingSpaces${trimmed.first()} "
        }
        trimmed.startsWith("• ") || trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
            isEmptyItem = trimmed.drop(1).isBlank()
            nextPrefix = "$leadingSpaces${trimmed.first()} "
        }
        else -> {
            val match = Regex("^(\\d+)([.)])\\s*(.*)").matchEntire(trimmed)
            if (match != null) {
                val num = match.groupValues[1].toIntOrNull()
                val sep = match.groupValues[2]
                isEmptyItem = match.groupValues[3].isBlank()
                nextPrefix = if (num != null) "$leadingSpaces${num + 1}$sep " else null
            } else {
                isEmptyItem = false
                nextPrefix = null
            }
        }
    }

    if (nextPrefix == null) return newValue

    return if (isEmptyItem) {
        val cleanedText = newValue.text.removeRange(prevLineStart, cursor)
        TextFieldValue(
            text = cleanedText,
            selection = TextRange(prevLineStart)
        )
    } else {
        val updatedText = newValue.text.substring(0, cursor) + nextPrefix + newValue.text.substring(cursor)
        TextFieldValue(
            text = updatedText,
            selection = TextRange(cursor + nextPrefix.length)
        )
    }
}

private fun formatReminderScheduleSummary(
    date: Date,
    hourText: String,
    minuteText: String,
    isPm: Boolean,
    repeatMode: String
): String {
    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
    val hour = (hourText.toIntOrNull() ?: 9).coerceIn(1, 12)
    val minute = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
    val amPm = if (isPm) "PM" else "AM"
    val timeStr = String.format(Locale.getDefault(), "%02d:%02d %s", hour, minute, amPm)
    return if (repeatMode == "One-Time") {
        "⏰ Will remind once on $dateStr at $timeStr"
    } else {
        "⏰ Will remind $repeatMode at $timeStr from $dateStr"
    }
}


// --- Set Reminder & Alarm Dialog Component ---

@Composable
fun SetReminderDialog(
    note: SmartNote,
    dateFormat: SimpleDateFormat,
    onReminderSaved: (reminderDateMillis: Long, repeatMode: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val design = remember(note) { parseNoteDesign(note.tag) }
    val currentCal = remember(design.reminderDateMillis) {
        Calendar.getInstance().apply {
            if (design.reminderDateMillis > 0L) {
                timeInMillis = design.reminderDateMillis
            }
        }
    }
    var selectedDate by remember { mutableStateOf(currentCal.time) }
    var hourText by remember { mutableStateOf((currentCal.get(Calendar.HOUR_OF_DAY) % 12).let { if (it == 0) 12 else it }.toString()) }
    var minuteText by remember { mutableStateOf(String.format(Locale.getDefault(), "%02d", currentCal.get(Calendar.MINUTE))) }
    var isPm by remember { mutableStateOf(currentCal.get(Calendar.AM_PM) == Calendar.PM) }

    var repeatMode by remember { mutableStateOf(design.repeatMode) } // "One-Time", "1 Hour", "6 Hours", "12 Hours", "Daily"
    var isFlashAlert by remember { mutableStateOf(true) }

    fun showDatePicker() {
        val cal = Calendar.getInstance().apply { time = selectedDate }
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                selectedDate = Calendar.getInstance().apply { set(year, month, dayOfMonth) }.time
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("⏰ Set Reminder & Alarm", fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Note: \"${note.title}\"",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.DarkGray
                )

                // Instant Test Presets
                Text("⚡ Instant Test Alarms:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            val triggerTime = System.currentTimeMillis() + 10000L
                            NoteReminderReceiver.scheduleReminder(
                                context = context,
                                noteId = note.id,
                                noteTitle = note.title,
                                noteContent = note.content,
                                triggerTimeMillis = triggerTime,
                                isFlashAlert = isFlashAlert,
                                repeatIntervalHours = 0
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Text("⚡ 10 Sec Test", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val triggerTime = System.currentTimeMillis() + 60000L
                            NoteReminderReceiver.scheduleReminder(
                                context = context,
                                noteId = note.id,
                                noteTitle = note.title,
                                noteContent = note.content,
                                triggerTimeMillis = triggerTime,
                                isFlashAlert = isFlashAlert,
                                repeatIntervalHours = 0
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Text("⏱️ 1 Min Test", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                // Date Picker Button
                OutlinedButton(
                    onClick = { showDatePicker() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Date: ${dateFormat.format(selectedDate)}", fontWeight = FontWeight.Bold)
                }

                // Time Selection Row
                Text("Alarm Time", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it },
                        label = { Text("Hour") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Text(":", fontWeight = FontWeight.Bold, fontSize = 18.sp)

                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it },
                        label = { Text("Min") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(8.dp)
                    )

                    FilterChip(
                        selected = isPm,
                        onClick = { isPm = !isPm },
                        label = { Text(if (isPm) "PM" else "AM", fontWeight = FontWeight.Bold) }
                    )
                }

                // Interval / Repeat Selection
                Text("Repeat Interval", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                val intervals = listOf("One-Time", "1 Hour", "6 Hours", "12 Hours", "Daily")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    intervals.forEach { mode ->
                        FilterChip(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            label = { Text(mode, fontSize = 11.sp) }
                        )
                    }
                }

                Text(
                    text = formatReminderScheduleSummary(
                        date = selectedDate,
                        hourText = hourText,
                        minuteText = minuteText,
                        isPm = isPm,
                        repeatMode = repeatMode
                    ),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF0D47A1)
                )

                // Flash Notification Alert Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isFlashAlert = !isFlashAlert },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("⚡ Flash / Heads-Up Alert", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                        Text("High priority sound tone with banner overlay", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = isFlashAlert,
                        onCheckedChange = { isFlashAlert = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hour = hourText.toIntOrNull() ?: 9
                    val minute = minuteText.toIntOrNull() ?: 0

                    var hour24 = hour % 12
                    if (isPm) hour24 += 12

                    val triggerCal = Calendar.getInstance().apply {
                        time = selectedDate
                        set(Calendar.HOUR_OF_DAY, hour24)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    if (triggerCal.timeInMillis <= System.currentTimeMillis()) {
                        triggerCal.add(Calendar.DAY_OF_YEAR, 1)
                    }

                    val repeatHours = when (repeatMode) {
                        "1 Hour" -> 1
                        "6 Hours" -> 6
                        "12 Hours" -> 12
                        "Daily" -> 24
                        else -> 0
                    }

                    NoteReminderReceiver.scheduleReminder(
                        context = context,
                        noteId = note.id,
                        noteTitle = note.title,
                        noteContent = note.content,
                        triggerTimeMillis = triggerCal.timeInMillis,
                        isFlashAlert = isFlashAlert,
                        repeatIntervalHours = repeatHours
                    )
                    onReminderSaved(triggerCal.timeInMillis, repeatMode)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                Text("Set Alarm / Reminder", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        }
    )
}

