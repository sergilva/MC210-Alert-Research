package org.mc210alert.poc;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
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

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert 0.5.0 — diagnóstico da interface");
        heading.setTextSize(21);
        root.addView(heading);

        TextView note = new TextView(this);
        note.setText(
            "A MC210 Alert identifica notificações de movimento ou pessoa emitidas pela aplicação MERCUSYS " +
            "e cria um aviso próprio que reutiliza, quando disponível, a ação original.\n\n" +
            "O acesso às notificações é abrangente no Android, mas o serviço só consulta o título e o texto " +
            "quando a origem é com.mercusys.halo.\n\n" +
            "Esta versão acrescenta um diagnóstico OPCIONAL da interface MERCUSYS. Se o ativares nas " +
            "Definições de Acessibilidade, o Android permite ao serviço observar a estrutura da janela " +
            "MERCUSYS enquanto esta está aberta. Só são guardados nomes de classes, IDs de recursos, " +
            "estados clicáveis e posições dos elementos. Não lê texto visível, não captura imagens, " +
            "não toca em controlos e não executa gestos. O serviço está limitado ao pacote MERCUSYS.\n\n" +
            "A aplicação continua sem permissão de Internet. O diagnóstico é local e pode ser desligado " +
            "a qualquer momento nas Definições de Acessibilidade.\n\n" +
            "O descarregamento automático ainda não está implementado. Este passo serve para identificar, " +
            "com precisão, os controlos de reprodução/exportação da aplicação oficial antes de automatizar qualquer ação."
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

        Button enableProbe = new Button(this);
        enableProbe.setText("Diagnóstico MERCUSYS — definições de acessibilidade");
        enableProbe.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(enableProbe);

        Button showProbe = new Button(this);
        showProbe.setText("Ver estrutura capturada");
        showProbe.setOnClickListener(v -> showStructure());
        root.addView(showProbe);

        Button clearProbe = new Button(this);
        clearProbe.setText("Apagar estrutura capturada");
        clearProbe.setOnClickListener(v -> {
            MercusysUiProbeService.clearLastStructure(this);
            Toast.makeText(this, "Diagnóstico local apagado.", Toast.LENGTH_SHORT).show();
        });
        root.addView(clearProbe);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        requestNotificationPermission();
    }

    private void showStructure() {
        TextView content = new TextView(this);
        content.setTextIsSelectable(true);
        content.setText(MercusysUiProbeService.readLastStructure(this));
        content.setTextSize(12);
        content.setPadding(24, 16, 24, 16);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        new AlertDialog.Builder(this)
            .setTitle("Estrutura da interface MERCUSYS")
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .show();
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
