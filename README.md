# Launcher Android

Primeira versão local de um launcher geral, separado do Meus Jogos. Favoritos em lista, índice lateral com letras dos aplicativos instalados e busca rápida. Leia [o escopo da prévia](docs/primeira-previa.md).

## Compilar e revisar

- Kotlin e Views nativas, sem Jetpack Compose e sem bibliotecas de interface.
- JDK 17, Gradle 8.9 e Android SDK 35.
- No Android Studio, abra esta pasta e sincronize o Gradle. No terminal, rode `gradle :app:assembleDebug :app:lintDebug`.
- No GitHub Actions, o fluxo manual **Prévia do launcher Android** tenta compilar e abrir o APK em um emulador Linux. Se passar, o artefato contém o APK e três prints reais. Sem publicação automática e sem assinatura de release.

## Uso

Abra o app como qualquer outro para conferir a prévia. Segure um app para fixar ou retirar dos favoritos. Use **Apps** para a lista e **Busca** para pesquisar. A troca do launcher padrão é opcional, pelo menu de configurações do próprio Android.

## Limites da primeira versão

Não inclui clima, widgets, perfis de trabalho nem tema de ícones. A checagem automatizada cobre telas centrais; reordenação avançada, acessibilidade de gestos e fluidez no celular ainda precisam de validação.
