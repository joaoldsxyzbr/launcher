package br.com.joaolds.launcher;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.lang.reflect.Field;

/** Exercita os eventos reais da Activity, sem relógio/limites de latência no AVD. */
final class IndiceFixture {
    private static <T> T campo(Inicio inicio, String nome, Class<T> tipo) {
        try {
            Field campo = Inicio.class.getDeclaredField(nome);
            campo.setAccessible(true);
            return tipo.cast(campo.get(inicio));
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError("Fixture desatualizada: " + nome, erro);
        }
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
    }

    private static float[] centro(LinearLayout indice, String letra) {
        for (int i = 0; i < indice.getChildCount(); i++) {
            TextView celula = (TextView) indice.getChildAt(i);
            if (!letra.contentEquals(celula.getText())) continue;
            int[] xy = new int[2];
            celula.getLocationInWindow(xy);
            return new float[] {xy[0] + celula.getWidth() / 2f, xy[1] + celula.getHeight() / 2f};
        }
        throw new AssertionError("Falta a letra " + letra);
    }

    private static void tocar(Inicio inicio, long desde, int acao, float[] xy) {
        MotionEvent e = MotionEvent.obtain(desde, SystemClock.uptimeMillis(), acao, xy[0], xy[1], 0);
        try { exigir(inicio.dispatchTouchEvent(e), "Evento não consumido: " + acao); }
        finally { e.recycle(); }
    }

    private static void segundoDedo(Inicio inicio, long desde, float[] xy) {
        MotionEvent.PointerProperties[] props = {new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()};
        MotionEvent.PointerCoords[] pontos = {new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()};
        for (int i = 0; i < 2; i++) {
            props[i].id = i;
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            pontos[i].x = xy[0] - i;
            pontos[i].y = xy[1] + i;
            pontos[i].pressure = pontos[i].size = 1;
        }
        MotionEvent e = MotionEvent.obtain(desde, SystemClock.uptimeMillis(),
                MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                2, props, pontos, 0, 0, 1, 1, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0);
        try { exigir(inicio.dispatchTouchEvent(e), "Segundo dedo não consumido"); }
        finally { e.recycle(); }
    }

    private static void verificarLista(Inicio inicio, String letra) {
        exigir("APPS".equals(campo(inicio, "tela", Object.class).toString()), "Lista não está em APPS");
        exigir(inicio.hasWindowFocus(), "Activity perdeu foco");
        ListView lista = campo(inicio, "lista", ListView.class);
        View primeiro = lista.getChildAt(0);
        exigir(primeiro instanceof TextView && letra.contentEquals(((TextView) primeiro).getText()),
                "Primeiro cabeçalho real não é " + letra
                + ": modoToque=" + lista.isInTouchMode() + " primeiraPosicao=" + lista.getFirstVisiblePosition()
                + " primeiraClasse=" + (primeiro == null ? "nula" : primeiro.getClass().getSimpleName())
                + " primeiroTexto=" + (primeiro instanceof TextView ? ((TextView) primeiro).getText() : "linha sem cabeçalho"));
        exigir(lista.getAdapter().isEnabled(lista.getFirstVisiblePosition() + 1),
                "Linha após o cabeçalho não interativa");
    }

    private static void emUI(Instrumentation instrumento, Runnable executar) {
        java.util.concurrent.atomic.AtomicReference<Throwable> erro = new java.util.concurrent.atomic.AtomicReference<>();
        instrumento.runOnMainSync(() -> {
            try { executar.run(); } catch (Throwable causa) { erro.set(causa); }
        });
        if (erro.get() != null) throw new AssertionError("Falha na UI", erro.get());
    }

    private static String estado(Inicio inicio) {
        LinearLayout indice = campo(inicio, "indice", LinearLayout.class);
        ListView lista = campo(inicio, "lista", ListView.class);
        Intent consulta = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        long sint = inicio.getPackageManager().queryIntentActivities(consulta, 0).stream()
                .filter(r -> "br.com.joaolds.launcherfixture".equals(r.activityInfo.packageName)).count();
        return "focus=" + inicio.hasWindowFocus() + " altura=" + indice.getHeight()
                + " letras=" + campo(inicio, "letrasIndice", Object.class)
                + " atividade=" + campo(inicio, "tela", Object.class)
                + " carregando=" + campo(inicio, "carregando", Object.class)
                + " modoToque=" + lista.isInTouchMode() + " adapter=" + lista.getCount() + " sintVisiveisAoApp=" + sint;
    }

    private static void aguardar(Instrumentation instrumento, Inicio inicio,
                                 String etapa, java.util.function.BooleanSupplier condicao) {
        long limite = SystemClock.uptimeMillis() + 12000;
        java.util.concurrent.atomic.AtomicBoolean pronta = new java.util.concurrent.atomic.AtomicBoolean();
        do {
            instrumento.waitForIdleSync();
            emUI(instrumento, () -> pronta.set(condicao.getAsBoolean()));
            if (pronta.get()) return;
            SystemClock.sleep(40);
        } while (SystemClock.uptimeMillis() < limite);
        java.util.concurrent.atomic.AtomicReference<String> detalhes = new java.util.concurrent.atomic.AtomicReference<>();
        emUI(instrumento, () -> detalhes.set(estado(inicio)));
        throw new AssertionError("Condição não apareceu no AVD (" + etapa + "): " + detalhes.get());
    }

    private static void verificarSelecaoTeclado(Instrumentation instrumento, Inicio inicio) {
        instrumento.setInTouchMode(false);
        ListView lista = campo(inicio, "lista", ListView.class);
        aguardar(instrumento, inicio, "modo teclado", () -> inicio.hasWindowFocus() && !lista.isInTouchMode());
        emUI(instrumento, () -> {
            LinearLayout indice = campo(inicio, "indice", LinearLayout.class);
            float[] d = centro(indice, "D");
            long desde = SystemClock.uptimeMillis();
            tocar(inicio, desde, MotionEvent.ACTION_DOWN, d);
            tocar(inicio, desde, MotionEvent.ACTION_UP, d);
        });
        aguardar(instrumento, inicio, "índice em modo teclado", () ->
                campo(inicio, "letraAposLayout", Object.class) == null &&
                lista.getFirstVisiblePosition() > 0 && !lista.isLayoutRequested());
        java.util.concurrent.atomic.AtomicInteger alvo = new java.util.concurrent.atomic.AtomicInteger(-1);
        emUI(instrumento, () -> {
            exigir(lista.requestFocus(), "A lista não recebeu foco no modo teclado");
            int posicao = lista.getFirstVisiblePosition() + 3;
            while (posicao < lista.getCount() && !lista.getAdapter().isEnabled(posicao)) posicao++;
            exigir(posicao < lista.getCount(), "Não achou uma linha selecionável após o topo");
            alvo.set(posicao);
            lista.setSelectionFromTop(posicao, lista.getHeight() / 3);
        });
        aguardar(instrumento, inicio, "seleção de app abaixo do topo", () ->
                lista.getSelectedItemPosition() == alvo.get() && lista.getSelectedView() != null
                        && lista.getFirstVisiblePosition() < alvo.get() && !lista.isLayoutRequested());
        emUI(instrumento, () -> {
            Object catalogo = campo(inicio, "catalogo", Object.class);
            try {
                java.lang.reflect.Method publicar = Inicio.class.getDeclaredMethod("publicarCatalogo", catalogo.getClass());
                publicar.setAccessible(true);
                publicar.invoke(inicio, catalogo);
            } catch (ReflectiveOperationException erro) {
                throw new AssertionError("Não foi possível publicar o snapshot no teste de seleção", erro);
            }
        });
        aguardar(instrumento, inicio, "seleção preservada no snapshot", () ->
                lista.getSelectedItemPosition() == alvo.get() && lista.getSelectedView() != null
                        && lista.getFirstVisiblePosition() < alvo.get() && !lista.isLayoutRequested());
        instrumento.setInTouchMode(true);
    }

    static void verificar(WallpaperFixture instrumento, boolean modoToque) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName("br.com.joaolds.launcher", "br.com.joaolds.launcher.Inicio")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // singleTask pode já existir como HOME. startActivitySync espera uma
        // Activity nova e pode bloquear se o sistema só entregar onNewIntent.
        instrumento.getTargetContext().startActivity(intent);
        long prazoInicio = SystemClock.uptimeMillis() + 12000;
        while (instrumento.inicioEmTeste() == null && SystemClock.uptimeMillis() < prazoInicio) {
            SystemClock.sleep(40);
        }
        Inicio inicio = instrumento.inicioEmTeste();
        exigir(inicio != null, "Activity Inicio não retomou a execução em 12 s");
        try {
            for (String caso : new String[] {"toque", "rapido", "dois_dedos", "cancelado"}) {
                // dispatchTouchEvent local não atualiza o modo global do WindowManager.
                instrumento.setInTouchMode(modoToque);
                aguardar(instrumento, inicio, caso + " / pré-gesto modoToque=" + modoToque, () -> {
                    LinearLayout indice = campo(inicio, "indice", LinearLayout.class);
                    return inicio.hasWindowFocus() && indice.getHeight() > 0
                            && campo(inicio, "lista", ListView.class).isInTouchMode() == modoToque
                            && ((java.util.List<?>) campo(inicio, "letrasIndice", java.util.List.class)).containsAll(java.util.Arrays.asList("D", "F"));
                });
                emUI(instrumento, () -> {
                    LinearLayout indice = campo(inicio, "indice", LinearLayout.class);
                    TextView bolha = campo(inicio, "letraAmpliada", TextView.class);
                    float[] d = centro(indice, "D"), f = centro(indice, "F");
                    long desde = SystemClock.uptimeMillis();
                    tocar(inicio, desde, MotionEvent.ACTION_DOWN, d);
                    exigir(bolha.getVisibility() == View.VISIBLE && "D".contentEquals(bolha.getText()), "Bolha D ausente");
                    if (caso.equals("rapido")) {
                        // DOWN e MOVE na mesma passagem da UI: o ListView ainda não relayoutou.
                        tocar(inicio, desde, MotionEvent.ACTION_MOVE, f);
                        exigir("F".contentEquals(bolha.getText()), "Bolha F ausente após D → F");
                        tocar(inicio, desde, MotionEvent.ACTION_UP, f);
                    } else if (caso.equals("dois_dedos")) {
                        segundoDedo(inicio, desde, f);
                        exigir(bolha.getVisibility() != View.VISIBLE, "Segundo dedo deixou a bolha ativa");
                        tocar(inicio, desde, MotionEvent.ACTION_MOVE, f);
                        tocar(inicio, desde, MotionEvent.ACTION_UP, f);
                    } else if (caso.equals("cancelado")) {
                        tocar(inicio, desde, MotionEvent.ACTION_CANCEL, d);
                    } else {
                        tocar(inicio, desde, MotionEvent.ACTION_UP, d);
                    }
                    exigir(bolha.getVisibility() != View.VISIBLE, "Bolha sobrevivente ao fim do gesto: " + caso);
                });
                aguardar(instrumento, inicio, caso + " / pós-layout", () -> campo(inicio, "letraAposLayout", Object.class) == null
                        && !campo(inicio, "lista", ListView.class).isLayoutRequested());
                emUI(instrumento, () -> verificarLista(inicio, caso.equals("rapido") ? "F" : "D"));
                emUI(instrumento, inicio::onBackPressed);
            }
            if (modoToque) verificarSelecaoTeclado(instrumento, inicio);
        } finally {
            emUI(instrumento, inicio::finish);
        }
    }
}
