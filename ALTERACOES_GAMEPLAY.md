# VNX Soccer 2.0: atualização de gameplay

**Não compilado nem testado neste ambiente** (sem compilador Kotlin, Android SDK ou internet).
Valide pelo GitHub Actions, com `./gradlew :app:testDebugUnitTest` e jogando no aparelho.

## Arquivos modificados (app/src/main/java/com/example/engine/)
- PhysicsEngine.kt: velocidade +20%, perda de velocidade com bola, aceleração/freada/curva,
  primeiro toque, corpo bloqueando a bola, rebotes variados do goleiro, passes um pouco mais rápidos.
- TacticalAiEngine.kt: reação, erro de mira e de posição e antecipação por dificuldade; um interceptador
  por time; cobertura da pressão; zagueiros mais presos à linha; goleiro com mergulho, leitura de curva e saída no 1x1.
- MatchSimulationController.kt: adversário nunca corre mais que o jogador; resposta do joystick;
  enfiada no espaço; disputa na proteção de bola; câmera com zoom contextual.

## Ainda não feito
- Novas animações (carrinho, desarme, transições): o desenho dos jogadores não foi alterado.
- Cruzamentos e física de curva dos chutes: mantidos como estavam.
- Otimização Android medida (FPS, memória): não foi feito profiling.

## Roteiro de teste
1. Correr, parar e inverter a direção, com e sem bola.
2. Partida em Amador e em Lendário: comparar pressão, interceptações e passes.
3. Chutes nos cantos e um contra um (goleiro).
4. Uma partida completa, um campeonato e os três treinos.
