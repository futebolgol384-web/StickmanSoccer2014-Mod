# VNX Soccer – ajustes de jogabilidade

Alterações aplicadas nesta cópia do projeto:

- Movimento dos jogadores: multiplicador global de velocidade `1.20` (+20%), preservando fatores de stamina, drible e aceleração.
- Amador, Semipro e Profissional: parâmetros originais mantidos.
- Internacional: reação, precisão e pressão da IA aumentadas.
- Lendário: reação, precisão e pressão da IA aumentadas ainda mais; maior alcance de interceptação e maior distância de tentativa de desarme.
- Menus, clubes, uniformes, modos e demais arquivos não foram intencionalmente alterados.

## Compilação

O projeto já contém `.github/workflows/gerar-apk.yml`. Envie o conteúdo deste ZIP para o repositório e execute o workflow `Criar APK do Futebol VNX`.

## Validação

O código foi editado e revisado estaticamente. A compilação local não pôde ser concluída neste ambiente porque o Gradle Wrapper precisa baixar Gradle 9.3.1 de `services.gradle.org`, e a conexão de rede não está disponível. Portanto, o APK ainda precisa ser compilado no GitHub Actions e testado no aparelho.
