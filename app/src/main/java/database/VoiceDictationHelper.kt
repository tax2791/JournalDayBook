package database

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.util.Locale

@Composable
internal fun rememberVoiceInputLauncher(
    onSpokenText: (String) -> Unit
): (String) -> Unit {
    val ctx = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()?.trim().orEmpty()
        if (spoken.isNotEmpty()) {
            onSpokenText(spoken)
        }
    }

    return { promptText ->
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
        }
        try {
            launcher.launch(speechIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                ctx,
                "Voice typing is not available on this device",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

internal fun insertDictatedText(
    current: TextFieldValue,
    spoken: String
): TextFieldValue {
    val raw = current.text
    val start = current.selection.min.coerceIn(0, raw.length)
    val end = current.selection.max.coerceIn(0, raw.length)
    val prefix = raw.substring(0, start)
    val suffix = raw.substring(end)
    val leadSpace = if (prefix.isNotEmpty() && !prefix.last().isWhitespace()) " " else ""
    val trailSpace = if (suffix.isNotEmpty() && !suffix.first().isWhitespace()) " " else ""
    val piece = leadSpace + spoken + trailSpace
    val nextText = prefix + piece + suffix
    val cursor = (prefix + piece).length
    return TextFieldValue(
        text = nextText,
        selection = TextRange(cursor)
    )
}
