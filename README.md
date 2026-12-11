# Launcher Android

Primeira versão local de um launcher geral, separado do Meus Jogos. Favoritos em lista, índice lateral com letras dos aplicativos instalados e busca rápida. Leia [o escopo da prévia](docs/primeira-previa.md).

## Compilar e revisar

- Kotlin e Views nativas, sem Jetpack Compose e sem bibliotecas de interface.
- JDK 17, Gradle 8.9 e Android SDK 35.
- No Android Studio, abra esta pasta e sincronize o Gradle. No terminal, rode `gradle :app:assembleDebug :app:lintDebug`.
- Nesta branch, **Prévia do launcher Android** roda os testes de relevância da busca, compila o APK, roda o lint e confere os gestos no emulador Android 15. O artefato contém APK de teste e prints reais. Não há publicação automática. O Android 17 não foi validado nesta rodada.

## Uso

Abra o app como qualquer outro para conferir a prévia. Segure um app para fixar, mover na lista de favoritos ou retirar. A ordem fica no dispositivo. Arraste pelas letras da lateral para abrir a lista e saltar para uma letra; a letra ativa aparece ampliada fora do dedo. Na tela inicial, deslize para cima começando logo acima da barra do Android para abrir a busca, mesmo se a lista de favoritos ainda puder rolar. Deslizar pelo corpo da lista continua rolando. A busca ignora acentos e prioriza o nome exato e prefixos; com um único resultado, use **Ir** no teclado para abrir o aplicativo. A lista e a busca também estão no menu `⋯`, sem depender de gestos. O mesmo menu permite colocar o índice do outro lado e consultar **Como usar os gestos**. Para notificações, deslize a partir da barra de status do Android. O gesto opcional abaixo da barra está desligado por padrão; veja a seção seguinte. A troca do launcher padrão é opcional, em `⋯` → **Escolher tela inicial padrão**.

## Gesto opcional de notificações

O painel é o do próprio Android. Para abri-lo com um deslize longo para baixo no **Início**, abra `⋯` → **Gesto de notificações**, leia o aviso e toque em **Aceitar e abrir configurações**. Nas configurações de Acessibilidade do Android, selecione **Launcher: gesto de notificações** e habilite manualmente. O launcher não habilita o serviço. Deslizes curtos e diagonais não abrem o painel; quando a lista tem favoritos acima da área visível, o gesto rola primeiro.

O serviço só abre o painel no gesto, não recebe tipos de eventos configurados, não recupera conteúdo da tela, não lê notificações e não coleta nem envia dados. Para interromper a ação no app, use **Desligar gesto**. Para revogar o acesso do Android, desative o serviço nas configurações de Acessibilidade. O gesto nativo na barra de status sempre continua disponível, inclusive em aparelhos que não disponibilizam o serviço para APKs instalados fora da loja.

Para verificação: `python3 testes/notificacoes_contrato.py` valida a configuração de privacidade. Com o APK aberto na tela inicial de um **emulador de teste**, rode `python3 testes/notificacoes_emulador.py` com o serviço desligado para conferir o aviso, o estado padrão e a abertura nativa pela barra de status. Aceite e habilite o serviço pela interface, volte ao início, e rode `python3 testes/notificacoes_emulador.py --ativado-manualmente` para conferir a abertura pelo gesto abaixo da barra. Não há comando de ativação automática. Antes de publicar no Google Play, revise a [política vigente da API de acessibilidade](https://support.google.com/googleplay/android-developer/answer/10964491?hl=pt-BR) e a declaração aplicável, sem designar o launcher como ferramenta de acessibilidade.

## Limites da primeira versão

Não inclui clima, widgets, perfis de trabalho nem tema de ícones. A checagem automatizada cobre telas centrais; acessibilidade com TalkBack e fluidez em celular real ainda precisam de validação. Não há acesso de leitura às notificações. O único serviço de acessibilidade é opcional e tem o escopo descrito acima.
