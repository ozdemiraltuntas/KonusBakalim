package com.ozdemir.konusbakalim.ui

import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Uygulama bir önceki sefer kapandıysa sebebini gösterir. */
@Composable
fun CrashDialog(report: String?) {
    var open by remember { mutableStateOf(report != null) }
    if (!open || report == null) return
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Uygulama kapanmıştı", fontWeight = FontWeight.ExtraBold, color = K.Ink) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Bu ekranın görüntüsünü al ya da \"Kopyala\"ya basıp geliştiriciye gönder. Sorunu bulmamıza yardım eder.",
                    fontSize = 14.sp,
                    color = K.Muted
                )
                Text(report, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = K.Ink, lineHeight = 14.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(report))
                Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
            }) { Text("Kopyala") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Kapat") } },
        containerColor = K.Card
    )
}
