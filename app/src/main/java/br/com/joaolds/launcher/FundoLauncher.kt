package br.com.joaolds.launcher

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager

internal object FundoLauncher {
    // Android 14 é a primeira versão com API pública para impedir que o wallpaper receba toques.
    fun disponivel(): Boolean = Build.VERSION.SDK_INT >= 34

    fun aplicar(janela: Window, camada: View, fundo: Int, pediuPapel: Boolean) {
        val mostrar = pediuPapel && disponivel()
        val flag = WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER
        if (mostrar && Build.VERSION.SDK_INT >= 34) {
            janela.attributes = janela.attributes.apply { setWallpaperTouchEventsEnabled(false) }
            janela.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            janela.setFormat(PixelFormat.TRANSLUCENT)
            janela.addFlags(flag)
            // 86% do fundo padrão. Mesmo sobre branco mantém contraste AA com o texto secundário.
            camada.setBackgroundColor((fundo and 0x00FFFFFF) or (219 shl 24))
        } else {
            camada.setBackgroundColor(fundo)
            janela.clearFlags(flag)
            janela.setBackgroundDrawable(ColorDrawable(fundo))
            janela.setFormat(PixelFormat.UNKNOWN)
        }
    }
}
