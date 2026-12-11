# Atualizações do launcher

Configurações → Atualizações → Verificar. O app consulta o GitHub apenas a pedido. Ele usa o APK da release estável mais recente, verifica tamanho e SHA-256, confirma o ID do launcher, exige versionCode maior e exige o mesmo conjunto de certificados ativos da instalação. Apenas um clique explícito depois da segunda validação abre o instalador do sistema. O Android e o Play Protect continuam decidindo se permitem a instalação.

## Como preparar uma versão elegível

Depois da validação e da autorização de publicação, gere o APK completo de release com o mesmo applicationId, versionCode maior e a mesma chave de assinatura das instalações que devem atualizar. Na release pública estável (não rascunho nem prévia), use uma tag simples como v1.2.3 e anexe o APK com nome `launcher.apk`. O GitHub deve informar o digest SHA-256 desse arquivo. Os ZIPs e os APKs temporários do GitHub Actions não são aceitos. Não coloque chaves ou credenciais no repositório.

As prévias de teste assinadas com chaves efêmeras ou diferentes não atualizam para outra assinatura. Não desinstale uma prévia sem antes exportar o backup, se for fazer uma migração explícita; o backup atual cobre somente favoritos ordenados e lado do índice, não todas as preferências.
