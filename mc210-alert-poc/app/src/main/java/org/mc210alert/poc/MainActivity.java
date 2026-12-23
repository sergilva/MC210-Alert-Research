package org.mc210alert.poc;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.Arrays;
import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 2111;
    private static final int REQUEST_MEDIA_VIDEO = 2112;

    private final ExecutorService network = Executors.newSingleThreadExecutor();

    private EditText emailInput;
    private EditText passwordInput;
    private TextView statusView;
    private TextView automationStatusView;
    private Button loginButton;
    private Button sessionButton;
    private Button devicesButton;
    private Button cloudVideoButton;
    private Button dnsButton;
    private Button runtimeButton;
    private Button clearButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        root.setPadding(padding, padding, padding, padding);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert " + getInstalledVersionName());
        heading.setTextSize(23);
        heading.setPadding(0, 0, 0, 16);
        root.addView(heading);

        TextView explanation = new TextView(this);
        explanation.setText(
                "AUTENTICAÇÃO CLOUD MERCUSYS\n\n"
                + "Esta versão substitui a experiência genérica Tapo pela configuração de produção "
                + "encontrada na aplicação MERCUSYS 2.4.931: gateway regional, identidade de aplicação, "
                + "assinatura e parâmetros de terminal.\n\n"
                + "O teste valida o login e a reutilização da sessão cifrada. Ainda não descarrega "
                + "gravações da MC210. A listagem de dispositivos e o transporte dos vídeos são "
                + "etapas técnicas separadas e não devem ser confundidas com o sucesso do login.\n\n"
                + "A palavra-passe só é usada durante o pedido de login e não fica guardada."
        );
        root.addView(explanation);

        TextView accountLabel = new TextView(this);
        accountLabel.setText("Conta MERCUSYS");
        accountLabel.setPadding(0, 20, 0, 4);
        root.addView(accountLabel);

        emailInput = new EditText(this);
        emailInput.setSingleLine(true);
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailInput.setHint("Endereço de correio electrónico");
        root.addView(emailInput);

        passwordInput = new EditText(this);
        passwordInput.setSingleLine(true);
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordInput.setHint("Palavra-passe da conta");
        root.addView(passwordInput);

        loginButton = new Button(this);
        loginButton.setText("Autenticar conta MERCUSYS");
        loginButton.setOnClickListener(v -> startLogin());
        root.addView(loginButton);

        sessionButton = new Button(this);
        sessionButton.setText("Validar sessão cifrada");
        sessionButton.setOnClickListener(v -> validateStoredSession());
        root.addView(sessionButton);

        devicesButton = new Button(this);
        devicesButton.setText("Diagnosticar catálogo MERCUSYS (3 consultas)");
        devicesButton.setOnClickListener(v -> listCloudCameras());
        root.addView(devicesButton);

        cloudVideoButton = new Button(this);
        cloudVideoButton.setText("Resolver serviço CloudVideo (só leitura)");
        cloudVideoButton.setOnClickListener(v -> resolveCloudVideoService());
        root.addView(cloudVideoButton);

        dnsButton = new Button(this);
        dnsButton.setText("Diagnosticar DNS CloudVideo (sem pedidos HTTP)");
        dnsButton.setOnClickListener(v -> diagnoseCloudVideoDns());
        root.addView(dnsButton);

        runtimeButton = new Button(this);
        runtimeButton.setText("Diagnosticar carregamento seguro do SDK MERCUSYS");
        runtimeButton.setOnClickListener(v -> diagnoseMercusysRuntime());
        root.addView(runtimeButton);

        Button accessibilityButton = new Button(this);
        accessibilityButton.setText("Ativar automatização de exportação (Acessibilidade)");
        accessibilityButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accessibilityButton);

        Button mediaPermissionButton = new Button(this);
        mediaPermissionButton.setText("Autorizar acesso aos vídeos exportados");
        mediaPermissionButton.setOnClickListener(v -> requestMediaVideoPermission());
        root.addView(mediaPermissionButton);

        automationStatusView = new TextView(this);
        automationStatusView.setPadding(0, 8, 0, 8);
        root.addView(automationStatusView);

        clearButton = new Button(this);
        clearButton.setText("Terminar sessão e apagar token local");
        clearButton.setOnClickListener(v -> clearSession());
        root.addView(clearButton);

        Button notificationsButton = new Button(this);
        notificationsButton.setText("Abrir definições de acesso às notificações");
        notificationsButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(notificationsButton);

        statusView = new TextView(this);
        statusView.setTextSize(15);
        statusView.setPadding(0, 20, 0, 12);
        root.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        refreshSessionStatus();
        refreshAutomationStatus();
        requestNotificationPermission();
    }

    private void startLogin() {
        String email = emailInput.getText().toString().trim();
        char[] passwordChars = passwordInput.getText().toString().toCharArray();
        passwordInput.setText("");
        if (email.isEmpty() || passwordChars.length == 0) {
            Arrays.fill(passwordChars, (char) 0);
            setStatus("Preenche o endereço de correio electrónico e a palavra-passe.");
            return;
        }
        String password = new String(passwordChars);
        Arrays.fill(passwordChars, (char) 0);

        setBusy(true, "A consultar a gateway MERCUSYS e a autenticar a conta…");
        network.execute(() -> {
            try {
                TPLinkCloudAuth client = new TPLinkCloudAuth(getApplicationContext());
                client.login(email, password);
                // Save only the authenticated token/session; never save the password.
                TPLinkSessionStore.save(getApplicationContext(), client.sessionForStorage());
                JSONObject account = client.verifyAccountSession();
                String displayName = account.optString("nickname",
                        account.optString("nickName", ""));
                String message = "AUTENTICAÇÃO MERCUSYS CONCLUÍDA.\n\n"
                        + "A conta foi autenticada e a sessão cifrada foi guardada no Android Keystore."
                        + (displayName.isEmpty() ? "" : "\nNome de conta: " + safeText(displayName))
                        + "\n\nA MC210 e a lista de dispositivos ainda não foram verificadas. "
                        + "Nenhuma gravação foi descarregada.";
                runOnUiThread(() -> {
                    setBusy(false, message);
                    refreshSessionStatus();
                });
            } catch (Exception e) {
                showFailure("Falha na autenticação MERCUSYS: " + safeError(e));
            } finally {
                // Best-effort clearing of the transient immutable copy is not possible in Java;
                // the editable field and the temporary char[] are cleared above.
            }
        });
    }

    private void validateStoredSession() {
        setBusy(true, "A abrir a sessão cifrada e a validar o token na cloud…");
        network.execute(() -> {
            try {
                JSONObject stored = TPLinkSessionStore.load(getApplicationContext());
                if (stored == null) {
                    runOnUiThread(() -> setBusy(false, "Ainda não existe uma sessão autenticada guardada."));
                    return;
                }
                TPLinkCloudAuth client = TPLinkCloudAuth.fromStoredSession(
                        getApplicationContext(), stored);
                JSONObject account = client.verifyAccountSession();
                String displayName = account.optString("nickname",
                        account.optString("nickName", ""));
                String message = "SESSÃO VÁLIDA.\n\n"
                        + "A cloud aceitou o token cifrado guardado."
                        + (displayName.isEmpty() ? "" : "\nNome de conta: " + safeText(displayName))
                        + "\n\nIsto ainda não confirma a presença da MC210 no catálogo cloud "
                        + "nem transfere clips da microSD.";
                runOnUiThread(() -> {
                    setBusy(false, message);
                    refreshSessionStatus();
                });
            } catch (Exception e) {
                showFailure("A sessão guardada não foi aceite: " + safeError(e));
            }
        });
    }

    private void listCloudCameras() {
        setBusy(true, "A testar o catálogo cloud sem filtro, família SDK e tipo real MER.IPCAMERA…");
        network.execute(() -> {
            try {
                JSONObject stored = TPLinkSessionStore.load(getApplicationContext());
                if (stored == null) {
                    runOnUiThread(() -> setBusy(false, "Ainda não existe uma sessão autenticada guardada."));
                    return;
                }
                TPLinkCloudAuth client = TPLinkCloudAuth.fromStoredSession(
                        getApplicationContext(), stored);
                JSONObject diagnostic = client.inspectMercusysDeviceCatalog();
                String output = "DIAGNÓSTICO DO CATÁLOGO CONCLUÍDO.\n"
                        + "São feitas três consultas: sem filtro, família SDK MER_CAMERA/MER_DOORBELL/MER_CHIME e tipo REST MER.IPCAMERA.\n"
                        + "Os identificadores internos e dados de autenticação são ocultados.\n\n"
                        + safeJsonForDisplay(diagnostic).toString(2)
                        + "\n\nEste teste não descarrega gravações.";
                runOnUiThread(() -> {
                    setBusy(false, output);
                    refreshSessionStatus();
                });
            } catch (Exception e) {
                showFailure("Falha no diagnóstico do catálogo MERCUSYS: " + safeError(e));
            }
        });
    }

    private void resolveCloudVideoService() {
        setBusy(true, "A resolver o serviço CloudVideo MERCUSYS sem alterar subscrições ou dados…");
        network.execute(() -> {
            try {
                JSONObject stored = TPLinkSessionStore.load(getApplicationContext());
                if (stored == null) {
                    runOnUiThread(() -> setBusy(false, "Ainda não existe uma sessão autenticada guardada."));
                    return;
                }
                TPLinkCloudAuth client = TPLinkCloudAuth.fromStoredSession(
                        getApplicationContext(), stored);
                JSONObject result = client.resolveCloudVideoService();
                String output = "RESOLUÇÃO DO SERVIÇO CLOUDVIDEO CONCLUÍDA.\\n\\n"
                        + safeJsonForDisplay(result).toString(2)
                        + "\\n\\nEste teste apenas resolve o URL de serviço. Não consulta gravações, produtos, trials ou subscrições.";
                runOnUiThread(() -> {
                    setBusy(false, output);
                    refreshSessionStatus();
                });
            } catch (Exception e) {
                showFailure("Falha na resolução CloudVideo: " + safeError(e));
            }
        });
    }

    private void diagnoseMercusysRuntime() {
        setBusy(true, "A verificar a assinatura oficial e a possibilidade de carregar classes MERCUSYS sem executar o SDK…");
        network.execute(() -> {
            String output = MercusysRuntimeProbe.inspect(getApplicationContext());
            runOnUiThread(() -> setBusy(false, output));
        });
    }

    private void diagnoseCloudVideoDns() {
        setBusy(true, "A testar a resolução DNS do Android para os hosts CloudVideo e um host MERCUSYS de controlo…");
        network.execute(() -> {
            try {
                JSONObject result = new JSONObject();
                ConnectivityManager manager = (ConnectivityManager)
                        getSystemService(CONNECTIVITY_SERVICE);
                Network active = manager == null ? null : manager.getActiveNetwork();
                result.put("activeNetworkPresent", active != null);
                org.json.JSONArray hosts = new org.json.JSONArray();
                addDnsProbe(hosts, "tapocare.app.nbu", active);
                addDnsProbe(hosts, "camera-storage.app.mercusys", active);
                addDnsProbe(hosts, "n-wap-gw.i.mercusyscloud.com", active);
                result.put("hosts", hosts);
                String output = "DIAGNÓSTICO DNS CONCLUÍDO (sem pedidos HTTP).\n\n"
                        + safeJsonForDisplay(result).toString(2)
                        + "\n\nA consulta compara o resolvedor DNS normal do Android com o resolvedor da rede activa. "
                        + "O host MERCUSYS é apenas um controlo de conectividade DNS; não é usado como substituto do bootstrap.";
                runOnUiThread(() -> setBusy(false, output));
            } catch (Exception e) {
                showFailure("Falha no diagnóstico DNS: " + safeError(e));
            }
        });
    }

    private static void addDnsProbe(org.json.JSONArray output, String host, Network active) {
        JSONObject item = new JSONObject();
        try {
            item.put("host", host);
            try {
                InetAddress[] addresses = InetAddress.getAllByName(host);
                item.put("systemDns", "resolved");
                item.put("systemAddressCount", addresses.length);
            } catch (Exception e) {
                item.put("systemDns", "failed");
                item.put("systemError", e.getClass().getSimpleName() + ": " + safeText(e.getMessage()));
            }
            if (active == null) {
                item.put("activeNetworkDns", "unavailable_no_active_network");
            } else {
                try {
                    InetAddress[] addresses = active.getAllByName(host);
                    item.put("activeNetworkDns", "resolved");
                    item.put("activeNetworkAddressCount", addresses.length);
                } catch (Exception e) {
                    item.put("activeNetworkDns", "failed");
                    item.put("activeNetworkError", e.getClass().getSimpleName() + ": " + safeText(e.getMessage()));
                }
            }
        } catch (Exception ignored) {
            try { item.put("diagnostic", "could_not_record_result"); } catch (Exception ignoredAgain) {}
        }
        output.put(item);
    }

    private static org.json.JSONObject safeJsonForDisplay(org.json.JSONObject source)
            throws org.json.JSONException {
        org.json.JSONObject clean = new org.json.JSONObject();
        java.util.Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            String lower = key.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("token") || lower.contains("password")
                    || lower.contains("secret") || lower.contains("authorization")
                    || lower.contains("signature") || lower.equals("deviceid")
                    || lower.equals("mac") || lower.equals("terminaluuid")
                    || lower.equals("cloudusername")) {
                clean.put(key, "[omitido]");
                continue;
            }
            Object value = source.opt(key);
            if (value instanceof org.json.JSONObject) {
                clean.put(key, safeJsonForDisplay((org.json.JSONObject) value));
            } else if (value instanceof org.json.JSONArray) {
                clean.put(key, safeArrayForDisplay((org.json.JSONArray) value));
            } else {
                clean.put(key, value);
            }
        }
        return clean;
    }

    private static org.json.JSONArray safeArrayForDisplay(org.json.JSONArray source)
            throws org.json.JSONException {
        org.json.JSONArray clean = new org.json.JSONArray();
        for (int i = 0; i < source.length(); i++) {
            Object value = source.opt(i);
            if (value instanceof org.json.JSONObject) {
                clean.put(safeJsonForDisplay((org.json.JSONObject) value));
            } else if (value instanceof org.json.JSONArray) {
                clean.put(safeArrayForDisplay((org.json.JSONArray) value));
            } else {
                clean.put(value);
            }
        }
        return clean;
    }

    private static String firstNonEmpty(JSONObject object, String... keys) {
        for (String key : keys) {
            String value = object.optString(key, "").trim();
            if (!value.isEmpty() && !"null".equalsIgnoreCase(value)) return value;
        }
        return "";
    }

    private void clearSession() {
        TPLinkSessionStore.clear(getApplicationContext());
        refreshSessionStatus();
        setStatus("Token cifrado e chave local apagados. As notificações MERCUSYS continuam independentes.");
    }

    private void setBusy(boolean busy, String message) {
        runOnUiThread(() -> {
            loginButton.setEnabled(!busy);
            sessionButton.setEnabled(!busy && TPLinkSessionStore.hasStoredSession(this));
            clearButton.setEnabled(!busy);
            devicesButton.setEnabled(!busy && TPLinkSessionStore.hasStoredSession(this));
            cloudVideoButton.setEnabled(!busy && TPLinkSessionStore.hasStoredSession(this));
            dnsButton.setEnabled(!busy && TPLinkSessionStore.hasStoredSession(this));
            if (runtimeButton != null) runtimeButton.setEnabled(!busy);
            statusView.setText(message);
        });
    }

    private void refreshSessionStatus() {
        boolean hasSession = TPLinkSessionStore.hasStoredSession(this);
        sessionButton.setEnabled(hasSession);
        clearButton.setEnabled(hasSession);
        devicesButton.setEnabled(hasSession);
        if (cloudVideoButton != null) cloudVideoButton.setEnabled(hasSession);
        if (dnsButton != null) dnsButton.setEnabled(hasSession);
        if (runtimeButton != null) runtimeButton.setEnabled(true);
        if (!hasSession && statusView != null && statusView.getText().length() == 0) {
            statusView.setText("Não existe sessão cloud guardada.");
        }
    }

    private void setStatus(String message) {
        statusView.setText(message);
    }

    private void showFailure(String message) {
        runOnUiThread(() -> {
            setBusy(false, message);
            refreshSessionStatus();
        });
    }

    private void requestMediaVideoPermission() {
        if (MercusysMediaImporter.hasPermission(this)) {
            Toast.makeText(this, "Acesso aos vídeos já autorizado.", Toast.LENGTH_SHORT).show();
            refreshAutomationStatus();
            return;
        }
        String permission = Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_VIDEO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        requestPermissions(new String[]{permission}, REQUEST_MEDIA_VIDEO);
    }

    private void refreshAutomationStatus() {
        if (automationStatusView == null) return;
        boolean serviceEnabled = MercusysDownloadAutomation.isServiceEnabled(this);
        boolean mediaPermission = MercusysMediaImporter.hasPermission(this);
        automationStatusView.setText(
                "Automatização de exportação: " + (serviceEnabled ? "ativada" : "desativada")
                + "\nAcesso aos vídeos: " + (mediaPermission ? "autorizado" : "por autorizar")
                + "\nA abertura automática aguarda 65 segundos para respeitar a política oficial de reprodução SD. "
                + "Só funciona enquanto o serviço de Acessibilidade estiver activado. "
                + "O Android pode impedir a abertura da MERCUSYS em segundo plano.");
    }

    @Override protected void onResume() {
        super.onResume();
        refreshAutomationStatus();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    @Override public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, granted
                    ? "Notificações da MC210 Alert autorizadas."
                    : "Sem autorização, os avisos próprios podem não ser apresentados.",
                    Toast.LENGTH_LONG).show();
        } else if (requestCode == REQUEST_MEDIA_VIDEO) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, granted
                    ? "Acesso aos vídeos exportados autorizado."
                    : "Sem acesso aos vídeos, a observação de novas exportações em DCIM/Halo fica suspensa.",
                    Toast.LENGTH_LONG).show();
            if (granted) MercusysMediaImporter.scanNow(this);
            refreshAutomationStatus();
        }
    }

    private String getInstalledVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "versão desconhecida";
        }
    }

    private static String safeText(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    private static String safeError(Exception error) {
        String message = safeText(error.getMessage());
        if (message.isEmpty()) return error.getClass().getSimpleName();
        if (message.matches("(?i).*(password|token|secret|authorization|signature).*")) {
            return "detalhe sensível omitido";
        }
        return message.length() > 200 ? message.substring(0, 200) : message;
    }

    @Override protected void onDestroy() {
        network.shutdownNow();
        super.onDestroy();
    }
}
