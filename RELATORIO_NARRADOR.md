# VNX Narrator

ESTADO: código escrito, NÃO compilado e NÃO testado (ambiente sem Android SDK). Sem APK.

## Alterações
- Novo: audio/VnxNarrator.kt, ui/match/NarratorPanel.kt
- Editado: ui/match/MatchScreen.kt (botão 🎙 e eventos), AndroidManifest.xml (consulta ao serviço TTS)

## Limitações encontradas no motor
- Falta só existe como pênalti; falta fora da área segue o jogo.
- Não há cartões nem impedimento. Os botões manuais funcionam, mas esses avisos automáticos não disparam.

## Não feito nesta etapa
- Mudanças de jogabilidade, física e IA.

## Testar no celular
1. Compilar no Android Studio (ou ./gradlew assembleDebug).
2. Abrir partida, tocar em 🎙, testar NARRAR/PARAR/REPETIR, velocidade, volume e voz.
3. Segurar o joystick e tocar num botão de narração ao mesmo tempo.
4. Conferir gol, pênalti, escanteio, defesa e fim de jogo.
5. Repetir em modo avião (precisa de voz pt-BR instalada).
