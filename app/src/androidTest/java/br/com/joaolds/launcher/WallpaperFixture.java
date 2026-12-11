package br.com.joaolds.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;

/** Usado somente no APK de teste instalado no AVD descartável. */
public final class WallpaperFixture extends Instrumentation {
    @Override
    public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }

    @Override
    public void onStart() {
        final Bundle status = new Bundle();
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
