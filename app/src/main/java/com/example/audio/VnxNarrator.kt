package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.runtime.*
import com.example.engine.MatchPhase
import com.example.engine.MatchSnapshot
import java.util.Locale

class VnxNarrator(context: Context) {
    private val prefs = context.getSharedPreferences("vnx_narrator", Context.MODE_PRIVATE)
    var ready by mutableStateOf(false)
        private set
    var voices by mutableStateOf<List<Voice>>(emptyList())
        private set
    var voiceName by mutableStateOf(prefs.getString("voice", "") ?: "")
        private set
    var rate by mutableStateOf(prefs.getFloat("rate", 1.1f))
    var volume by mutableStateOf(prefs.getFloat("volume", 1f))
    var auto by mutableStateOf(prefs.getBoolean("auto", true))
    private var last = ""
    private var previous: MatchSnapshot? = null
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                engine.language = Locale("pt", "BR")
                // Só vozes em português que funcionam sem internet
                voices = runCatching {
                    engine.voices.orEmpty()
                        .filter { it.locale.language == "pt" && !it.isNetworkConnectionRequired }
                        .sortedBy { it.name }
                }.getOrDefault(emptyList())
                voices.find { it.name == voiceName }?.let { engine.voice = it }
                ready = true
            }
        }
    }

    fun selectVoice(voice: Voice) {
        voiceName = voice.name
        tts?.voice = voice
        save()
    }

    fun save() {
        prefs.edit().putString("voice", voiceName).putFloat("rate", rate)
            .putFloat("volume", volume).putBoolean("auto", auto).apply()
    }

    fun speak(text: String) {
        val clean = text.trim().take(500)
        val engine = tts ?: return
        if (!ready || clean.isEmpty()) return
        last = clean
        engine.setSpeechRate(rate)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "vnx")
    }

    fun repeatLast() = speak(last)
    fun stop() { tts?.stop() }

    /** Narra apenas o que o motor confirmou, comparando dois quadros. */
    fun onSnapshot(now: MatchSnapshot) {
        val before = previous
        previous = now
        if (before == null || !auto) return
        val a = before.stats
        val b = now.stats
        val goal = b.homeGoals + b.awayGoals > a.homeGoals + a.awayGoals
        val text = when {
            now.phase == MatchPhase.FULLTIME && before.phase != MatchPhase.FULLTIME ->
                "Fim de jogo! ${now.homeClub.shortName} ${b.homeGoals}, ${now.awayClub.shortName} ${b.awayGoals}."
            goal -> {
                val club = if (b.homeGoals > a.homeGoals) now.homeClub else now.awayClub
                "Goool! É do ${club.shortName}!"
            }
            now.phase == MatchPhase.PENALTY_KICK && before.phase != MatchPhase.PENALTY_KICK -> "Pênalti marcado!"
            b.homeReds + b.awayReds > a.homeReds + a.awayReds -> "Cartão vermelho!"
            b.homeYellows + b.awayYellows > a.homeYellows + a.awayYellows -> "Cartão amarelo!"
            b.homeSaves + b.awaySaves > a.homeSaves + a.awaySaves -> "Defesaça do goleiro!"
            b.homeCorners + b.awayCorners > a.homeCorners + a.awayCorners -> "Escanteio!"
            else -> return
        }
        // Gol, pênalti e fim de jogo interrompem; o resto espera o silêncio
        val urgent = goal || now.phase == MatchPhase.FULLTIME || now.phase == MatchPhase.PENALTY_KICK
        if (urgent || tts?.isSpeaking != true) speak(text)
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
