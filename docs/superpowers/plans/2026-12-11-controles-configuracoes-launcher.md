# Plano: hierarquia e controles das Configurações

> Implementar depois da revisão. Capturas reais antes/depois, sem entregar ou publicar APK. Base validada: `14fbc53`.

**Objetivo:** reconhecer antes do toque o que abre outra etapa, o que tem valor selecionado e o que aplica uma ação. Manter quatro categorias, Atalhos separados e a mesma família grafite. Usar Niagara só como referência de clareza, sem imitar marca, fonte, conteúdo ou ativos.

## Escolhas e mapa

- **Navegação ›** para categorias, atalhos, fluxos internos e do Android: Editar favoritos, Grupos, Apps ocultos, Restaurar sugestões (mesma condição), Guia de gestos, Widget, Home padrão, Atualizações, Backup e Sobre. Rótulo/fala não parecem estado ou interruptor. Nas rotas Android, indicar que abre o sistema sem fingir que a permissão ou escolha já foi concedida.
- **Valor com seleção** para Densidade, Pacote de ícones e Lado da régua. Rótulo estável, valor real visível e um indicador de seleção distinto da seta de navegação. Em tela estreita/fonte alta, valor reacomodado abaixo do título. Densidade mantém opções e persistência; lado usa seleção nativa Esquerda/Direita e só chama a mesma ação existente se mudar. Pacote lê o padrão ou rótulo instalado sem persistência nova, busca o rótulo fora da montagem da Home e atualiza após confirmar troca. Se pacote configurado não puder ser resolvido, mostrar estado explícito em vez de afirmar um pacote ativo.
- **Ação direta sem seta** em Papel de parede: mostrar estado real (Visível/Oculto) e verbo Mostrar/Ocultar, com aviso “Aplica no Início”. Não usar switch que sugira permanência instantânea na categoria: no Android suportado, a operação precisa fechar a tela e recriar a Home, comportamento comprovado no CI. Preserve a condição de disponibilidade e a prévia real, não use estado otimista. O padrão de switch marcado ficaria reservado a ajustes que realmente funcionem em linha; não criar opção só para usar switch.
- **Ritmo**: reforçar hierarquia de títulos e estados, separar Atalhos por espaçamento e separador sutil, sem cards grandes, barras extras, centros temáticos ou mudança na Home. Áreas focáveis ≥48dp; foco visível, descrições acessíveis, ícones decorativos sem anúncios duplicados, texto que quebra e rolagem com fonte 200%. Nativo e sem biblioteca.

## Execução e evidência

1. [ ] RED pelo `⋯` no Android 15: falta identificador de tipo/valor explícito e Lado da régua não é um seletor na base. Definir testes do valor antes/depois, cancelamento sem alteração, reinício, ação de papel de parede e retorno de seletor; conservar testes históricos.
2. [ ] Em `TelaConfiguracoes.kt`, renderizar tipos Navegação, Valor e Ação; ajustar somente dados/callbacks de Configurações em `Inicio.kt`. Não mudar métodos/estado da Home, permissões, gestos, nem tema global. Reutilizar os modais e estados existentes, usando seletor nativo para escolher o lado.
3. [ ] GREEN dedicado em Android 15: quatro categorias, atalhos, cancelamento de seleção, mudança real de Densidade e Lado, atualização do estado/persistência e voltar. Renderizar fonte 200% em tamanho compacto e verificar foco/Back; manter seletor Android, widget, atualizador e wallpaper com testes de regressão. Apps restauráveis continuam condicionados à origem na busca vazia. Sem alegação de dispositivo físico ou auditoria TalkBack sem testes.
4. [ ] Antes: capturas reais da base, com o mesmo perfil/escala. Depois: raiz, quatro categorias e pelo menos um estado alterado de verdade (ex. Densidade Espaçada ou régua Esquerda). Conferir PNGs, título e valor antes do upload. Entregar apenas PNGs, sem APK, release ou merge em `main`.
