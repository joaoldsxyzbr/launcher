# Launcher Android

Primeira versão local de um launcher geral, separado do Meus Jogos. Favoritos em lista, índice lateral com letras dos aplicativos instalados e busca rápida. Leia [o escopo da prévia](docs/primeira-previa.md).

## Compilar e revisar

- Kotlin e Views nativas, sem Jetpack Compose e sem bibliotecas de interface.
- JDK 17, Gradle 8.9 e Android SDK 35.
- No Android Studio, abra esta pasta e sincronize o Gradle. No terminal, rode `gradle :app:assembleDebug :app:lintDebug`.
- No GitHub Actions, o fluxo manual **Prévia do launcher Android** tenta compilar e abrir o APK em um emulador Linux. O Android 15 roda o fluxo completo e guarda o APK e os prints reais. O Android 17 tem uma checagem separada de instalação e abertura; ela não substitui o fluxo completo. Sem publicação automática. O APK é para teste, não uma release.

## Uso

Abra o app como qualquer outro para conferir a prévia. Segure um app para fixar, mover na lista de favoritos ou retirar. A ordem fica no dispositivo. Arraste pelas letras da lateral para abrir a lista e saltar para uma letra. Na tela inicial, deslize para cima a partir da metade inferior, acima da barra do Android, para abrir a busca. A lista e a busca também estão no menu `⋯`, sem depender de gestos. O mesmo menu permite colocar o índice do outro lado e consultar **Como usar os gestos**. Para notificações, deslize a partir da barra de status do Android. A troca do launcher padrão é opcional, em `⋯` → **Escolher tela inicial padrão**.

## Limites da primeira versão

Não inclui clima, widgets, perfis de trabalho nem tema de ícones. A checagem automatizada cobre telas centrais; acessibilidade com TalkBack e fluidez em celular real ainda precisam de validação. O app não pede acesso às notificações ou a um serviço de acessibilidade.
