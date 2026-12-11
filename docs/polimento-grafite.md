# Polimento da prévia grafite

- Em vez de criar botões de navegação, mantemos favoritos ao alcance, busca por gesto e régua estável. A letra acompanha o dedo sem esperar a animação.
- O cabeçalho não repete o nome do launcher. A régua mantém 48 dp de largura e se adapta à altura livre; a tela inicial preserva data, relógio e contraste.
- O movimento só sinaliza entrada ou foco: uma variação de opacidade de 115 ms e a entrada da letra em 100 ms. Não há espera no caminho para abrir apps. Respeitamos a preferência do Android que desliga animações.
- Não há serviço de acessibilidade. As notificações continuam pela barra nativa.
- Referências: [navegação com uma mão e animação da Niagara](https://help.niagaralauncher.app/article/83-press-kit), [gesto de busca](https://help.niagaralauncher.app/article/90-mastering-the-search-gesture) e [métricas do Android para frames](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics).
- O emulador cobre estados e gestos. Medir suavidade em um aparelho real é uma verificação separada.
