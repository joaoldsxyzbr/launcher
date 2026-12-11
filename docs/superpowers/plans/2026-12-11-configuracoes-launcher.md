# Plano: Configurações por categorias

> Etapa de planejamento. Implementar só depois da revisão deste plano. Na execução, usar TDD e verificar pelo ponto de entrada real do Launcher.

**Objetivo.** Substituir somente a lista longa atrás do botão atual `⋯` por uma tela nativa, cheia e grafite. Nenhuma função nova, nenhum gesto novo, sem copiar nome/fonte/ícones de outro launcher. Entrega ao João: **somente capturas reais do Android**; APK interno só para testar.

## Desenho e mapa integral

```
‹ Voltar                 Configurações
                         Ajustes do Launcher

Aparência              ›   Densidade, ícones, papel de parede e widget
Apps e favoritos       ›   Organizar favoritos, grupos e apps ocultos
Gestos                 ›   Guia de gestos e lado da régua
Sistema                ›   Tela inicial padrão, atualização e backup

Atalhos
Todos os apps          ›
Pesquisar aplicativos  ›
```

O lado da régua fica uma vez, em Gestos. Cada categoria abre uma página com a mesma barra superior e itens de uma coluna. Mostrar estado atual verificável em texto secundário (densidade, papel de parede, lado da régua), sem mudar como cada opção funciona.

| Página | Itens |
| --- | --- |
| Aparência | Densidade da lista; Mostrar/Ocultar papel de parede, na mesma disponibilidade; Pacote de ícones; Widget do Início |
| Apps e favoritos | Editar favoritos; Grupos de favoritos; Apps ocultos; Restaurar sugestões ocultas, apenas se veio da Busca vazia e há sugestões ocultas, como hoje |
| Gestos | Como usar os gestos; Índice à esquerda/à direita (preservar ação e mostrar o lado atual) |
| Sistema | Escolher tela inicial padrão; Atualizações; Backup local; Sobre esta prévia |
| Atalhos, na raiz | Todos os apps; Pesquisar aplicativos. Fecham Configurações e abrem a tela já existente |

## Decisão técnica

Preferir uma superfície nativa cheia em uma `Window` própria, atrelada à `Inicio` (um `Dialog` não flutuante com layout ocupando a tela, não um popup visual), isolada em `TelaConfiguracoes.kt`. A navegação por estado raiz/categoria evita mexer no enum da Home ou compartilhar seu despacho de gestos, e permite callbacks de widget, atualização e seletor continuarem na `Inicio`. Rejeitar nova Activity: exigiria mover/religar ações que dependem da Activity, da largura da Home ou da seleção atual. Rejeitar embutir a UI em `trocar(Tela)`: coloca régua, busca/IME e estado de navegação existentes no caminho da mudança.

O botão existente abre a nova janela. Voltar na barra, gesto ou botão Android executam a mesma transição: subdiálogo → categoria (nativo), categoria → raiz, raiz → superfície anterior sem limpar texto/rolagem. Atalhos fecham a janela (não empilhar cópias). Pressionar Home segue o fluxo normal de `Inicio.onNewIntent`, evitando Configurações reaparecer no retorno. Para o papel de parede, conferir a recriação necessária no código atual e restaurar somente a rota de Configurações, sem alterar persistência ou gesto. Seletores do Android, consentimento do widget, tela inicial padrão, instalador e teclado continuam externos/nativos. Menus contextuais de apps não mudam.

Visual próprio: #151515 / #C3C3C3, texto primário claro e secundário legível já na família visual existente. Linhas com alvo mínimo 48dp, conteúdo rolável, fontes em sp, títulos que quebram linha, foco visível, ícones/chevrons decorativos fora da leitura duplicada, insets de status/navegação. O título da categoria é o destino de foco ao navegar; voltar restaura foco ao item anterior quando disponível. Não trocar fonte ou introduzir biblioteca. Referências: [Back em Dialog](https://developer.android.com/reference/android/app/Dialog#getOnBackInvokedDispatcher()), [acessibilidade de Views](https://developer.android.com/guide/topics/ui/accessibility/views/apps-views).

## Passos e prova

1. [ ] Adicionar primeiro teste de caminho pelo ponto real `⋯` em `testes/configuracoes_android.py`: falta Aparência/categorias na base; incluir contratos das 16 opções possíveis, estados condicionais e atalhos visíveis. Rodar RED no Android 15. Acrescentar registrador de capturas só depois de título e itens confirmados.
2. [ ] Implementar apresentador e rota em `app/src/main/java/br/com/joaolds/launcher/TelaConfiguracoes.kt` e ajustar `Inicio.opcoes()` para fornecer ações e estados já existentes. Tema dedicado só se necessário, sem modificar o tema da Activity. Verificar navegação com Back de Android 13+ e fallback 26–32, lifecycle sem vazamento de janela, sem permissões novas.
3. [ ] Atualizar o acesso dos testes existentes para o caminho real das categorias sem encurtar as verificações: `previa_android.py`, `alfabeto_regressao.py`, `densidade_lista.py`, `atualizacao_android.py`, `papel_de_parede_android.py`, catálogo e favoritos/grupos (helper reutilizável). Verificar manter estado quando voltar, fechar pelo botão/gesto, ação de densidade/lado persistindo ao reiniciar, e abrir/cancelar seletores nativos.
4. [ ] Rodar Android 15 com dimensões normais e tela compacta (~340×455 dp), fonte ampliada até 200% e dois tipos de navegação quando suportados. Garantir rolagem, dimensões de foco/toque e ausência de recorte; não alegar TalkBack nem aparelho físico sem teste. Verificar que Home, lista, busca/IME, widget/backup, atualizador e menu contextual não regrediram.
5. [ ] Capturar `01-configuracoes.png`, `02-aparencia.png`, `03-apps-e-favoritos.png`, `04-gestos.png`, `05-sistema.png`, checar visual real, salvar unicamente estes PNGs para envio. Sem APK em Library, sem release, sem merge em main.
