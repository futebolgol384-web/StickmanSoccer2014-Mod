# VNX Soccer 2.0 — atualização Hybrid + Complete

## Alterações aplicadas
- Movimento híbrido: resposta rápida ao joystick sem eliminar completamente a inércia.
- Curvas fechadas reduzem a velocidade de forma controlada; a penalidade é um pouco maior com a bola para valorizar domínio e drible.
- Atributos de ritmo e aceleração limitados ao intervalo válido de 40–99, evitando velocidades anormais em jogadores personalizados.
- Ajuste fino de velocidade-base, sprint e aceleração para manter ritmo arcade sem transformar todo jogador em um atleta com velocidade máxima.
- Mantidos os sistemas existentes de passe, chute, IA, colisões, regras, carreira, menus e controles.

## Observação técnica
Esta atualização altera o motor de movimento existente; não substitui o renderizador nem cria novas animações 3D. O projeto precisa ser compilado e testado no Android/GitHub Actions antes de instalar o APK. Recomenda-se testar: arrancadas, mudança brusca de direção, condução com a bola, colisões e jogadores com atributos extremos.
