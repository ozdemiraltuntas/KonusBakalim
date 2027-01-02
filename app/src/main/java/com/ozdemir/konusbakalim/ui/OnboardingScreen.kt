package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.AUDIENCES
import com.ozdemir.konusbakalim.data.Settings

/**
 * İlk açılış: "Seni tanıyalım".
 * Seçime göre önerilen konu, büyük yazı ve yavaş konuşma ayarlanır.
 */
@Composable
fun OnboardingScreen(settings: Settings, onDone: () -> Unit) {
    var picked by remember { mutableStateOf(settings.audience) }
    var big by remember { mutableStateOf(settings.bigText) }
    var slow by remember { mutableStateOf(settings.slowVoice) }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Leo(modifier = Modifier.weight(0.3f))
            Spacer(Modifier.width(12.dp))
            Bubble(
                main = "Hi! I'm ${com.ozdemir.konusbakalim.avatar.Teachers.current.name}.",
                sub = "Merhaba! Ben ${com.ozdemir.konusbakalim.avatar.Teachers.current.name}. Sana en uygun dersleri seçmem için seni biraz tanıyayım.",
                modifier = Modifier
                    .weight(0.7f)
                    .padding(bottom = 8.dp)
            )
        }
        Text("Seni en iyi hangisi anlatıyor?", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)

        AUDIENCES.forEach { a ->
            val sel = picked == a.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (sel) K.BlueSoft else K.Card)
                    .then(if (sel) Modifier.border(2.dp, K.Blue, RoundedCornerShape(18.dp)) else Modifier)
                    .clickable(role = Role.RadioButton) {
                        picked = a.id
                        // Emekli / sıfırdan seçince kolaylıkları öner
                        if (a.id == "emekli") {
                            big = true
                            slow = true
                        }
                        if (a.id == "sifir") slow = true
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (sel) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (sel) K.Blue else K.Muted
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(a.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                    Text(a.subtitle, fontSize = 13.sp, color = K.Muted)
                }
            }
        }

        Text("Kolaylıklar", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink, modifier = Modifier.padding(top = 6.dp))
        OnbSwitch("Büyük yazı", "Yazılar daha büyük ve rahat okunur", big) { big = it }
        OnbSwitch("Yavaş konuşulsun", "Kelimeler daha yavaş ve net söylenir", slow) { slow = it }

        PrimaryButton(
            text = "Başlayalım",
            onClick = {
                val p = picked ?: return@PrimaryButton
                settings.saveProfile(p, big, slow)
                onDone()
            },
            enabled = picked != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight
        )
        Text(
            "Bunu sonra Ayarlar'dan değiştirebilirsin. Bütün konular her zaman açık.",
            fontSize = 12.sp,
            color = K.Muted
        )
        Spacer(Modifier.size(12.dp))
    }
}

@Composable
private fun OnbSwitch(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.Card)
            .clickable(role = Role.Switch) { onChange(!value) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
            Text(sub, fontSize = 13.sp, color = K.Muted)
        }
        Switch(
            checked = value,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = K.Blue)
        )
    }
}
