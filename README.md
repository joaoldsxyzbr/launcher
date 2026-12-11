# Launcher Android

Primeira versão local de um launcher geral, separado do Meus Jogos. Favoritos em lista, índice lateral com letras dos aplicativos instalados e busca rápida. Leia [o escopo da prévia](docs/primeira-previa.md).

## Compilar e revisar

- Kotlin e Views nativas, sem Jetpack Compose e sem bibliotecas de interface.
- JDK 17, Gradle 8.9 e Android SDK 35.
- No Android Studio, abra esta pasta e sincronize o Gradle. No terminal, rode `gradle :app:assembleDebug :app:lintDebug`.
- Nesta branch, **Prévia do launcher Android** roda os testes de relevância da busca, compila o APK, roda o lint e confere os gestos no emulador Android 15. O artefato contém APK de teste e prints reais. Não há publicação automática. O Android 17 não foi validado nesta rodada.

## Uso

Abra o app como qualquer outro para conferir a prévia. Segure um app para fixar, mover na lista de favoritos ou retirar. A ordem fica no dispositivo. Arraste pelas letras da lateral para abrir a lista e saltar para uma letra; a letra ativa aparece ampliada fora do dedo. Na tela inicial, deslize para cima começando logo acima da barra do Android para abrir a busca, mesmo se a lista de favoritos ainda puder rolar. Deslizar pelo corpo da lista continua rolando. A busca ignora acentos, considera apelidos e nome original e só sugere aproximações sem resultado direto. Com um único resultado direto, use **Ir** no teclado para abrir o aplicativo. A lista e a busca também estão no menu `⋯`, sem depender de gestos. O mesmo menu permite colocar o índice do outro lado e consultar **Como usar os gestos**. Para notificações, deslize a partir da barra de status do Android. A troca do launcher padrão é opcional, em `⋯` → **Escolher tela inicial padrão**.

Apelidos, apps ocultos, grupos, densidade e edição em lote estão no menu. No Android 14 ou superior, é possível exibir o papel de parede do sistema sob uma camada escura. Para ícones, veja [personalização](docs/icones-personalizados.md); o [backup local](docs/backup-local.md) inclui favoritos e lado da régua, não todos os ajustes.

## Widget compacto (opcional)

O Início não exibe widget nem consulta a lista de widgets por padrão. Pelo menu `⋯` → **Widget do Início**, escolha **um** widget compacto do perfil atual. Se necessário, o Android mostra a autorização para vincular o widget; alguns provedores também abrem sua própria configuração. Abrir o menu não é autorização. O launcher não adiciona nada se você cancelar. Sem espaço suficiente no modo retrato, o widget fica oculto e não ocupa espaço nas outras telas.

Para retirar, use o mesmo menu → **Remover widget**. Isso libera o ID do Android sem desinstalar o aplicativo. Só o identificador é salvo no launcher. O conteúdo permanece sob responsabilidade do app que fornece o widget; não é inspecionado pelo launcher. Não há grade, redimensionamento manual, nem widgets de outros perfis nesta prévia.

Validação: `python3 testes/widget_contrato.py` verifica o contrato estático. Em um emulador Android de teste, confira:

1. Início limpo em uma instalação nova; cabeçalho e lista não mudam ao abrir e cancelar o seletor.
2. Selecione um widget compacto (por exemplo, um relógio de tamanho compatível, se instalado), negue o consentimento e volte ao Início. Não deve sobrar widget.
3. Reabra, selecione e autorize pela interface do Android, sem forçar permissões via ADB. Se o provedor pedir configuração, cancele uma vez antes de repetir e concluir. Confira que o widget aparece só no Início, mantém toques próprios e continua após fechar e reabrir.
4. O menu deve oferecer remoção, não a adição de um segundo widget. Remova, confirme e reabra para conferir que o espaço sumiu. Em um AVD dedicado, `adb shell dumpsys appwidget` deve deixar de listar o ID associado ao host do launcher.
5. Confira a tela curta/paisagem, índice de ambos os lados e a busca para verificar que a prévia não perdeu navegação.

Referência: [Framework oficial Android de hospedagem de widgets](https://developer.android.com/develop/ui/views/appwidgets/host).

## Limites da primeira versão

Não inclui clima integrado, grade de widgets, perfis de trabalho nem sincronização na nuvem. A checagem automatizada cobre telas centrais; acessibilidade com TalkBack e fluidez em celular real ainda precisam de validação. O app não pede acesso às notificações ou a um serviço de acessibilidade.
