# Otimizações internas do Launcher

> Para agentes: executar em etapas isoladas, com teste antes, revisão e verificação final.

**Objetivo:** liberar uso da lista sem esperar todos os ícones, reduzir trabalho repetido em recargas e por tecla e preservar aparência e gestos.
**Base:** `1460cea18be27d5e77d2e2be9df439e3d6e60dae` (prévia validada); comparar com esse SHA. O atualizador e a padronização seguem em outra branch. Não tocar em main, releases, permissões, dependências ou componentes visuais.

## 1. Catálogo, ícones e recargas — agente A
- `Inicio.kt`, `IconesPersonalizados.kt` e auxiliares Kotlin/testes próprios. Projetar e deduplicar registros, ordenar uma vez em background, publicar nomes e favoritos sem aguardar ícones. Resolver apenas itens visíveis sob demanda, dar prioridade aos favoritos visíveis, usar placeholder já existente/sem redesign e cache limitado. Aplicar ícone só se componente, associação da linha e geração coincidirem. Invalidar ao atualizar/desinstalar app e ao mexer em ícones/pacote/tema/densidade conforme uso atual. Não compartilhar Drawable mutável entre linhas; limitar fila/threads e preservar recuperação de AtomicFile.
- Teste vermelho/verde: catálogo clicável com resolução bloqueada; duplicatas não carregam duas vezes; reciclada não herda ícone; atualização de ícone preserva precedência e estado; nenhum resultado obsoleto chega à UI.
- Coalescer para uma recarga em voo e um pedido pendente mais atual; cancelamento cooperativo entre entradas, nenhuma publicação antiga, não prender executor de atalhos. Teste determinístico de rajada, destruição da tela e erro/retry. Medir pedidos/recargas publicadas.

## 2. Busca e projeção — agente B
- `Busca.kt` e testes Kotlin; no `Inicio.kt` só composição do filtro/dados derivados (carga e ícones pertencem ao A). Normalizar consulta uma vez; reaproveitar aliases/nomes/lookup por geração e snapshots de preferências; separar atualização efetiva de lista/régua do estado invisível. Manter o resultado exato, tratamento de acento, empate, Enter sem abrir sugestão, ordem dos favoritos, ocultos, grupos e recálculo de preferências. Evitar alterações em RecyclerView/Compose.
- Teste vermelho/verde: equivalência antes/depois, entradas 50/250/500, aliases, tolerância, ocultos e lista inalterada; registrar comparação de tempo de busca após aquecimento quando houver runtime Kotlin, sem extrapolar para o telefone.

## 3. Medição e índice — agente C
- Preservar aparência, geometria de toque, gestos, seleção e feedback; na régua só evitar reatribuição de texto quando a letra não muda se um teste do caminho mostrar repetição. Não trocar gradientes nem coalescer saltos sem evidência e regressão invariável. Testar D sem MOVE, D→F rápido, múltiplos dedos, cancelamento e primeira letra real da lista.
- Preparar repetição A/B no mesmo ambiente com conjuntos equivalentes de 50/250/500, marcando dados sintéticos. Separar TTID (primeiro desenho), nomes interativos e ícones visíveis, fria/quente; coletar medições de busca, eventos coalescidos e custo da régua quando viável. Reportar evidência/medição ausente; não prometer números em aparelho físico.

## Integração
Cada agente em branch/checkout próprio derivado da base, testes primeiro e commits pequenos; coordenar `Inicio.kt` por funções. Integrar catálogo, busca e medição em `experiencia/desempenho`, revisar diff, executar Kotlin, build/lint, Uiautomator e regressões do Android 15; comparar A/B e validar artefato/assinatura. Só entregar prévia da branch, sem main, publicação ou instalação no telefone.