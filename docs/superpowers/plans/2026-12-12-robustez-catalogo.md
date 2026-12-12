# Robustez do catálogo e recriação

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans; reproduza com systematic-debugging e teste antes de alterar produção.

**Objetivo:** preservar o contexto legítimo em Apps quando a Activity for recriada e verificar identidade/foco/favorito nos eventos reais de pacote.
**Arquitetura:** harness ADB no emulador Android 15; código nativo em `Inicio.kt` só se houver falha reproduzida. Para restauração, aproveitar o Bundle da Activity e as posições semânticas do primeiro catálogo assíncrono.
**Stack:** Kotlin, Gradle, Android API 35, ADB/UI Automator.
**Spec:** base `850d7c23e253c6e277f4bb092b9e4064a3906c76`; execução autorizada como trilha separada do Launcher.

## Restrições

- Sem mudanças visuais, dependências, permissões, serviços, main, releases ou APK ao usuário.
- Não persistir consulta/IME em preferências nem acrescentar restauração de diálogos; preservar o contrato prévio de Configurações.
- Home deliberado continua voltando ao Início; reinstalação com novo componente não promove automaticamente um favorito antigo por nome/pacote.

## Foco

- Foco por componente com mesmo ID e rótulo trocado; remoção do componente não deixa alvo inválido.
- Catálogo carregado assincronamente: ignorar posições do estado de carregamento até a primeira projeção.
- Conteúdo deslocado/âncora ausente: preferir componente, depois letra e por fim índice já limitado.

## 1. Continuidades do catálogo

- [ ] Montar três versões de um mesmo pacote fixture e APKs suficientes para rolagem; instalar v1, favoritar e registrar seleção e âncora da lista.
- [ ] Com `adb install -r` em v2 (mesmo componente) e v3 (componente novo), verificar projeção e favoritos. Com `adb uninstall`, verificar remoção e ausência de favorito visível. Não mudar tratamento de replacing sem reproduzir o problema.
- [ ] Se algum teste ficar vermelho por comportamento, corrigir apenas a causa em `Inicio.kt` e repetir.

## 2. Recriação

- [ ] Com Apps posicionado em M, mudar configuração e verificar Apps/M; depois fundo por Activity externa, confirmar estado parado, usar `am kill`, observar mudança de PID e retomar **sem Home**. Verificar Apps/M.
- [ ] Somente após RED, capturar âncora em `onSaveInstanceState`, recuperar em `onCreate` e consumir em `publicarCatalogo` após o primeiro carregamento; Home invalida a restauração pendente.
- [ ] Testar Home como reset, Busca sem restauração de consulta/IME e ausência de diálogo novo. Rodar testes Kotlin e Android 15 e registrar commit/run exatos e limitações.
