# Status do projeto

**Repo:** https://github.com/futebolgol384-web/StickmanSoccer2014-Mod (privado)

## Feito

- [x] Engenharia reversa completa
- [x] APK original v2.9 recebido (`stickman-soccer-2014-2-9.apk`)
- [x] APK **reassinado** gerado (base para mods)
- [x] Keystore de debug criado
- [x] Documentação + workflow Actions

## Em andamento

- [ ] Patch de unlock (modos/times/Become a Pro)
- [ ] Remoção/desativação de ads
- [ ] Controle de velocidade (além de `g_fastGame`)

## Arquivo gerado nesta sessão

`StickmanSoccer2014_v2.9_resigned.apk` — jogo original reassinado.

### Como instalar

1. **Desinstale** a versão original do celular (assinatura diferente).
2. Instale o APK reassinado:
   ```bash
   adb install -r StickmanSoccer2014_v2.9_resigned.apk
   ```
   Ou copie o arquivo para o Motorola Edge 40 Neo e abra.

### Keystore

- Arquivo: `debug.keystore`
- Senha: `android`
- Alias: `androiddebugkey`

## Próximo passo técnico

Aplicar patches no `libgameCore.so` / save e gerar nova versão assinada com o mesmo keystore.
