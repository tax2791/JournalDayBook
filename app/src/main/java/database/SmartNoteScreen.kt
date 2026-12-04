@file:OptIn(ExperimentalMaterial3Api::class)

package database

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    // --- Dialog States for Add / Edit / Delete / Reminder ---
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteToEdit by remember { mutableStateOf<SmartNote?>(null) }
    var noteToDelete by remember { mutableStateOf<SmartNote?>(null) }
    var noteForReminder by remember { mutableStateOf<SmartNote?>(null) }

    // --- Available Tags ---
    val defaultTags = listOf("General", "Personal", "Work", "Urgent", "Finance", "Ideas")
    val allAvailableTags by remember(allNotes) {
        derivedStateOf {
            val customFromDb = allNotes.map { parseNoteDesign(it.tag).cleanTag }
                .filter { it.isNotBlank() && it !in defaultTags }.distinct()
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
            ExtendedFloatingActionButton(
                onClick = {
                    noteToEdit = null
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
                            onEdit = {
                                noteToEdit = note
                                showNoteDialog = true
                            },
                            onDelete = {
                                noteToDelete = note
                            },
                            onSetReminder = {
                                noteForReminder = note
                            }
                        )
                    }
                }
            }
        }

        // --- Add / Edit Note Dialog ---
        if (showNoteDialog) {
            AddEditNoteDialog(
                initialNote = noteToEdit,
                defaultTags = defaultTags,
                dateFormat = dateFormat,
                onDismiss = { showNoteDialog = false },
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
    val fontSizeIdx: Int
)

fun parseNoteDesign(rawTag: String): NoteDesignConfig {
    if (!rawTag.contains("|")) {
        return NoteDesignConfig(rawTag.ifBlank { "General" }, 0, 0, 0, false, 1)
    }

    val parts = rawTag.split("|")
    val cleanTag = parts.firstOrNull()?.ifBlank { "General" } ?: "General"

    var theme = 0
    var font = 0
    var textColor = 0
    var hasReminder = false
    var fontSize = 1 // Default 1 = Regular 14sp

    parts.drop(1).forEach { part ->
        val kv = part.split(":")
        if (kv.size == 2) {
            when (kv[0].lowercase(Locale.getDefault())) {
                "theme" -> theme = kv[1].toIntOrNull() ?: 0
                "font" -> font = kv[1].toIntOrNull() ?: 0
                "text" -> textColor = kv[1].toIntOrNull() ?: 0
                "rem" -> hasReminder = kv[1] == "1" || kv[1].equals("true", ignoreCase = true)
                "size" -> fontSize = kv[1].toIntOrNull() ?: 1
            }
        }
    }

    return NoteDesignConfig(cleanTag, theme, font, textColor, hasReminder, fontSize)
}

fun encodeNoteDesign(
    tag: String,
    themeIdx: Int,
    fontIdx: Int,
    textColorIdx: Int,
    hasReminder: Boolean,
    fontSizeIdx: Int = 1
): String {
    val remFlag = if (hasReminder) "1" else "0"
    return "${tag.trim()}|theme:$themeIdx|font:$fontIdx|text:$textColorIdx|rem:$remFlag|size:$fontSizeIdx"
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
    NotePalette(Color(0xFF1E293B), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF3B82F6).copy(alpha = 0.25f), Color(0xFF60A5FA), "Dark Midnight 🖤")
)

val fontFamilies = listOf(
    FontFamily.SansSerif to "Sans-Serif 📐",
    FontFamily.Serif to "Serif ✒️",
    FontFamily.Monospace to "Monospace 💻",
    FontFamily.Cursive to "Cursive 🎨"
)

val textColors = listOf(
    Color.Unspecified to "Default Auto",
    Color(0xFF0D47A1) to "Royal Blue 💙",
    Color(0xFF1B5E20) to "Forest Green 💚",
    Color(0xFFB71C1C) to "Ruby Red 🔴",
    Color(0xFF4A148C) to "Deep Purple 💜",
    Color(0xFFE65100) to "Amber 🟧"
)

val fontSizesList = listOf(
    Pair(14.sp, 12.sp) to "Small 🔠",
    Pair(16.sp, 14.sp) to "Regular 🔠",
    Pair(19.sp, 17.sp) to "Large 🔠",
    Pair(23.sp, 20.sp) to "XL 🔠"
)

// --- Note Card Item Component ---

@Composable
fun NoteCard(
    note: SmartNote,
    dateFormat: SimpleDateFormat,
    globalFontScale: Float = 1.0f,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetReminder: () -> Unit
) {
    val design = remember(note.tag) { parseNoteDesign(note.tag) }
    val palette = cardThemes.getOrElse(design.themeIdx) { cardThemes[0] }
    val fontFamily = fontFamilies.getOrElse(design.fontIdx) { fontFamilies[0] }.first
    val customTextColor = textColors.getOrElse(design.textColorIdx) { textColors[0] }.first

    val sizePair = fontSizesList.getOrElse(design.fontSizeIdx) { fontSizesList[1] }.first
    val titleFontSize = (sizePair.first.value * globalFontScale).sp
    val bodyFontSize = (sizePair.second.value * globalFontScale).sp

    val titleColor = if (customTextColor != Color.Unspecified) customTextColor else palette.defaultTitleColor
    val bodyColor = if (customTextColor != Color.Unspecified) customTextColor else if (palette.cardBg == Color(0xFF1E293B)) Color(0xFFE2E8F0) else Color(0xFF263238)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
        border = BorderStroke(1.dp, palette.borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Tag Badge & Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.tagBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = "Tag",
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

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Note", tint = titleColor, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Note", tint = Color(0xFFD32F2F), modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Note Title
            Text(
                text = note.title,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                fontFamily = fontFamily
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Note Content
            Text(
                text = note.content,
                fontSize = bodyFontSize,
                color = bodyColor,
                fontFamily = fontFamily,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.borderColor, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Note Footer Date & Active Reminder Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📅 ${dateFormat.format(note.date)}",
                    fontSize = 11.sp,
                    color = if (palette.cardBg == Color(0xFF1E293B)) Color(0xFF94A3B8) else Color.DarkGray,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )

                if (design.hasReminder) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = titleColor.copy(alpha = 0.15f),
                        border = BorderStroke(0.5.dp, titleColor.copy(alpha = 0.3f)),
                        modifier = Modifier.clickable { onSetReminder() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⏰ Reminder Active",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                fontFamily = fontFamily
                            )
                        }
                    }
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
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, encodedTag: String, date: Date) -> Unit
) {
    val context = LocalContext.current

    val initialDesign = remember(initialNote) { parseNoteDesign(initialNote?.tag ?: "") }

    var title by remember { mutableStateOf(initialNote?.title ?: "") }
    var content by remember { mutableStateOf(initialNote?.content ?: "") }
    var selectedTag by remember { mutableStateOf(initialDesign.cleanTag) }
    var customTag by remember { mutableStateOf("") }

    var selectedThemeIdx by remember { mutableStateOf(initialDesign.themeIdx) }
    var selectedFontIdx by remember { mutableStateOf(initialDesign.fontIdx) }
    var selectedTextColorIdx by remember { mutableStateOf(initialDesign.textColorIdx) }
    var selectedFontSizeIdx by remember { mutableStateOf(initialDesign.fontSizeIdx) }

    var selectedDate by remember { mutableStateOf(initialNote?.date ?: Date()) }
    var dateText by remember { mutableStateOf(dateFormat.format(selectedDate)) }

    val currentCal = remember { Calendar.getInstance() }
    var isReminderEnabled by remember { mutableStateOf(initialDesign.hasReminder) }
    var reminderHourText by remember { mutableStateOf((currentCal.get(Calendar.HOUR_OF_DAY) % 12).let { if (it == 0) 12 else it }.toString()) }
    var reminderMinuteText by remember { mutableStateOf(String.format(Locale.getDefault(), "%02d", currentCal.get(Calendar.MINUTE))) }
    var reminderIsPm by remember { mutableStateOf(currentCal.get(Calendar.AM_PM) == Calendar.PM) }
    var reminderRepeatMode by remember { mutableStateOf("One-Time") }
    var isFlashAlert by remember { mutableStateOf(true) }

    val isCustomTag = selectedTag == "Custom"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialNote != null) "✏️ Edit Smart Note" else "📝 New Smart Note",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF002B49)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Title Field
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Note Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Content Field
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note Details / Content") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Tag Selector Row
                Text("Select Tag / Category:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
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
                            label = { Text(tag, fontSize = 12.sp) }
                        )
                    }
                }

                if (isCustomTag) {
                    OutlinedTextField(
                        value = customTag,
                        onValueChange = { customTag = it },
                        label = { Text("Specify Custom Tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                // --- 🎨 Optional Design & Theme Customizer (Collapsible) ---
                var showDesignOptions by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDesignOptions = !showDesignOptions }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (showDesignOptions) "🎨 Hide Theme & Font Customizer ▴" else "🎨 Customize Theme & Font (Optional) ▾",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1565C0)
                    )
                }

                if (showDesignOptions) {
                    Text("Note Text Size Choice (Minimise / Maximise):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fontSizesList.forEachIndexed { idx, sizeItem ->
                            val isSelected = selectedFontSizeIdx == idx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFontSizeIdx = idx },
                                label = { Text(sizeItem.second, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Card Background Theme:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        cardThemes.forEachIndexed { idx, theme ->
                            val isSelected = selectedThemeIdx == idx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedThemeIdx = idx },
                                label = { Text(theme.name, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) }
                            )
                        }
                    }

                    Text("Font Style Choice:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fontFamilies.forEachIndexed { idx, fontItem ->
                            val isSelected = selectedFontIdx == idx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFontIdx = idx },
                                label = { Text(fontItem.second, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Text Color Choice:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        textColors.forEachIndexed { idx, colorItem ->
                            val isSelected = selectedTextColorIdx == idx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedTextColorIdx = idx },
                                label = { Text(colorItem.second, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                // Date Picker Field
                OutlinedTextField(
                    value = dateText,
                    onValueChange = {},
                    label = { Text("Note Date") },
                    readOnly = true,
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Select Date",
                            modifier = Modifier.clickable {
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
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                // --- ⏰ Reminder & Alarm Toggle Section ---

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isReminderEnabled = !isReminderEnabled }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = "Alarm",
                            tint = Color(0xFF1565C0),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Set Alarm / Reminder",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF002B49)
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
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        Toast.makeText(context, "Please enter a note title", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val baseTag = if (isCustomTag) customTag.trim().ifBlank { "General" } else selectedTag
                    val finalEncodedTag = encodeNoteDesign(baseTag, selectedThemeIdx, selectedFontIdx, selectedTextColorIdx, isReminderEnabled, selectedFontSizeIdx)

                    if (isReminderEnabled) {
                        val hour = reminderHourText.toIntOrNull() ?: 9
                        val minute = reminderMinuteText.toIntOrNull() ?: 0

                        var hour24 = hour % 12
                        if (reminderIsPm) hour24 += 12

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

                    onSave(title.trim(), content.trim(), finalEncodedTag, selectedDate)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                shape = RoundedCornerShape(10.dp),
                enabled = title.isNotBlank()
            ) {
                Text("Save & Sync", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        }
    )
}

// --- Set Reminder & Alarm Dialog Component ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetReminderDialog(
    note: SmartNote,
    dateFormat: SimpleDateFormat,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val currentCal = Calendar.getInstance()
    var selectedDate by remember { mutableStateOf(Date()) }
    var hourText by remember { mutableStateOf((currentCal.get(Calendar.HOUR_OF_DAY) % 12).let { if (it == 0) 12 else it }.toString()) }
    var minuteText by remember { mutableStateOf(String.format("%02d", currentCal.get(Calendar.MINUTE))) }
    var isPm by remember { mutableStateOf(currentCal.get(Calendar.AM_PM) == Calendar.PM) }

    var repeatMode by remember { mutableStateOf("One-Time") } // "One-Time", "1 Hour", "6 Hours", "12 Hours", "Daily"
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
