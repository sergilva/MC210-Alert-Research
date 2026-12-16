package org.mc210alert.poc;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 2101;
    private static final int REQUEST_MEDIA = 2102;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.7.0");
        heading.setTextSize(21);
        root.addView(heading);

        TextView note = new TextView(this);
        note.setText(
            "A MC210 Alert identifica notificações de movimento ou pessoa emitidas pela aplicação MERCUSYS " +
            "e cria um aviso próprio que reutiliza, quando disponível, a ação original da notificação.\n\n" +
            "O acesso às notificações é uma autorização especial do Android. A aplicação só consulta o título " +
            "e o texto quando a origem é com.mercusys.halo; ignora as notificações de outras aplicações.\n\n" +
            "Esta versão não pede acesso à Acessibilidade, não observa a interface de outras aplicações " +
            "e não executa ações na aplicação MERCUSYS.\n\n" +
            "O início automático do descarregamento a partir da câmara ainda não está disponível. Como etapa " +
            "intermédia, esta versão pode detetar vídeos já descarregados pela MERCUSYS para DCIM/Halo e " +
            "copiá-los automaticamente para DCIM/MC210 Alert. Não inicia nem controla o descarregamento."
        );
        root.addView(note, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button settings = new Button(this);
        settings.setText("Abrir definições de acesso às notificações");
        settings.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(settings);

        Button media = new Button(this);
        media.setText("Ativar importação automática de vídeos MERCUSYS");
        media.setOnClickListener(v -> requestMediaPermission());
        root.addView(media);

        TextView mediaNote = new TextView(this);
        mediaNote.setText(
            "A autorização permite observar apenas os vídeos da pasta DCIM/Halo. " +
            "As cópias são guardadas em DCIM/MC210 Alert. A função é opcional."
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
        requestNotificationPermission();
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
                : "Sem esta autorização, a MC210 Alert não pode apresentar os avisos de teste.",
                Toast.LENGTH_LONG).show();
        } else if (requestCode == REQUEST_MEDIA) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                MercusysMediaImporter.scanNow(this);
                Toast.makeText(this, "Acesso a vídeos autorizado. Importação iniciada.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Sem acesso a vídeos, a importação automática fica desativada.", Toast.LENGTH_LONG).show();
            }
        }
    }
}
