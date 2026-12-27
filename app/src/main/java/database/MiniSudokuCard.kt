package database

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.kushal.mealapp.BuildConfig
import com.kushal.mealapp.ProBillingActivity
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

private const val SUDOKU_PREFS = "meal_prefs"
private const val KEY_SUDOKU_SOLVED_COUNT = "sudoku_9x9_solved_count"
private const val KEY_SUDOKU_BEST_SEC = "sudoku_9x9_best_sec"
private const val FREE_HINTS_PER_GAME = 2

// Google's official Android test Rewarded Ad unit ID
private const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
// Live AdMob Rewarded Ad unit ID for release builds
private const val LIVE_REWARDED_AD_UNIT_ID = "ca-app-pub-8250990399942328/5942089098"

internal fun rewardedAdUnitId(): String =
    if (BuildConfig.DEBUG) TEST_REWARDED_AD_UNIT_ID else LIVE_REWARDED_AD_UNIT_ID

internal tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private enum class SudokuDifficulty(
    val label: String,
    val blanks: Int,
    val bgColor: Color,
    val borderColor: Color,
    val textColor: Color
) {
    EASY("Easy", 42, Color(0xFFDBEAFE), Color(0xFF93C5FD), Color(0xFF1D4ED8)),
    MEDIUM("Med", 50, Color(0xFFFCE7F3), Color(0xFFF9A8D4), Color(0xFFBE185D)),
    HARD("Hard", 58, Color(0xFFFEE2E2), Color(0xFFFCA5A5), Color(0xFFB91C1C));

    fun next(): SudokuDifficulty = when (this) {
        EASY -> MEDIUM
        MEDIUM -> HARD
        HARD -> EASY
    }
}

private data class MiniSudokuPuzzle(
    val solution: List<Int>,
    val initialBoard: List<Int>,
    val givenMask: List<Boolean>
)

/**
 * Generates a genuinely random, non-cyclic 9×9 Sudoku using randomized DFS backtracking
 * with bitmask constraint checks and balanced, uniqueness-checked clue removal.
 */
private fun generateSudoku9x9(blanks: Int): MiniSudokuPuzzle {
    val rng = Random(System.nanoTime())
    val grid = IntArray(81)
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val boxMask = IntArray(9)

    fun place(idx: Int, num: Int) {
        val r = idx / 9
        val c = idx % 9
        val b = (r / 3) * 3 + (c / 3)
        val bit = 1 shl num
        grid[idx] = num
        rowMask[r] = rowMask[r] or bit
        colMask[c] = colMask[c] or bit
        boxMask[b] = boxMask[b] or bit
    }

    fun unplace(idx: Int, num: Int) {
        val r = idx / 9
        val c = idx % 9
        val b = (r / 3) * 3 + (c / 3)
        val clear = (1 shl num).inv()
        grid[idx] = 0
        rowMask[r] = rowMask[r] and clear
        colMask[c] = colMask[c] and clear
        boxMask[b] = boxMask[b] and clear
    }

    fun fillGrid(idx: Int): Boolean {
        if (idx == 81) return true
        val r = idx / 9
        val c = idx % 9
        val b = (r / 3) * 3 + (c / 3)
        val used = rowMask[r] or colMask[c] or boxMask[b]
        val candidates = (1..9).filter { (used and (1 shl it)) == 0 }.shuffled(rng)
        for (num in candidates) {
            place(idx, num)
            if (fillGrid(idx + 1)) return true
            unplace(idx, num)
        }
        return false
    }

    fillGrid(0)
    val solution = grid.toList()

    // Check uniqueness with MRV heuristic and a strict node budget so UI generation stays instant
    fun hasUniqueSolution(testBoard: IntArray, nodeBudget: Int = 2500): Boolean {
        val rMask = IntArray(9)
        val cMask = IntArray(9)
        val bMask = IntArray(9)
        for (i in 0 until 81) {
            val v = testBoard[i]
            if (v != 0) {
                val r = i / 9
                val c = i % 9
                val b = (r / 3) * 3 + (c / 3)
                val bit = 1 shl v
                rMask[r] = rMask[r] or bit
                cMask[c] = cMask[c] or bit
                bMask[b] = bMask[b] or bit
            }
        }
        var solutions = 0
        var nodes = 0
        var aborted = false

        fun search() {
            if (solutions >= 2 || aborted) return
            if (++nodes > nodeBudget) {
                aborted = true
                return
            }
            var bestIdx = -1
            var bestCount = 10
            var bestUsed = 0
            for (i in 0 until 81) {
                if (testBoard[i] != 0) continue
                val r = i / 9
                val c = i % 9
                val b = (r / 3) * 3 + (c / 3)
                val used = rMask[r] or cMask[c] or bMask[b]
                val count = 9 - Integer.bitCount(used and 0x3FE)
                if (count == 0) return
                if (count < bestCount) {
                    bestCount = count
                    bestIdx = i
                    bestUsed = used
                    if (count == 1) break
                }
            }
            if (bestIdx == -1) {
                solutions++
                return
            }
            val r = bestIdx / 9
            val c = bestIdx % 9
            val b = (r / 3) * 3 + (c / 3)
            for (num in 1..9) {
                val bit = 1 shl num
                if ((bestUsed and bit) != 0) continue
                testBoard[bestIdx] = num
                rMask[r] = rMask[r] or bit
                cMask[c] = cMask[c] or bit
                bMask[b] = bMask[b] or bit
                search()
                testBoard[bestIdx] = 0
                val clear = bit.inv()
                rMask[r] = rMask[r] and clear
                cMask[c] = cMask[c] and clear
                bMask[b] = bMask[b] and clear
                if (solutions >= 2 || aborted) return
            }
        }

        search()
        return !aborted && solutions == 1
    }

    // Remove clues in balanced random order across all 9 boxes while preserving a unique solution
    val targetBlanks = blanks.coerceIn(30, 58)
    val minCluesPerBox = when {
        targetBlanks >= 55 -> 1
        targetBlanks >= 48 -> 2
        else -> 3
    }
    val boxClues = IntArray(9) { 9 }
    val puzzleGrid = solution.toIntArray()
    val candidateIndices = (0 until 81).shuffled(rng)
    var removed = 0

    // Pass 1: remove cells while enforcing unique solution and balanced boxes
    val deferred = mutableListOf<Int>()
    for (idx in candidateIndices) {
        if (removed >= targetBlanks) break
        val b = ((idx / 9) / 3) * 3 + ((idx % 9) / 3)
        if (boxClues[b] <= minCluesPerBox) {
            deferred.add(idx)
            continue
        }
        val saved = puzzleGrid[idx]
        puzzleGrid[idx] = 0
        if (hasUniqueSolution(puzzleGrid.copyOf())) {
            boxClues[b]--
            removed++
        } else {
            puzzleGrid[idx] = saved
        }
    }

    // Pass 2: if budget/uniqueness left a few cells short of target difficulty, top up cleanly
    if (removed < targetBlanks) {
        val fallbackPool = (deferred + candidateIndices.filter { puzzleGrid[it] != 0 }).distinct().shuffled(rng)
        for (idx in fallbackPool) {
            if (removed >= targetBlanks) break
            val b = ((idx / 9) / 3) * 3 + ((idx % 9) / 3)
            if (boxClues[b] <= 1) continue
            val saved = puzzleGrid[idx]
            puzzleGrid[idx] = 0
            if (hasUniqueSolution(puzzleGrid.copyOf(), nodeBudget = 3500)) {
                boxClues[b]--
                removed++
            } else {
                puzzleGrid[idx] = saved
            }
        }
    }

    val givenMask = List(81) { idx -> puzzleGrid[idx] != 0 }
    return MiniSudokuPuzzle(
        solution = solution,
        initialBoard = puzzleGrid.toList(),
        givenMask = givenMask
    )
}

private fun hasConflict(board: List<Int>, idx: Int): Boolean {
    val value = board[idx]
    if (value == 0) return false
    val row = idx / 9
    val col = idx % 9
    val boxRowStart = (row / 3) * 3
    val boxColStart = (col / 3) * 3

    for (c in 0 until 9) {
        val other = row * 9 + c
        if (other != idx && board[other] == value) return true
    }
    for (r in 0 until 9) {
        val other = r * 9 + col
        if (other != idx && board[other] == value) return true
    }
    for (r in boxRowStart until boxRowStart + 3) {
        for (c in boxColStart until boxColStart + 3) {
            val other = r * 9 + c
            if (other != idx && board[other] == value) return true
        }
    }
    return false
}

private fun formatTimer(totalSec: Int): String {
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}

@Composable
fun MiniSudokuCard(
    isProUser: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(SUDOKU_PREFS, Context.MODE_PRIVATE) }

    var difficulty by remember { mutableStateOf(SudokuDifficulty.MEDIUM) }
    var puzzle by remember { mutableStateOf(generateSudoku9x9(difficulty.blanks)) }
    var board by remember(puzzle) { mutableStateOf(puzzle.initialBoard) }
    var selectedIdx by remember(puzzle) { mutableIntStateOf(-1) }
    var hintsLeft by remember(puzzle) { mutableIntStateOf(FREE_HINTS_PER_GAME) }
    var elapsedSec by remember(puzzle) { mutableIntStateOf(0) }
    var isSolved by remember(puzzle) { mutableStateOf(false) }
    var showErrors by remember(puzzle) { mutableStateOf(false) }
    var solvedCount by remember { mutableIntStateOf(prefs.getInt(KEY_SUDOKU_SOLVED_COUNT, 0)) }
    var bestSec by remember { mutableIntStateOf(prefs.getInt(KEY_SUDOKU_BEST_SEC, 0)) }
    var showHintAdDialog by remember { mutableStateOf(false) }

    // Rewarded Ad state (free users only)
    var rewardedAd by remember { mutableStateOf<RewardedAd?>(null) }
    var isLoadingAd by remember { mutableStateOf(false) }
    var adLoadError by remember { mutableStateOf<String?>(null) }

    fun loadRewardedAd() {
        if (isProUser || isLoadingAd || rewardedAd != null) return
        isLoadingAd = true
        adLoadError = null
        RewardedAd.load(
            context.applicationContext,
            rewardedAdUnitId(),
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingAd = false
                    adLoadError = null
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingAd = false
                    rewardedAd = null
                    adLoadError = "Ad unavailable right now"
                }
            }
        )
    }

    LaunchedEffect(isProUser) {
        if (!isProUser) loadRewardedAd()
    }

    DisposableEffect(Unit) {
        onDispose {
            rewardedAd = null
        }
    }

    LaunchedEffect(puzzle, isSolved, showHintAdDialog) {
        while (!isSolved && !showHintAdDialog) {
            delay(1.seconds)
            elapsedSec += 1
        }
    }

    fun startNewGame(nextDifficulty: SudokuDifficulty = difficulty) {
        difficulty = nextDifficulty
        puzzle = generateSudoku9x9(nextDifficulty.blanks)
        showHintAdDialog = false
    }

    fun applyValue(num: Int) {
        if (isSolved || selectedIdx !in 0..80 || puzzle.givenMask[selectedIdx]) return
        val updated = board.toMutableList()
        updated[selectedIdx] = num
        board = updated
        showErrors = false
        if (updated.none { it == 0 }) {
            if (updated.indices.none { hasConflict(updated, it) }) {
                isSolved = true
                solvedCount += 1
                val newBest = if (bestSec == 0 || elapsedSec < bestSec) elapsedSec else bestSec
                bestSec = newBest
                prefs.edit {
                    putInt(KEY_SUDOKU_SOLVED_COUNT, solvedCount)
                    putInt(KEY_SUDOKU_BEST_SEC, newBest)
                }
            } else {
                showErrors = true
                Toast.makeText(context, "Some digits conflict — review highlighted cells", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun onCheckClicked() {
        if (isSolved) return
        val hasMistake = board.indices.any { idx ->
            board[idx] != 0 && !puzzle.givenMask[idx] && (hasConflict(board, idx) || board[idx] != puzzle.solution[idx])
        }
        showErrors = !showErrors
        if (showErrors) {
            Toast.makeText(
                context,
                if (hasMistake) "Highlighted cells need another look" else "Everything filled so far looks correct!",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun revealHintNow() {
        val targetIdx = when {
            selectedIdx in 0..80 && board[selectedIdx] != puzzle.solution[selectedIdx] -> selectedIdx
            else -> board.indices.filter { board[it] != puzzle.solution[it] }.randomOrNull() ?: -1
        }
        if (targetIdx == -1) return
        selectedIdx = targetIdx
        applyValue(puzzle.solution[targetIdx])
    }

    fun onHintClicked() {
        if (isSolved) return
        if (isProUser) {
            revealHintNow()
        } else if (hintsLeft > 0) {
            hintsLeft -= 1
            revealHintNow()
        } else {
            loadRewardedAd()
            showHintAdDialog = true
        }
    }

    fun showRewardedAdForHint() {
        val activity = context.findHostActivity()
        val ad = rewardedAd
        if (activity == null) {
            Toast.makeText(context, "Unable to show ad right now", Toast.LENGTH_SHORT).show()
            return
        }
        if (ad == null) {
            loadRewardedAd()
            Toast.makeText(context, "Loading ad, please try again in a moment", Toast.LENGTH_SHORT).show()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                loadRewardedAd()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                Toast.makeText(context, "Could not display ad", Toast.LENGTH_SHORT).show()
                loadRewardedAd()
            }
        }

        showHintAdDialog = false
        rewardedAd = null
        ad.show(activity) {
            // Granted strictly when AdMob confirms the user earned the reward
            revealHintNow()
            Toast.makeText(context, "+1 Hint unlocked!", Toast.LENGTH_SHORT).show()
        }
    }

    val borderBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFF9A8D4).copy(alpha = 0.72f), Color(0xFF93C5FD).copy(alpha = 0.72f))
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header Row: Title | Difficulty Toggle | Timer | New
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("🧩", fontSize = 15.sp)
                    Column {
                        Text(
                            text = "Sudoku 9×9",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        val statsText = if (bestSec > 0) {
                            "Won: $solvedCount • Best ${formatTimer(bestSec)}"
                        } else {
                            "Classic offline brain break"
                        }
                        Text(
                            text = statsText,
                            fontSize = 9.5.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Difficulty Toggle Pill (Easy -> Med -> Hard)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = difficulty.bgColor,
                        border = BorderStroke(0.8.dp, difficulty.borderColor),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { startNewGame(difficulty.next()) }
                    ) {
                        Text(
                            text = difficulty.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = difficulty.textColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    // Timer Pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = formatTimer(elapsedSec),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    // New Puzzle Icon
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFEDE9FE),
                        border = BorderStroke(0.8.dp, Color(0xFFC4B5FD)),
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { startNewGame() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "New Sudoku",
                                tint = Color(0xFF6D28D9),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // 9x9 Sudoku Grid (3x3 sub-boxes) — minimal assists so digits aren't visually given away
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .border(1.5.dp, Color(0xFF1E3A8A), RoundedCornerShape(9.dp))
                    .background(Color.White)
            ) {
                for (r in 0 until 9) {
                    if (r == 3 || r == 6) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.6.dp)
                                .background(Color(0xFF1E3A8A))
                        )
                    } else if (r > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color(0xFFCBD5E1))
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        for (c in 0 until 9) {
                            if (c == 3 || c == 6) {
                                Box(
                                    modifier = Modifier
                                        .width(1.6.dp)
                                        .fillMaxHeight()
                                        .background(Color(0xFF1E3A8A))
                                )
                            } else if (c > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(Color(0xFFCBD5E1))
                                )
                            }

                            val idx = r * 9 + c
                            val value = board[idx]
                            val isGiven = puzzle.givenMask[idx]
                            val isSelected = idx == selectedIdx
                            val isMarkedWrong = showErrors && value != 0 && !isGiven &&
                                (hasConflict(board, idx) || value != puzzle.solution[idx])

                            val cellBg = when {
                                isSolved -> Color(0xFFDCFCE7)
                                isMarkedWrong -> Color(0xFFFFE4E6)
                                isSelected -> Color(0xFFBAE6FD)
                                isGiven -> Color(0xFFF8FAFC)
                                else -> Color.White
                            }
                            val cellTextColor = when {
                                isMarkedWrong -> Color(0xFFBE123C)
                                isGiven -> Color(0xFF0F172A)
                                else -> Color(0xFF1D4ED8)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(cellBg)
                                    .clickable { selectedIdx = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                if (value != 0) {
                                    Text(
                                        text = value.toString(),
                                        fontSize = 15.sp,
                                        fontWeight = if (isGiven) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = cellTextColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Solved Banner
            AnimatedVisibility(
                visible = isSolved,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(150))
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDCFCE7),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🎉 Solved in ${formatTimer(elapsedSec)}!",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF166534)
                        )
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = Color(0xFF16A34A),
                            modifier = Modifier.clickable { startNewGame() }
                        ) {
                            Text(
                                text = "Play Again",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Number Pad (1–9 in one clean row)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                (1..9).forEach { num ->
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(0.8.dp, Color(0xFF93C5FD)),
                        modifier = Modifier
                            .weight(1f)
                            .height(33.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { applyValue(num) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = num.toString(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E3A8A)
                            )
                        }
                    }
                }
            }

            // Compact Utility Row: Erase | Check | Hint (Rewarded Ad when 0 left)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFE4E6),
                    border = BorderStroke(0.8.dp, Color(0xFFFDA4AF)),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { applyValue(0) }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Erase",
                            tint = Color(0xFFBE123C),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Erase",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBE123C)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (showErrors) Color(0xFFE0F2FE) else Color(0xFFF1F5F9),
                    border = BorderStroke(0.8.dp, if (showErrors) Color(0xFF7DD3FC) else Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCheckClicked() }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Check",
                            tint = if (showErrors) Color(0xFF0369A1) else Color(0xFF475569),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showErrors) "Hide" else "Check",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showErrors) Color(0xFF0369A1) else Color(0xFF475569)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(0.8.dp, Color(0xFFFCD34D)),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onHintClicked() }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Hint",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = when {
                                isProUser -> "Hint (Unlimited)"
                                hintsLeft > 0 -> "Hint ($hintsLeft left)"
                                else -> "Hint (Watch Ad)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // AdMob Rewarded Ad Dialog to earn +1 Hint (free users only)
    if (showHintAdDialog) {
        AlertDialog(
            onDismissRequest = { showHintAdDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Watch Ad for +1 Hint",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Watch a short ad to reveal 1 cell, or upgrade to PRO for unlimited ad-free hints.",
                        fontSize = 12.5.sp,
                        color = Color(0xFF475569)
                    )
                    when {
                        isLoadingAd -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF1D4ED8)
                            )
                            Text(
                                text = "Loading rewarded ad…",
                                fontSize = 11.5.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        adLoadError != null -> Text(
                            text = adLoadError!!,
                            fontSize = 11.5.sp,
                            color = Color(0xFFBE123C),
                            fontWeight = FontWeight.Medium
                        )
                        rewardedAd != null -> Text(
                            text = "Rewarded ad ready — tap Watch Ad below.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showRewardedAdForHint() },
                    enabled = rewardedAd != null,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isLoadingAd) "Loading…" else "Watch Ad",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showHintAdDialog = false
                            context.startActivity(Intent(context, ProBillingActivity::class.java))
                        }
                    ) {
                        Text("PRO", fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                    }
                    TextButton(onClick = { showHintAdDialog = false }) {
                        Text("Close", color = Color(0xFF64748B))
                    }
                }
            }
        )
    }
}
