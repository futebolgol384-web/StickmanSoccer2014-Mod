# Status do projeto

**Repo:** https://github.com/futebolgol384-web/StickmanSoccer2014-Mod (privado)

## Feito

- [x] Engenharia reversa do APK e do `libgameCore.so`
- [x] Mapeamento de modos, flags, ads, opções
- [x] Documentação completa
- [x] Workflow GitHub Actions (base)
- [x] Confirmação: `g_fastGame` default = 1 no binário

## Não feito ainda (e por quê)

- [ ] APK modado com unlock total — precisa de patch testado no `.so`/save
- [ ] Remoção estável de ads — mesma razão
- [ ] Menu Lento/Médio/Rápido — não existe no original; só flag parcial
- [ ] Upload do jogo completo no git — desnecessário; use APK local + Actions secrets

## Como você joga agora

1. Use o APK original no aparelho
2. No jogo: Options → escolha duração e dificuldade
3. Quando houver patch estável, aplicamos e geramos o APK assinado

## Próximo passo recomendado

Enviar (ou descrever) o arquivo de save do jogo após uma partida, ou o APK original completo, para eu localizar os flags de unlock no save/`gamedata.plist` — caminho mais seguro que patch cego no `.so`.
