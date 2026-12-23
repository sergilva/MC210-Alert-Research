package org.mc210alert.poc;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Read-only diagnostic for safe loading of the installed official MERCUSYS classes.
 *
 * It verifies the package signer and exact app version, then asks Android for a
 * package context with CONTEXT_INCLUDE_CODE only. It never uses
 * CONTEXT_IGNORE_SECURITY, instantiates MERCUSYS classes, or invokes SDK methods.
 */
final class MercusysRuntimeProbe {
    private static final String PACKAGE = "com.mercusys.halo";
    private static final String EXPECTED_VERSION = "2.4.931";
    private static final String EXPECTED_SIGNER_SHA256 =
            "c00b965a21ce41df5ff062dde7783037209a0066723b3c357d260c4d255f1ed0";

    private MercusysRuntimeProbe() {}

    static String inspect(Context context) {
        StringBuilder out = new StringBuilder();
        out.append("DIAGNÓSTICO DO RUNTIME MERCUSYS\n\n");
        try {
            int packageFlags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo info = context.getPackageManager().getPackageInfo(PACKAGE, packageFlags);
            out.append("Pacote instalado: confirmado\n");
            out.append("Versão instalada: ").append(info.versionName).append('\n');
            if (!EXPECTED_VERSION.equals(info.versionName)) {
                out.append("Resultado: versão diferente da auditada; carregamento recusado.\n");
                return out.toString();
            }

            Signature[] signers;
            if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) {
                signers = info.signingInfo.getApkContentsSigners();
            } else {
                signers = info.signatures;
            }
            if (signers == null || signers.length != 1) {
                out.append("Resultado: número de certificados de assinatura inesperado; carregamento recusado.\n");
                return out.toString();
            }
            String signer = sha256(signers[0].toByteArray());
            if (!EXPECTED_SIGNER_SHA256.equals(signer)) {
                out.append("Resultado: assinatura diferente do APKM oficial auditado; carregamento recusado.\n");
                return out.toString();
            }
            out.append("Assinatura do APKM oficial: validada\n");

            int splitCount = info.applicationInfo == null
                    || info.applicationInfo.splitSourceDirs == null
                    ? 0 : info.applicationInfo.splitSourceDirs.length;
            out.append("Splits instalados além do base: ").append(splitCount).append('\n');

            // Deliberately omit CONTEXT_IGNORE_SECURITY. Android may refuse this
            // operation when loading code from a package with a different signer.
            Context mercusysContext = context.createPackageContext(
                    PACKAGE, Context.CONTEXT_INCLUDE_CODE);
            ClassLoader loader = mercusysContext.getClassLoader();
            out.append("Package context com código: criado\n");

            String[] targets = {
                    "com.tplink.libmediaapi.init.TPMediaKit",
                    "com.tplink.libmediaapi.init.apicallback.MediaCallBack",
                    "com.tplink.mercusys.component.core.lifecycle.AppContext",
                    "l90.d",
                    "l90.d$e$b",
                    "wn.s",
                    "pc1.g0"
            };
            List<Class<?>> loaded = new ArrayList<>();
            for (String name : targets) {
                try {
                    Class<?> type = Class.forName(name, false, loader);
                    loaded.add(type);
                    out.append("CLASSE OK: ").append(name).append('\n');
                    if ("com.tplink.libmediaapi.init.TPMediaKit".equals(name)) {
                        appendInitMethods(out, type);
                    }
                    if ("com.tplink.libmediaapi.init.apicallback.MediaCallBack".equals(name)) {
                        out.append("MediaCallBack métodos declarados: ")
                                .append(type.getDeclaredMethods().length).append('\n');
                    }
                } catch (ClassNotFoundException | LinkageError e) {
                    out.append("CLASSE INDISPONÍVEL: ").append(name)
                            .append(" (").append(e.getClass().getSimpleName()).append(")\n");
                }
            }
            out.append("\nClasses carregadas: ").append(loaded.size())
                    .append('/').append(targets.length).append('\n');
            out.append("IMPORTANTE: nenhuma classe foi instanciada e nenhum método MERCUSYS foi executado.\n");
            out.append("Este resultado não prova que o runtime ou o motor SD possa ser inicializado.");
        } catch (PackageManager.NameNotFoundException e) {
            out.append("Resultado: MERCUSYS não está instalada ou não é visível para esta app.\n");
        } catch (SecurityException e) {
            out.append("Resultado: Android recusou o carregamento seguro do código MERCUSYS (SecurityException).\n");
            out.append("Não foi tentado CONTEXT_IGNORE_SECURITY.");
        } catch (LinkageError e) {
            out.append("Resultado: falha de ligação de classes/dependências (")
                    .append(e.getClass().getSimpleName()).append(").");
        } catch (Exception e) {
            out.append("Resultado: diagnóstico falhou (")
                    .append(e.getClass().getSimpleName()).append(").");
        }
        return out.toString();
    }

    private static void appendInitMethods(StringBuilder out, Class<?> type) {
        try {
            Method[] methods = type.getDeclaredMethods();
            List<String> signatures = new ArrayList<>();
            for (Method method : methods) {
                if (!"initSDK".equals(method.getName())) continue;
                StringBuilder signature = new StringBuilder();
                signature.append(Modifier.toString(method.getModifiers()))
                        .append(" ").append(method.getName()).append("(");
                Class<?>[] params = method.getParameterTypes();
                for (int i = 0; i < params.length; i++) {
                    if (i > 0) signature.append(", ");
                    signature.append(params[i].getName());
                }
                signature.append(")");
                signatures.add(signature.toString());
            }
            Collections.sort(signatures);
            out.append("TPMediaKit.initSDK: ")
                    .append(signatures.isEmpty() ? "não encontrado por reflexão" : String.join(" | ", signatures))
                    .append('\n');
        } catch (LinkageError e) {
            out.append("TPMediaKit métodos: dependências não resolvidas (")
                    .append(e.getClass().getSimpleName()).append(")\n");
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) hex.append(String.format("%02x", value & 0xff));
        return hex.toString();
    }
}
