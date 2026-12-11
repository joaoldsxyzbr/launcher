# Plano de evolução do launcher

Referência principal: navegação com uma mão no Niagara. O projeto mantém identidade própria, tela inicial sem botões extras e funcionamento local. As entregas são incrementais em branches, sem merge nem release sem nova autorização.

## Etapa 1: gestos e fluidez

1. Abrir as notificações com gesto descendente claro no início. Acesso de acessibilidade desligado por padrão, com consentimento e habilitação manual. Só abrir o painel oficial, sem eventos nem leitura de tela/notificações.
2. Mostrar ações rápidas ao deslizar lateralmente em favoritos. Usar atalhos oferecidos pelo Android; manter caminhos acessíveis, toque, toque longo e rolagem vertical.
3. Preparar e executar medição no telefone quando houver acesso autorizado. Até lá, separar regressões no emulador de desempenho físico.

Aceite: teste em Android 15 com serviço desligado e ligado apenas no emulador de teste, gesto vertical sem falsos disparos, atalho pelo gesto e toque longo, roteiro de medição testável sem registrar dados pessoais.

## Etapa 2: organização da tela inicial

4. Editar vários favoritos de uma vez.
5. Ocultar/restaurar sugeridos recentes apenas na busca vazia.
6. Abrir alarmes pelo relógio e agenda pela data, se houver app compatível.
7. Agrupar apps em um favorito expansível.
8. Usar papel de parede do Android com contraste de leitura, opcional.
9. Escolher densidade compacta ou espaçada.
10. Salvar apelidos locais sem renomear o app no Android.
11. Ocultar/restaurar apps na lista sem desinstalar.

Aceite: ajustes persistem após reabrir; fallback continua quando um app é desinstalado; recursos não cobrem nem capturam gestos do sistema. Busca, favoritos e acesso à configuração permanecem previsíveis.

## Etapa 3: acabamento e portabilidade

12. Aproximações de digitação somente quando a busca exata/prefixos não encontrar nada.
13. Ícones escolhidos por app e pacotes compatíveis, com fallback para o ícone nativo.
14. Um widget opcional, com seletor e consentimento do Android; sem exigir permissão para usar o launcher.
15. Exportar/importar dados locais por seletor do Android, com formato versionado e validação antes de alterar favoritos e ajustes.

Aceite: preservar compatibilidade e defaults, impedir importação inválida de sobrescrever preferências, garantir que funções opcionais não travem a home. Em cada entrega, gerar APK e prints da versão exata que passou nos testes e listar o que ficou sem verificação.
