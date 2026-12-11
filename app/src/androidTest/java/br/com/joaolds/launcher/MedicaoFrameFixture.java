package br.com.joaolds.launcher;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Marco de quadro do APK de teste; não adiciona logs ou trabalho ao APK normal. */
@android.annotation.TargetApi(29)
final class MedicaoFrameFixture implements ViewTreeObserver.OnPreDrawListener {
    private final Inicio inicio;
    private final ListView lista;
    private final Object fila;
    private final long origemNs;
    private final CountDownLatch concluiu = new CountDownLatch(1);
    private Map<Object, Item> coorte;
    private volatile String quadroPendente = "sem linhas iniciais";
    private long nomesUs;
    private long iconesUs;
    private boolean fimRegistrado;

    private static final class Item {
        final ImageView imagem;
        final Object associacao;
        Item(ImageView imagem) {
            this.imagem = imagem;
            associacao = imagem.getTag();
        }
    }

    private static Object campo(Object alvo, String nome) {
        try {
            Field field = alvo.getClass().getDeclaredField(nome);
            field.setAccessible(true);
            return field.get(alvo);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError("Fixture de quadro desatualizada: " + nome, erro);
        }
    }

    MedicaoFrameFixture(Inicio inicio, long origemNs) {
        this.inicio = inicio;
        this.origemNs = origemNs;
        lista = (ListView) campo(inicio, "lista");
        fila = campo(inicio, "filaIcones");
        lista.getViewTreeObserver().addOnPreDrawListener(this);
    }

    private long micros() { return (SystemClock.elapsedRealtimeNanos() - origemNs) / 1000L; }

    private boolean appVisivel(ImageView imagem) {
        Rect visivel = new Rect();
        return imagem.isShown() && imagem.getGlobalVisibleRect(visivel)
                && visivel.height() >= imagem.getHeight() && visivel.width() >= imagem.getWidth();
    }

    private Map<Object, Item> itensVisiveis() {
        Map<Object, Item> itens = new LinkedHashMap<>();
        for (int i = 0; i < lista.getChildCount(); i++) {
            int posicao = lista.getFirstVisiblePosition() + i;
            if (!lista.getAdapter().isEnabled(posicao)) continue;
            View linha = lista.getChildAt(i);
            if (!(linha instanceof LinearLayout)) continue;
            View filho = ((LinearLayout) linha).getChildAt(0);
            if (!(filho instanceof ImageView)) continue;
            ImageView imagem = (ImageView) filho;
            if (imagem.getTag() == null || !appVisivel(imagem)) continue;
            Item item = new Item(imagem);
            Object vinculo = campo(item.associacao, "vinculo");
            itens.put(campo(vinculo, "chave"), item);
        }
        return itens;
    }

    private boolean finalizarComIcones(Map<Object, Item> visiveis) {
        long geracaoFila = (Long) campo(fila, "geracao");
        int faltam = 0;
        for (Object chave : coorte.keySet()) {
            Item item = visiveis.get(chave);
            if (item == null) {
                faltam++;
                continue;
            }
            Object vinculo = campo(item.associacao, "vinculo");
            Object entrada = campo(vinculo, "exibido");
            if ((Long) campo(vinculo, "geracao") != geracaoFila
                    || entrada == null || campo(entrada, "valor") == null
                    || item.imagem.getDrawable() == null) faltam++;
        }
        quadroPendente = "coorte=" + coorte.size() + ", visíveis=" + visiveis.size() + ", pendentes=" + faltam;
        return faltam == 0;
    }

    @Override
    public boolean onPreDraw() {
        if (fimRegistrado || !lista.isHardwareAccelerated()
                || (Boolean) campo(inicio, "carregando") || lista.getAdapter() == null) return true;
        ViewTreeObserver obs = lista.getViewTreeObserver();
        Map<Object, Item> visiveis = itensVisiveis();
        boolean primeiro = coorte == null;
        if (primeiro) {
            if (visiveis.isEmpty()) return true;
            coorte = visiveis;
        }
        boolean completo = finalizarComIcones(visiveis);
        if (completo) fimRegistrado = true;
        if (primeiro || completo) obs.registerFrameCommitCallback(() -> {
            long marca = micros();
            if (primeiro) nomesUs = marca;
            if (completo) {
                iconesUs = marca;
                concluiu.countDown();
            }
        });
        return true;
    }

    static void verificar(WallpaperFixture instrumento, Bundle status) throws InterruptedException {
        if (Build.VERSION.SDK_INT < 29) throw new AssertionError("O marco requer renderização API 29+");
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName("br.com.joaolds.launcher", "br.com.joaolds.launcher.Inicio")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Inicio inicio = (Inicio) instrumento.startActivitySync(intent);
        MedicaoFrameFixture coleta = instrumento.medicaoEmTeste();
        if (coleta == null) throw new AssertionError("A Activity iniciou sem observador de quadro");
        try {
            if (!coleta.concluiu.await(15, TimeUnit.SECONDS)) {
                throw new AssertionError("Sem frame final de nomes/ícones em 15 s: " + coleta.quadroPendente);
            }
            if (!(0 < coleta.nomesUs && coleta.nomesUs <= coleta.iconesUs)) {
                throw new AssertionError("Marcos de frame ausentes ou fora de ordem");
            }
            status.putLong("nomes_us", coleta.nomesUs);
            status.putLong("icones_us", coleta.iconesUs);
            status.putInt("linhas", coleta.coorte.size());
        } finally {
            instrumento.runOnMainSync(() -> {
                ViewTreeObserver obs = coleta.lista.getViewTreeObserver();
                if (obs.isAlive()) obs.removeOnPreDrawListener(coleta);
                inicio.finish();
            });
        }
    }
}
