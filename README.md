# Stickman Soccer 2014 — Mod & Build

Repositório privado com análise, documentação e workflow para gerar APK.

**Package original:** `com.djinnworks.StickmanSoccer2014`  
**Engine:** Cocos2d-x + Box2D (lógica em `libgameCore.so`)

## Status atual

| Item | Status |
|------|--------|
| Engenharia reversa | Concluída |
| Documentação da arquitetura | Pronta |
| Unlock total / remover ads | Em planejamento (requer patch do `.so`) |
| Controle de velocidade (lento/médio/rápido) | Parcial (`g_fastGame` existe; menu completo não) |
| GitHub Actions para build | Workflow base incluso |

## Importante

- **Não** envie o APK/ZIP original completo para repositório público (direitos autorais).
- Coloque o APK original apenas localmente ou em release **privada**.
- A jogabilidade (IA, física, movimento) está compilada em nativo — não há código-fonte.

## Estrutura

```
├── docs/           # Relatórios de RE e viabilidade
├── .github/
│   └── workflows/  # Build do APK
├── scripts/        # Scripts auxiliares
└── README.md
```

## Como gerar o APK (resumo)

1. Tenha o APK original no PC.
2. Use o workflow (Actions) ou o guia em `docs/03_INSTRUCOES_APK.md`.
3. Assine o APK e instale no Motorola Edge 40 Neo (arm64-v8a).

## Dispositivo de teste

- Motorola Edge 40 Neo
- Android 15
- GPU Mali-G610 MC3
- ABI: **arm64-v8a**

## Próximos passos técnicos

1. Patch de unlock (flags / `gamedata.plist` / `Become a Pro`)
2. Desativar chamadas de ads (Unity Ads / AdMob) na medida do possível
3. Explorar `g_fastGame` e `worldTimeStep` para velocidade
4. Testar no aparelho real com `adb logcat`

Veja os arquivos em `docs/` para detalhes.
