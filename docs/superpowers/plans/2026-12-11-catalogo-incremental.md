# Catálogo incremental do Launcher: plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Objetivo:** manter a interface responsiva ao montar catálogo, régua e busca, e não reconstruir os dados dos demais apps quando um pacote mudar.
**Arquitetura:** um executor produz snapshots vinculados à geração atual; a UI só troca o snapshot e monta estado de tela. Uma fila une eventos distintos e consulta incrementalmente apenas no perfil atual; recarga integral confirma o estado no início e serve de recuperação.
**Base:** `43ed9edfc6928d17f1ea142448985c1e19d9ee0c`. O próprio escopo aprovado abaixo é a especificação deste plano.

## Restrições e revisão

Kotlin/Views, minSdk 26, targetSdk 35, sem bibliotecas, permissões ou serviços novos. Não alterar main, release, visual, updater ou os gatilhos dos gestos. Branch isolada. Identidades persistidas, ordenação pt-BR e # no fim não devem mudar. Casos de revisão: atividades múltiplas por pacote, evento durante consulta/snapshot, alias/ocultação enquanto recarrega, instalação na lista rolada e app atualizado durante um arrasto na régua.

## Tarefa 1: projeção fora da UI

- [ ] Estender `testes/CatalogoDesempenhoTest.kt` e rodar o Kotlin primeiro em RED: snapshot com 300/600 entradas, aliases/ocultos, ordenação estável, procura, seções com offsets e âncora estável.
- [ ] Implementar em `CatalogoDesempenho.kt` ou `CatalogoSnapshot.kt` a projeção isolada de Android. Em `Inicio.kt`, capturar preferências como snapshot, montar catálogo/índice/linhas APPS no executor, publicar só a geração atual e restaurar âncora por componente/seção com fallback por posição. Manter os resultados sincronizados com uma busca aberta e preservar o salto pendente da régua.
- [ ] Rodar contrato Kotlin e AVD: régua D→F, teclado/busca, itens reciclados, seleção, reentrada na Home.

## Tarefa 2: consulta localizada/invalidação

- [ ] TDD RED para vários pacotes enquanto uma consulta está pendente, repetir evento do mesmo pacote, remover/substituir pacote com múltiplas atividades e fallback integral sem perder atualizações.
- [ ] Em `Inicio.kt`, encaminhar somente eventos do perfil atual, conservar recarga global inicial/recuperação, atualizar somente as entradas e ícones dos pacotes processados. Não reter ícones obsoletos de pacote substituído. Build/visual/manifest não mudam.
- [ ] Compilar Kotlin/app, rodar lint e fixture real Android 15: instalar/atualizar/desabilitar/remover APK sintético com lista aberta; demais ícones/régua/posição permanecem. Registrar runs e limites, sem prometer ganhos num aparelho físico.

## Rollback

Cada etapa testada em commit próprio; reverter a alteração de catálogo ou descartar a branch sem tocar em dados persistidos. Não entregar APK antes dos testes de emulador; João testa no aparelho antes de qualquer release.
