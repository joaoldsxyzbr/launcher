package br.com.joaolds.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.UUID;

/** Preflight do Android real, sem instalar versão, liberar fonte ou depender da rede. */
final class InstaladorFixture {
    private InstaladorFixture() {}

    @SuppressWarnings("deprecation")
    static void verificar(Context alvo) throws Exception {
        PackageManager pm = alvo.getPackageManager();
        String id = alvo.getPackageName();
        String autoridade = id + ".atualizacao";
        String mime = "application/vnd.android.package-archive";
        File pasta = new File(alvo.getCacheDir(), "atualizacoes");
        if (!pasta.isDirectory() && !pasta.mkdirs()) throw new IllegalStateException("cache");
        File apk = new File(pasta, UUID.randomUUID() + ".apk");
        try {
            Files.copy(new File(alvo.getApplicationInfo().sourceDir).toPath(), apk.toPath());
            int flags = PackageManager.GET_SIGNING_CERTIFICATES;
            PackageInfo instalado = pm.getPackageInfo(id, flags);
            PackageInfo arquivo = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (arquivo == null || !id.equals(arquivo.packageName)
                || arquivo.getLongVersionCode() != instalado.getLongVersionCode()
                || arquivo.signingInfo == null || instalado.signingInfo == null
                || arquivo.signingInfo.getApkContentsSigners().length == 0
                || !Arrays.equals(arquivo.signingInfo.getApkContentsSigners(), instalado.signingInfo.getApkContentsSigners())) {
                throw new IllegalStateException("o Android não leu o ID, a versão e a assinatura do APK");
            }
            Uri uri = new Uri.Builder().scheme("content").authority(autoridade).appendPath(apk.getName()).build();
            Uri fora = new Uri.Builder().scheme("content").authority(autoridade).appendPath("../base.apk").build();
            try (ParcelFileDescriptor descritor = alvo.getContentResolver().openFileDescriptor(uri, "r")) {
                if (descritor == null || descritor.getStatSize() != apk.length()) {
                    throw new IllegalStateException("o provedor não devolveu o APK");
                }
            }
            exigirNegado(alvo, uri, "rw");
            exigirNegado(alvo, fora, "r");
            Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (pm.resolveActivity(intent, PackageManager.MATCH_SYSTEM_ONLY | PackageManager.MATCH_DEFAULT_ONLY) == null) {
                throw new IllegalStateException("nenhum instalador do sistema resolveu o intent");
            }
        } finally {
            apk.delete();
        }
    }

    private static void exigirNegado(Context c, Uri uri, String modo) throws Exception {
        try (ParcelFileDescriptor ignorado = c.getContentResolver().openFileDescriptor(uri, modo)) {
            throw new IllegalStateException("o provedor aceitou uma operação proibida");
        } catch (FileNotFoundException | SecurityException esperado) {
            // Não permite escrita ou caminhos fora dos APKs validados.
        }
    }
}
