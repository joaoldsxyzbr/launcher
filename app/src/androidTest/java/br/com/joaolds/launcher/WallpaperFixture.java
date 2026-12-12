package br.com.joaolds.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;

/** Usado somente no APK de teste instalado no AVD descartável. */
public final class WallpaperFixture extends Instrumentation {
    private volatile boolean testarIndice;
    private volatile Inicio inicioEmTeste;
    private boolean testarAtualizacao;
    private boolean modoToque = true;
    private boolean testarMedicao;
    private boolean medirBusca;
    private boolean somenteCpu;
    private long origemNs;
    private volatile MedicaoFrameFixture medicaoEmTeste;

    MedicaoFrameFixture medicaoEmTeste() { return medicaoEmTeste; }

    @Override
    public void callActivityOnCreate(Activity activity, Bundle estado) {
        if (testarMedicao && activity instanceof Inicio) origemNs = SystemClock.elapsedRealtimeNanos();
        super.callActivityOnCreate(activity, estado);
    }

    Inicio inicioEmTeste() {
        return inicioEmTeste;
    }

    @Override
    public void callActivityOnResume(Activity activity) {
        super.callActivityOnResume(activity);
        if (testarMedicao && activity instanceof Inicio) {
            medicaoEmTeste = new MedicaoFrameFixture((Inicio) activity, origemNs);
        }
        if (testarIndice && activity instanceof Inicio) {
            inicioEmTeste = (Inicio) activity;
        }
    }

    @Override
    public void onCreate(Bundle args) {
        super.onCreate(args);
        somenteCpu = args != null && "latencia_busca_cpu".equals(args.getString("fixture"));
        medirBusca = somenteCpu || (args != null && "latencia_busca".equals(args.getString("fixture")));
        testarMedicao = args != null && "medir".equals(args.getString("fixture"));
        testarIndice = args != null && "indice".equals(args.getString("fixture"));
        testarAtualizacao = args != null && "1".equals(args.getString("atualizacao"));
        modoToque = args == null || !"false".equals(args.getString("modo_toque"));
        start();
    }

    @Override
    public void onStart() {
        final Bundle status = new Bundle();
        if (medirBusca) {
            try {
                BuscaLatenciaFixture.verificar(this, status, somenteCpu);
                finish(Activity.RESULT_OK, status);
            } catch (AssertionError | Exception erro) {
                status.putString("erro", android.util.Log.getStackTraceString(erro));
                finish(Activity.RESULT_CANCELED, status);
            }
            return;
        }
        if (testarMedicao) {
            try {
                MedicaoFrameFixture.verificar(this, status);
                finish(Activity.RESULT_OK, status);
            } catch (AssertionError | Exception erro) {
                status.putString("erro", android.util.Log.getStackTraceString(erro));
                finish(Activity.RESULT_CANCELED, status);
            }
            return;
        }
        if (testarIndice) {
            try {
                IndiceFixture.verificar(this, modoToque);
                status.putString("fixture", "INDICE_FIXTURE_OK");
                finish(Activity.RESULT_OK, status);
            } catch (AssertionError | RuntimeException erro) {
                status.putString("erro", android.util.Log.getStackTraceString(erro));
                finish(Activity.RESULT_CANCELED, status);
            }
            return;
        }
        if (testarAtualizacao) {
            try {
                InstaladorFixture.verificar(getTargetContext());
                status.putString("fixture", "INSTALADOR_FIXTURE_OK");
                finish(Activity.RESULT_OK, status);
            } catch (Exception erro) {
                status.putString("erro", erro.toString());
                finish(Activity.RESULT_CANCELED, status);
            }
            return;
        }
        final UiAutomation automation = getUiAutomation();
        final Bitmap imagem = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        imagem.eraseColor(Color.rgb(220, 155, 95));
        int result = Activity.RESULT_CANCELED;
        try {
            automation.adoptShellPermissionIdentity(Manifest.permission.SET_WALLPAPER);
            int id = WallpaperManager.getInstance(getTargetContext())
                    .setBitmap(imagem, null, false, WallpaperManager.FLAG_SYSTEM);
            if (id <= 0) throw new IllegalStateException("Sem ID de wallpaper: " + id);
            status.putString("fixture", "WALLPAPER_FIXTURE_OK");
            status.putInt("wallpaper_id", id);
            result = Activity.RESULT_OK;
        } catch (Exception erro) {
            status.putString("erro", erro.toString());
        } finally {
            automation.dropShellPermissionIdentity();
            imagem.recycle();
            finish(result, status);
        }
    }
}
