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
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int REQUEST_NOTIFICATIONS = 2101;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.4.0");
        heading.setTextSize(22);
        root.addView(heading);

        TextView note = new TextView(this);
        note.setText(
            "A MC210 Alert identifica notificações de movimento ou pessoa emitidas pela aplicação MERCUSYS " +
            "e cria um aviso próprio que, quando possível, reutiliza a ação original.\n\n" +
            "A autorização de acesso às notificações do Android é abrangente: o sistema pode entregar ao serviço " +
            "eventos de notificações de várias aplicações. O código verifica primeiro o pacote de origem e só " +
            "consulta o título e o texto quando a origem é com.mercusys.halo. Para qualquer outra aplicação, " +
            "o serviço termina imediatamente sem consultar o conteúdo da notificação.\n\n" +
            "O manifesto desta aplicação não declara acesso à Internet nem existe envio de dados para servidores. " +
            "Para correlação temporal, são guardados localmente apenas o segundo do evento e o tipo (movimento/pessoa), " +
            "até 200 eventos durante sete dias. O texto integral da notificação não é guardado.\n\n" +
            "Esta versão é uma base experimental de correlação temporal; ainda não descarrega automaticamente vídeos da microSD."
        );
        root.addView(note, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button privacy = new Button(this);
        privacy.setText("Acesso às notificações — definições");
        privacy.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(privacy);

        TextView permissionStatus = new TextView(this);
        permissionStatus.setText(Build.VERSION.SDK_INT >= 33
            ? "Também é necessária autorização para apresentar as notificações próprias da MC210 Alert."
            : "As notificações próprias da MC210 Alert estão disponíveis nesta versão do Android.");
        root.addView(permissionStatus);

        Button recheck = new Button(this);
        recheck.setText("Verificar / pedir autorização de notificações");
        recheck.setOnClickListener(v -> requestNotificationPermission());
        root.addView(recheck);

        setContentView(root);
        requestNotificationPermission();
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
        }
    }
}
