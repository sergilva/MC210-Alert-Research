package org.mc210alert.poc;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 2101;
    private static final int REQUEST_MEDIA = 2102;
    private TextView automationStatus;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.8.0");
        heading.setTextSize(21);
        root.addView(heading);

        TextView note = new TextView(this);
        note.setText(
            "A MC210 Alert recebe as notificações de movimento e pessoa da MERCUSYS e preserva a acção original " +
            "que abre a gravação correspondente.\n\n" +
            "NOVO — quando o serviço de Acessibilidade está activado, a aplicação tenta abrir essa reprodução " +
            "e accionar o controlo de download do leitor oficial de eventos. O serviço está limitado pelo Android " +
            "à aplicação com.mercusys.halo; não lê notificações nem a interface de outras aplicações.\n\n" +
            "A automatização depende de o Android permitir a abertura da MERCUSYS em segundo plano e de o ecrã " +
            "estar desbloqueado para a interface poder ser accionada. Não contorna o bloqueio do telemóvel. " +
            "O Android pode impedir a abertura automática; nesse caso, o download não é iniciado.\n\n" +
            "Depois de a MERCUSYS exportar o MP4 para DCIM/Halo, a importação opcional copia-o para DCIM/MC210. " +
            "A MC210 Alert não recolhe palavras-passe, tokens nem chaves da MERCUSYS."
        );
        root.addView(note, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button settings = new Button(this);
        settings.setText("Abrir definições de acesso às notificações");
        settings.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(settings);

        Button automation = new Button(this);
        automation.setText("Activar automatização do download");
        automation.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(automation);

        automationStatus = new TextView(this);
        root.addView(automationStatus);

        Button media = new Button(this);
        media.setText("Autorizar importação de vídeos para DCIM/MC210");
        media.setOnClickListener(v -> requestMediaPermission());
        root.addView(media);

        TextView mediaNote = new TextView(this);
        mediaNote.setText(
            "A autorização permite observar vídeos exportados pela MERCUSYS para DCIM/Halo. " +
            "A cópia de cada vídeo é guardada em DCIM/MC210."
        );
        root.addView(mediaNote);

        TextView permissionStatus = new TextView(this);
        permissionStatus.setText(Build.VERSION.SDK_INT >= 33
            ? "Também é necessária autorização para apresentar as notificações próprias da MC210 Alert."
            : "As notificações próprias da MC210 Alert estão disponíveis nesta versão do Android.");
        root.addView(permissionStatus);

        Button recheck = new Button(this);
        recheck.setText("Verificar / pedir autorização de notificações");
        recheck.setOnClickListener(v -> requestNotificationPermission());
        root.addView(recheck);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        updateAutomationStatus();
        requestNotificationPermission();
    }

    @Override protected void onResume() {
        super.onResume();
        updateAutomationStatus();
    }

    private void updateAutomationStatus() {
        if (automationStatus == null) return;
        automationStatus.setText(MercusysDownloadAutomation.isServiceEnabled(this)
            ? "Automatização de interface: ACTIVADA (apenas MERCUSYS)."
            : "Automatização de interface: desactivada. É necessária autorização nas definições de Acessibilidade.");
    }

    private void requestMediaPermission() {
        String permission = Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_VIDEO
            : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            MercusysMediaImporter.scanNow(this);
            Toast.makeText(this, "Importação da pasta DCIM/Halo iniciada.", Toast.LENGTH_LONG).show();
        } else {
            requestPermissions(new String[]{permission}, REQUEST_MEDIA);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        } else {
            Toast.makeText(this, "Autorização de notificações concedida.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, granted
                ? "Notificações da MC210 Alert autorizadas."
                : "Sem esta autorização, a MC210 Alert não pode apresentar os avisos próprios.",
                Toast.LENGTH_LONG).show();
        } else if (requestCode == REQUEST_MEDIA) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                MercusysMediaImporter.scanNow(this);
                Toast.makeText(this, "Acesso a vídeos autorizado. Importação iniciada.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Sem acesso a vídeos, a importação automática fica desactivada.", Toast.LENGTH_LONG).show();
            }
        }
    }
}