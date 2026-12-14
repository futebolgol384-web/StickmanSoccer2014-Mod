# Stickman Soccer 2014 — Relatório de Engenharia Reversa

**Package:** `com.djinnworks.StickmanSoccer2014`  
**Developer:** Djinnworks  
**Engine:** Cocos2d-x + Box2D  
**Core:** `libgameCore.so` (C++/Objective-C via Crystax)

## Arquitetura

| Camada | Tecnologia |
|--------|------------|
| Gráficos | Cocos2d-x |
| Física | Box2D (ragdoll nos stickmen) |
| Lógica | libgameCore.so |
| Java | Wrapper + SDKs (ads, billing, analytics) |

## Classes principais

- `CGStick` — personagem com ragdoll
- `CGBall` — bola (`passTo`, `shotTo`, `passHigh`)
- `GameEngineLandscapeCamera`
- `GameEngineController`
- `SeasonMngr` — temporadas e mata-mata

## Modos já existentes

Quick Match, Training, Short/Long Season, Djinnworks Cup, America/Europe Tournament, World Cup, Shootout, Beach, Street, Campaigns.

**Não existe** modo carreira completo (transferências, salários, etc.).

## Flags relevantes

- `g_fastGame` — modo acelerado
- `g_autoRun`, `g_demo`, `g_tutor`, `g_level`, `g_time`
- Unlock: “Become a Pro”, vídeos, vitória em quick game
- Save: `gamedata.plist`

## Limitação central

Movimento, IA, física e controles estão **compilados**. Melhorias profundas exigem patch binário do `.so` ou reimplementação.
