package com.example.ui.match

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VnxNarrator

private val quickCalls = listOf(
    "⚽ GOL!" to "Goooool!",
    "🔥 GOLAÇO!" to "Golaço! Que pintura!",
    "🥅 PÊNALTI!" to "Pênalti!",
    "🚩 IMPEDIMENTO!" to "Impedimento!",
    "🟨 AMARELO!" to "Cartão amarelo!",
    "🟥 VERMELHO!" to "Cartão vermelho!",
    "⚠️ FALTA!" to "Falta!",
    "⚽ ESCANTEIO!" to "Escanteio!",
    "🧤 DEFESAÇA!" to "Defesaça do goleiro!",
    "🏆 FIM DE JOGO!" to "Fim de jogo!"
)

@Composable
fun NarratorPanel(narrator: VnxNarrator, modifier: Modifier = Modifier) {
    var phrase by remember { mutableStateOf("") }
    var voiceMenu by remember { mutableStateOf(false) }
    Column(
        modifier
            .width(300.dp)
            .heightIn(max = 210.dp)
            .background(Color(0xE60F172A), RoundedCornerShape(14.dp))
            .verticalScroll(rememberScrollState())
            .padding(10.dp)
    ) {
        if (!narrator.ready) {
            Text("Voz do Android indisponível ou carregando…", color = Color.White, fontSize = 12.sp)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            quickCalls.forEach { (label, speech) ->
                Button(onClick = { narrator.speak(speech) }) { Text(label, fontSize = 12.sp) }
            }
        }
        OutlinedTextField(
            value = phrase,
            onValueChange = { phrase = it.take(500) },
            label = { Text("Sua narração") },
            textStyle = LocalTextStyle.current.copy(color = Color.White),
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onClick = { narrator.speak(phrase) }) { Text("NARRAR", fontSize = 11.sp) }
            TextButton(onClick = { narrator.stop() }) { Text("PARAR", fontSize = 11.sp) }
            TextButton(onClick = { narrator.repeatLast() }) { Text("REPETIR", fontSize = 11.sp) }
        }
        Text("Velocidade", color = Color.White, fontSize = 12.sp)
        Slider(narrator.rate, { narrator.rate = it }, valueRange = 0.5f..2f, onValueChangeFinished = { narrator.save() })
        Text("Volume", color = Color.White, fontSize = 12.sp)
        Slider(narrator.volume, { narrator.volume = it }, valueRange = 0f..1f, onValueChangeFinished = { narrator.save() })
        Box {
            TextButton(onClick = { voiceMenu = true }) {
                Text("Voz: " + narrator.voiceName.ifEmpty { "padrão" })
            }
            DropdownMenu(voiceMenu, { voiceMenu = false }) {
                narrator.voices.forEach { voice ->
                    DropdownMenuItem(
                        text = { Text(voice.name) },
                        onClick = { narrator.selectVoice(voice); voiceMenu = false }
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(narrator.auto, { narrator.auto = it; narrator.save() })
            Text("  Narração automática", color = Color.White, fontSize = 12.sp)
        }
    }
}
