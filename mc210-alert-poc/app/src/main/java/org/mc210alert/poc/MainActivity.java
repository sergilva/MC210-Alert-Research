package org.mc210alert.poc;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 2101;
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private EditText emailInput;
    private EditText passwordInput;
    private EditText mfaInput;
    private TextView statusView;
    private Button loginButton;
    private Button mfaButton;
    private Button storedSessionButton;
    private TPLinkCloudAuth pendingMfaClient;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.10.0");
        heading.setTextSize(23);
        heading.setPadding(0, 0, 0, 18);
        root.addView(heading);

        TextView explanation = new TextView(this);
        explanation.setText(
                "EXPERIÊNCIA DE COMPATIBILIDADE CLOUD\n\n"
                + "Esta versão testa a hipótese de reutilização do mecanismo de autenticação cloud "
                + "TP-Link/Tapo pela MERCUSYS. Permite introduzir as credenciais da tua própria conta, "
                + "resolver MFA por correio electrónico e consultar a lista de dispositivos devolvida "
                + "pela cloud. A sessão, se obtida, é cifrada com uma chave do Android Keystore.\n\n"
                + "IMPORTANTE: esta versão ainda NÃO descarrega gravações da microSD. O teste só é "
                + "positivo se a conta autenticar e a cloud devolver a MC210. Não introduzas aqui "
                + "qualquer palavra-passe diferente da tua conta MERCUSYS/TP-Link.\n\n"
                + "As notificações da versão funcional anterior continuam disponíveis através do "
                + "serviço de acesso às notificações."
        );
        root.addView(explanation);

        TextView accountLabel = new TextView(this);
        accountLabel.setText("Conta MERCUSYS / TP-Link");
        accountLabel.setPadding(0, 24, 0, 4);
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
        loginButton.setText("Testar login cloud");
        loginButton.setOnClickListener(v -> startLogin());
        root.addView(loginButton);

        mfaInput = new EditText(this);
        mfaInput.setSingleLine(true);
        mfaInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        mfaInput.setHint("Código MFA recebido por correio electrónico");
        mfaInput.setVisibility(android.view.View.GONE);
        root.addView(mfaInput);

        mfaButton = new Button(this);
        mfaButton.setText("Validar código MFA");
        mfaButton.setVisibility(android.view.View.GONE);
        mfaButton.setOnClickListener(v -> completeMfa());
        root.addView(mfaButton);

        storedSessionButton = new Button(this);
        storedSessionButton.setText("Testar sessão cifrada / procurar MC210");
        storedSessionButton.setOnClickListener(v -> testStoredSession());
        root.addView(storedSessionButton);

        Button clearButton = new Button(this);
        clearButton.setText("Terminar sessão e apagar token guardado");
        clearButton.setOnClickListener(v -> clearSession());
        root.addView(clearButton);

        Button notificationsButton = new Button(this);
        notificationsButton.setText("Abrir definições de acesso às notificações");
        notificationsButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(notificationsButton);

        statusView = new TextView(this);
        statusView.setTextSize(15);
        statusView.setPadding(0, 24, 0, 16);
        root.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refreshSessionStatus();
        requestNotificationPermission();
    }

    private void startLogin() {
        String email = emailInput.getText().toString().trim();
        char[] passwordChars = passwordInput.getText().toString().toCharArray();
        passwordInput.setText("");
        String password = new String(passwordChars);
        Arrays.fill(passwordChars, (char) 0);

        setBusy(true, "A autenticar na cloud TP-Link…");
        network.execute(() -> {
            try {
                TPLinkCloudAuth client = new TPLinkCloudAuth(getApplicationContext());
                TPLinkCloudAuth.LoginAttempt attempt = client.login(email, password);
                if (attempt.mfaRequired) {
                    client.requestEmailMfaCode();
                    pendingMfaClient = client;
                    runOnUiThread(() -> {
                        setBusy(false, "A cloud pediu autenticação multifactor. Foi solicitado um código "
                                + "por correio electrónico. Introduz esse código.");
                        mfaInput.setVisibility(android.view.View.VISIBLE);
                        mfaButton.setVisibility(android.view.View.VISIBLE);
                    });
                } else {
                    saveAndDiscover(client);
                }
            } catch (Exception e) {
                showFailure("Falha no login cloud: " + safeError(e));
            } finally {
                passwordInput.post(() -> passwordInput.setText(""));
            }
        });
    }

    private void completeMfa() {
        TPLinkCloudAuth client = pendingMfaClient;
        if (client == null) {
            setStatus("Não existe um pedido MFA pendente. Inicia novamente o login.");
            return;
        }
        String code = mfaInput.getText().toString().trim();
        mfaInput.setText("");
        setBusy(true, "A validar o código MFA…");
        network.execute(() -> {
            try {
                client.completeEmailMfa(code);
                pendingMfaClient = null;
                runOnUiThread(() -> {
                    mfaInput.setVisibility(android.view.View.GONE);
                    mfaButton.setVisibility(android.view.View.GONE);
                });
                saveAndDiscover(client);
            } catch (Exception e) {
                showFailure("Falha na validação MFA: " + safeError(e));
            }
        });
    }

    private void saveAndDiscover(TPLinkCloudAuth client) {
        try {
            TPLinkSessionStore.save(getApplicationContext(), client.sessionForStorage());
            List<TPLinkCloudAuth.CloudDevice> devices = client.listDevices();
            runOnUiThread(() -> {
                setBusy(false, formatDeviceResult(devices));
                refreshSessionStatus();
            });
        } catch (Exception e) {
            showFailure("A sessão foi obtida, mas a consulta de dispositivos falhou: " + safeError(e));
        }
    }

    private void testStoredSession() {
        setBusy(true, "A abrir a sessão cifrada e a consultar a cloud…");
        network.execute(() -> {
            try {
                org.json.JSONObject stored = TPLinkSessionStore.load(getApplicationContext());
                if (stored == null) {
                    runOnUiThread(() -> setBusy(false, "Ainda não existe uma sessão guardada."));
                    return;
                }
                TPLinkCloudAuth client = TPLinkCloudAuth.fromStoredSession(
                        getApplicationContext(), stored);
                List<TPLinkCloudAuth.CloudDevice> devices = client.listDevices();
                runOnUiThread(() -> {
                    setBusy(false, formatDeviceResult(devices));
                    refreshSessionStatus();
                });
            } catch (Exception e) {
                showFailure("Não foi possível reutilizar a sessão guardada: " + safeError(e));
            }
        });
    }

    private void clearSession() {
        TPLinkSessionStore.clear(getApplicationContext());
        pendingMfaClient = null;
        mfaInput.setText("");
        mfaInput.setVisibility(android.view.View.GONE);
        mfaButton.setVisibility(android.view.View.GONE);
        refreshSessionStatus();
        setStatus("Sessão cifrada e chave local eliminadas.");
    }

    private String formatDeviceResult(List<TPLinkCloudAuth.CloudDevice> devices) {
        StringBuilder text = new StringBuilder();
        text.append("Consulta cloud concluída. Dispositivos devolvidos: ")
                .append(devices.size()).append(".\n\n");
        boolean found = false;
        for (TPLinkCloudAuth.CloudDevice device : devices) {
            text.append("• ").append(device.displayLine()).append("\n");
            if (device.isMc210()) found = true;
        }
        if (found) {
            text.append("\nRESULTADO POSITIVO: a cloud devolveu um dispositivo identificado como MC210.");
        } else {
            text.append("\nA MC210 não foi identificada nesta listagem. Isto não prova, por si só, "
                    + "que a assinatura falhou; pode haver separação de catálogo, região ou serviço.");
        }
        text.append("\n\nEste teste não iniciou qualquer download de vídeo.");
        return text.toString();
    }

    private void setBusy(boolean busy, String message) {
        runOnUiThread(() -> {
            loginButton.setEnabled(!busy);
            storedSessionButton.setEnabled(!busy);
            mfaButton.setEnabled(!busy);
            statusView.setText(message);
        });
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

    private void refreshSessionStatus() {
        storedSessionButton.setEnabled(TPLinkSessionStore.hasStoredSession(this));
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
        }
    }

    private static String safeError(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return error.getClass().getSimpleName();
        message = message.replaceAll("[\\r\\n\\t]", " ").trim();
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
