package br.com.joaolds.launcher;

import android.app.Instrumentation;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Mede estado estável de texto/lista no AVD; não mede o toque humano nem os ícones. */
final class BuscaLatenciaFixture {
    private static final String[] MODOS = {"tecla", "ime_acento", "ime_typo", "colar", "ime_ausente"};
    private static final int AQUECER = 8, REPETIR = 32;

    private static class Caso {
        final String modo, numero, esperado, consulta, prefixo;
        final boolean typo;
        Caso(int tipo, int numeroApp) {
            modo = MODOS[tipo];
            numero = String.format(Locale.ROOT, "%03d", numeroApp);
            String letra = String.valueOf((char) ('A' + numeroApp % 26));
            esperado = tipo == 4 ? "Nenhum aplicativo encontrado." : letra + " Fixture " + numero;
            typo = tipo == 2;
            consulta = tipo == 4 ? "zzzz inexistente " + numero :
                    letra + (typo ? " Fixtuer " : tipo == 1 ? " Fíxture " : " Fixture ") + numero;
            prefixo = tipo == 0 ? consulta.substring(0, consulta.length() - 1) : "";
        }
    }

    private static long agora() { return SystemClock.elapsedRealtimeNanos(); }
    private static void exigir(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    private static Object campo(Object alvo, String nome) throws ReflectiveOperationException {
        Field f = alvo.getClass().getDeclaredField(nome);
        f.setAccessible(true);
        return f.get(alvo);
    }
    private static Object chamar(Object alvo, String nome, Class<?>[] tipos, Object... args)
            throws ReflectiveOperationException {
        Method m = alvo.getClass().getDeclaredMethod(nome, tipos);
        m.setAccessible(true);
        return m.invoke(alvo, args);
    }
    private interface NaUi { void executar() throws Exception; }
    private static void ui(Instrumentation i, NaUi acao) {
        Throwable[] erro = {null};
        i.runOnMainSync(() -> { try { acao.executar(); } catch (Throwable t) { erro[0] = t; } });
        if (erro[0] != null) throw new AssertionError("Falha na UI", erro[0]);
    }

    private static boolean mostra(ListView lista, Caso caso) {
        if (lista.getCount() != (caso.typo ? 2 : 1) ||
                lista.getFirstVisiblePosition() != 0 || lista.getChildCount() < (caso.typo ? 2 : 1)) return false;
        if (caso.typo) {
            View cab = lista.getChildAt(0);
            if (!(cab instanceof TextView) || !"RESULTADOS APROXIMADOS".contentEquals(((TextView) cab).getText()))
                return false;
        }
        View linha = lista.getChildAt(caso.typo ? 1 : 0);
        if (linha instanceof LinearLayout) linha = ((LinearLayout) linha).getChildAt(1);
        return linha instanceof TextView && caso.esperado.contentEquals(((TextView) linha).getText());
    }

    private static final class Amostra implements TextWatcher, ViewTreeObserver.OnPreDrawListener {
        final ListView lista;
        final EditText entrada;
        final Caso caso;
        final CountDownLatch fim = new CountDownLatch(1);
        boolean registroPendente;
        long fila, injecao, recibo, texto, enviado, primeiro, estavel;
        Amostra(ListView lista, EditText entrada, Caso caso) {
            this.lista = lista;
            this.entrada = entrada;
            this.caso = caso;
        }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            if (recibo == 0) recibo = agora();
        }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) {
            if (caso.consulta.contentEquals(s)) texto = agora();
        }
        @Override public boolean onPreDraw() {
            if (registroPendente || estavel != 0 || !caso.consulta.contentEquals(entrada.getText()) || !mostra(lista, caso)) return true;
            registroPendente = true;
            lista.getViewTreeObserver().registerFrameCommitCallback(() -> {
                registroPendente = false;
                if (primeiro == 0) {
                    primeiro = agora();
                    // Solicita um próximo frame para confirmar a mesma lista; não conta como demora até a primeira exibição.
                    lista.postInvalidateOnAnimation();
                } else if (estavel == 0) {
                    estavel = agora();
                    fim.countDown();
                }
            });
            return true;
        }
        String csv() {
            exigir(fila <= injecao && injecao <= recibo && recibo <= texto && texto <= enviado
                    && enviado <= primeiro && primeiro <= estavel, "Marcos faltantes ou fora de ordem: " + caso.consulta);
            return String.format(Locale.ROOT, "%s,%s,%d,%d,%d,%d,%d,%d", caso.modo, caso.numero,
                    injecao - fila, recibo - injecao, texto - recibo, enviado - injecao,
                    primeiro - injecao, estavel - injecao);
        }
    }

    private static Amostra executar(Instrumentation i, Inicio inicio, EditText entrada, ListView lista, Caso caso)
            throws InterruptedException {
        Amostra sample = new Amostra(lista, entrada, caso);
        ui(i, () -> {
            entrada.setText(caso.prefixo);
            entrada.setSelection(entrada.length());
            if ("colar".equals(caso.modo)) {
                ClipboardManager cli = inicio.getSystemService(ClipboardManager.class);
                cli.setPrimaryClip(ClipData.newPlainText("fixture", caso.consulta));
            }
        });
        i.waitForIdleSync();
        sample.fila = agora();
        try {
            ui(i, () -> {
                entrada.addTextChangedListener(sample);
                lista.getViewTreeObserver().addOnPreDrawListener(sample);
                sample.injecao = agora();
                if ("tecla".equals(caso.modo)) {
                    int key = KeyEvent.KEYCODE_0 + caso.numero.charAt(2) - '0';
                    entrada.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
                    entrada.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
                } else if ("colar".equals(caso.modo)) {
                    exigir(entrada.onTextContextMenuItem(android.R.id.paste), "Colagem recusada");
                } else {
                    InputConnection conexao = entrada.onCreateInputConnection(new EditorInfo());
                    exigir(conexao != null && conexao.commitText(caso.consulta, 1), "InputConnection recusou texto");
                }
                sample.enviado = agora();
                exigir(caso.consulta.contentEquals(entrada.getText()), "UI não recebeu a consulta (" + caso.modo + ", " + caso.numero + ", foco=" + entrada.hasWindowFocus() + "): " + entrada.getText());
            });
            exigir(sample.fim.await(4, TimeUnit.SECONDS), "Não apareceu a lista esperada em dois frames: " + caso.consulta);
            return sample;
        } finally {
            ui(i, () -> {
                entrada.removeTextChangedListener(sample);
                lista.getViewTreeObserver().removeOnPreDrawListener(sample);
            });
        }
    }

    private static Caso caso(int rodada, int tipo) {
        return new Caso(tipo, (rodada * 11 + tipo * 71 + 3) % 500);
    }

    static void verificar(Instrumentation i, Bundle status, boolean somenteCpu) throws InterruptedException {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName("br.com.joaolds.launcher", "br.com.joaolds.launcher.Inicio")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Inicio inicio = (Inicio) i.startActivitySync(intent);
        EditText[] entrada = {null};
        ListView[] lista = {null};
        try {
            int[] inscritos = {0};
            long limite = SystemClock.uptimeMillis() + 15000;
            while (inscritos[0] < 500 && SystemClock.uptimeMillis() < limite) {
                ui(i, () -> {
                    if (!(Boolean) campo(inicio, "carregando") && inicio.hasWindowFocus()) {
                        inscritos[0] = ((java.util.List<?>) chamar(inicio, "getApps", new Class<?>[0])).size();
                    }
                });
                if (inscritos[0] < 500) SystemClock.sleep(40);
            }
            exigir(inscritos[0] >= 500, "Snapshot não tem 500 atividades: " + inscritos[0]);
            if (!somenteCpu) {
                ui(i, () -> {
                    chamar(inicio, "abrirBuscaComTeclado", new Class<?>[0]);
                    entrada[0] = (EditText) campo(inicio, "campo");
                    lista[0] = (ListView) campo(inicio, "lista");
                });
                SystemClock.sleep(350); // configuração inicial fora da janela de medição
                for (int rodada = 0; rodada < AQUECER + REPETIR; rodada++) {
                    for (int t = 0; t < MODOS.length; t++) {
                        int tipo = (rodada + t) % MODOS.length;
                        Amostra sample = executar(i, inicio, entrada[0], lista[0], caso(rodada, tipo));
                        String dados = sample.csv();
                        if (rodada >= AQUECER) android.util.Log.i("BuscaLatencia", "UI," + dados);
                    }
                }
            }
            ui(i, () -> {
                Object indice = campo(campo(inicio, "catalogo"), "busca");
                Method buscar = indice.getClass().getDeclaredMethod("buscar", String.class);
                buscar.setAccessible(true);
                for (int rodada = 0; rodada < AQUECER + REPETIR; rodada++) {
                    for (int t = 0; t < MODOS.length; t++) {
                        int tipo = (rodada + t) % MODOS.length;
                        Caso c = caso(rodada, tipo);
                        long comeco = agora();
                        long cpuInicio = android.os.Debug.threadCpuTimeNanos();
                        Object resultado = buscar.invoke(indice, c.consulta);
                        long cpu = android.os.Debug.threadCpuTimeNanos() - cpuInicio;
                        long tempo = agora() - comeco;
                        exigir(cpuInicio > 0 && cpu >= 0, "Relógio de CPU indisponível");
                        int n = ((java.util.List<?>) campo(resultado, "itens")).size();
                        exigir(n == (tipo == 4 ? 0 : 1) &&
                                (Boolean) campo(resultado, "aproximado") == c.typo, "Cálculo divergente: " + c.consulta);
                        if (rodada >= AQUECER) android.util.Log.i("BuscaLatencia", "CPU," + c.modo + "," + c.numero + "," + tempo + "," + cpu);
                    }
                }
            });
            status.putString("fixture", "BUSCA_LATENCIA_OK");
            status.putInt("catalogo_total", inscritos[0]);
        } finally {
            ui(i, inicio::finish);
        }
    }
}
