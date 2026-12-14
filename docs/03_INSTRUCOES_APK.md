# Instruções para gerar / instalar o APK

## Requisitos no PC

- Java JDK 17+
- Android SDK (build-tools com `zipalign` e `apksigner`)
- [apktool](https://apktool.org/)
- [uber-apk-signer](https://github.com/patrickfav/uber-apk-signer) (opcional)

## Fluxo básico (sem patch ainda)

```bash
# 1. Decode
apktool d StickmanSoccer2014.apk -o decoded

# 2. (Futuro) aplicar patches em smali / lib /

# 3. Rebuild
apktool b decoded -o Stickman_mod_unsigned.apk

# 4. Alinhar e assinar
zipalign -v 4 Stickman_mod_unsigned.apk Stickman_mod_aligned.apk
apksigner sign --ks meu-keystore.jks --out Stickman_mod.apk Stickman_mod_aligned.apk

# 5. Instalar no aparelho
adb install -r Stickman_mod.apk
```

## Diagnóstico no Edge 40 Neo

```bash
adb logcat | grep -iE "djinnworks|cocos|gameCore|AndroidRuntime"
adb shell getprop ro.product.cpu.abi   # deve ser arm64-v8a
```

## GitHub Actions

O workflow em `.github/workflows/build-apk.yml` serve de base.  
Para builds automáticos você precisa:

1. Colocar o APK original como artifact secreto ou baixar de storage privado
2. Configurar keystore nos Secrets do repositório
3. Rodar o workflow manualmente (workflow_dispatch)

**Não** commitar keystore nem o APK original no git.
