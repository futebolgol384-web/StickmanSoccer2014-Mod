# Como gerar o APK no seu PC (uso pessoal)

O repositório no GitHub está privado. Como o jogo é comercial, o APK original deve ficar só com você.

## O que já sabemos

- Engine: Cocos2d-x + Box2D
- Core: `libgameCore.so`
- Flag `g_fastGame` já inicia com valor **1** no binário (o jogo pode sobrescrever pelo save)
- Unlock e ads são controlados no código nativo + save (`gamedata.plist`)
- Opções originais: duração 4/6/8/16 min, dificuldade Easy/Medium/Hard/Pro

## Gerar APK a partir do APK original

```bash
# 1. Decode
apktool d StickmanSoccer2014.apk -o decoded

# 2. (Futuro) aplicar patches em decoded/

# 3. Rebuild
apktool b decoded -o unsigned.apk

# 4. Alinhar e assinar
zipalign -v 4 unsigned.apk aligned.apk
apksigner sign --ks my.keystore --out Stickman_mod.apk aligned.apk

# 5. Instalar
adb install -r Stickman_mod.apk
```

## Unlock / ads / velocidade

Ainda **não** há patch estável e testado no aparelho.

Próximo passo técnico:
1. Jogar uma vez e extrair `gamedata.plist` do aparelho
2. Localizar checks de "Become a Pro" / `flagsUnlockState` no `.so`
3. Só então aplicar patch e testar no Edge 40 Neo

## GitHub Actions

Workflow base já existe. Para build automático:
- APK original como secret/arquivo privado (não no git)
- Keystore nos Secrets
- Steps de patch quando existirem
