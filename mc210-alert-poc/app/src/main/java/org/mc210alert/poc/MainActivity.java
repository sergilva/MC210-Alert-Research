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
    private static final int REQUEST_NOTIFICATIONS = 2101;\n    private static final int REQUEST_MEDIA = 2102;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.6.0");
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
            "O descarregamento automático dos vídeos ainda não está implementado. A função atualmente " +
            "validada é a receção do alerta e a abertura da gravação correspondente através da ação original."
        );
        root.addView(note, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button settings = new Button(this);
        settings.setText("Abrir definições de acesso às notificações");
        settings.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(settings);\n\n        Button media = new Button(this);\n        media.setText("Ativar importação automática de vídeos MERCUSYS");\n        media.setOnClickListener(v -> requestMediaPermission());\n        root.addView(media);\n\n        TextView mediaNote = new TextView(this);\n        mediaNote.setText("Depois de autorizado, a MC210 Alert observa a pasta DCIM/Halo e copia novas gravações para DCIM/MC210 Alert. Não lê outras pastas nem inicia downloads.");\n        root.addView(mediaNote);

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

    private void requestMediaPermission() {\n        String permission = Build.VERSION.SDK_INT >= 33\n            ? Manifest.permission.READ_MEDIA_VIDEO\n            : Manifest.permission.READ_EXTERNAL_STORAGE;\n        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {\n            MercusysMediaImporter.scanNow(this);\n            Toast.makeText(this, "Importação da pasta DCIM/Halo iniciada.", Toast.LENGTH_LONG).show();\n        } else {\n            requestPermissions(new String[]{permission}, REQUEST_MEDIA);\n        }\n    }\n\n    private void requestNotificationPermission() {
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
        }
    }
}