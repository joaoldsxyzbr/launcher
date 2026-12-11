# Launcher Android

Primeira versão local de um launcher geral, separado do Meus Jogos. Favoritos em lista, índice lateral com letras dos aplicativos instalados e busca rápida. Leia [o escopo da prévia](docs/primeira-previa.md).

## Compilar e revisar

- Kotlin e Views nativas, sem Jetpack Compose e sem bibliotecas de interface.
- JDK 17, Gradle 8.9 e Android SDK 35.
- No Android Studio, abra esta pasta e sincronize o Gradle. No terminal, rode `gradle :app:assembleDebug :app:lintDebug`.
- Nesta branch, **Prévia do launcher Android** roda os testes de relevância da busca, compila o APK, roda o lint e confere os gestos no emulador Android 15. O artefato contém APK de teste e prints reais. Não há publicação automática. O Android 17 não foi validado nesta rodada.

## Uso

Abra o app como qualquer outro para conferir a prévia. Segure um app para fixar, mover na lista de favoritos ou retirar. A ordem fica no dispositivo. Arraste pelas letras da lateral para abrir a lista e saltar para uma letra; a letra ativa aparece ampliada fora do dedo. Na tela inicial, deslize para cima começando logo acima da barra do Android para abrir a busca, mesmo se a lista de favoritos ainda puder rolar. Deslizar pelo corpo da lista continua rolando. A busca ignora acentos e prioriza o nome exato e prefixos; com um único resultado, use **Ir** no teclado para abrir o aplicativo. A lista e a busca também estão no menu `⋯`, sem depender de gestos. O mesmo menu permite colocar o índice do outro lado e consultar **Como usar os gestos**. Para notificações, deslize a partir da barra de status do Android. A troca do launcher padrão é opcional, em `⋯` → **Escolher tela inicial padrão**.

Apelidos, apps ocultos, grupos, densidade e edição em lote estão no menu. No Android 14 ou superior, é possível exibir o papel de parede do sistema sob uma camada escura.

## Limites da primeira versão

Não inclui clima, widgets, perfis de trabalho nem tema de ícones. A checagem automatizada cobre telas centrais; acessibilidade com TalkBack e fluidez em celular real ainda precisam de validação. Não há acesso de leitura às notificações. A prévia não declara serviço de acessibilidade. O painel de notificações é aberto pela barra do próprio Android.
