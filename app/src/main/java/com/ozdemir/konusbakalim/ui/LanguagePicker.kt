package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.LANGS
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.translate.OfflineTranslator

/** Dil seçme penceresi. İndirilmiş paketler yeşil tikle gösterilir. */
@Composable
fun LanguagePicker(
    title: String,
    selected: String,
    translator: OfflineTranslator,
    onPick: (Lang) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        },
        title = { Text(title, fontWeight = FontWeight.ExtraBold) },
        text = {
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LANGS, key = { it.code }) { lang ->
                    val ready = translator.isReady(lang.code)
                    val busy = translator.downloading.contains(lang.code)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (lang.code == selected) K.BlueSoft else K.Card)
                            .clickable(role = Role.Button) { onPick(lang) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(lang.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                            Text(
                                when {
                                    busy -> "İndiriliyor…"
                                    ready -> "İnternetsiz hazır"
                                    else -> "İndirilmedi (~30 MB)"
                                },
                                fontSize = 12.sp,
                                color = if (ready) K.Green else K.Muted
                            )
                        }
                        when {
                            ready && lang.code != "en" -> IconButton(onClick = { translator.delete(lang.code) {} }) {
                                Icon(Icons.Filled.Delete, contentDescription = "${lang.name} paketini sil", tint = K.Muted)
                            }
                            ready -> Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Hazır",
                                tint = K.Green,
                                modifier = Modifier.size(22.dp)
                            )
                            !busy -> IconButton(onClick = { translator.download(lang.code) {} }) {
                                Icon(Icons.Filled.Download, contentDescription = "${lang.name} paketini indir", tint = K.Blue)
                            }
                        }
                    }
                }
            }
        },
        containerColor = K.Bg
    )
}
