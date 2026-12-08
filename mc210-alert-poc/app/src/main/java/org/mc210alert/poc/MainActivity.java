package org.mc210alert.poc;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private EditText deviceId;
    private EditText eventTime;
    private Spinner eventType;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        TextView heading = new TextView(this);
        heading.setText("MC210 Alert — prova de encaminhamento");
        heading.setTextSize(20);
        root.addView(heading);

        TextView note = new TextView(this);
        note.setText("Esta versão testa a entrada exportada da MERCUSYS e a intercepção das notificações. Ainda não descarrega vídeos.");
        root.addView(note);

        deviceId = field(root, "Device ID da MC210", "Identificador do dispositivo");
        deviceId.setText(getSharedPreferences("mc210", MODE_PRIVATE).getString("device_id", ""));

        Button save = new Button(this);
        save.setText("Guardar Device ID");
        save.setOnClickListener(v -> {
            String id = deviceId.getText().toString().trim();
            if (id.isEmpty()) {
                Toast.makeText(this, "Indica primeiro o Device ID.", Toast.LENGTH_LONG).show();
                return;
            }
            getSharedPreferences("mc210", MODE_PRIVATE).edit().putString("device_id", id).apply();
            Toast.makeText(this, "Device ID guardado neste telemóvel.", Toast.LENGTH_SHORT).show();
        });
        root.addView(save);

        eventTime = field(root, "Timestamp do evento (ms)", "Vazio = hora actual", InputType.TYPE_CLASS_NUMBER);

        TextView typeLabel = new TextView(this);
        typeLabel.setText("Tipo de evento para o teste manual");
        root.addView(typeLabel);
        eventType = new Spinner(this);
        String[] types = {"Movimento — Halo.Motion", "Pessoa — Halo.PersonDetected", "Pessoa melhorada — Halo.PersonEnhanced"};
        eventType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));
        root.addView(eventType);

        Button launch = new Button(this);
        launch.setText("Teste manual: abrir MERCUSYS");
        launch.setOnClickListener(v -> launchTarget());
        root.addView(launch);

        Button openSettings = new Button(this);
        openSettings.setText("Activar acesso às notificações");
        openSettings.setOnClickListener(v -> startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        root.addView(openSettings);

        setContentView(root);
    }

    private EditText field(LinearLayout root, String label, String hint) {
        return field(root, label, hint, InputType.TYPE_CLASS_TEXT);
    }

    private EditText field(LinearLayout root, String label, String hint, int inputType) {
        TextView title = new TextView(this);
        title.setText(label);
        root.addView(title);
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(inputType);
        edit.setHint(hint);
        root.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return edit;
    }

    private void launchTarget() {
        String id = deviceId.getText().toString().trim();
        if (id.isEmpty()) {
            Toast.makeText(this, "É necessário indicar o Device ID da MC210.", Toast.LENGTH_LONG).show();
            return;
        }
        getSharedPreferences("mc210", MODE_PRIVATE).edit().putString("device_id", id).apply();
        String[] types = {"Halo.Motion", "Halo.PersonDetected", "Halo.PersonEnhanced"};
        String timestamp = eventTime.getText().toString().trim();
        if (timestamp.isEmpty()) timestamp = Long.toString(System.currentTimeMillis());
        try {
            startActivity(buildMercusysIntent(id, types[eventType.getSelectedItemPosition()], timestamp));
        } catch (Exception e) {
            Toast.makeText(this, "Falha ao abrir a Activity MERCUSYS: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    static Intent buildMercusysIntent(String id, String type, String timestamp) {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(
            "com.mercusys.halo",
            "com.tplink.mercusys.component.notification.view.NotificationClickActivity"
        ));
        intent.putExtra("msgId", "mc210-alert-" + timestamp);
        intent.putExtra("title", "MC210 Alert");
        intent.putExtra("content", "Evento detectado na MC210");
        intent.putExtra("msgType", type);
        intent.putExtra("time", timestamp);
        intent.putExtra("deviceId", id);
        intent.putExtra("deviceType", "MER.IPCAMERA");
        // U9(Intent) lê este campo como String e converte-o em boolean.
        intent.putExtra("hasCloudVideo", "false");
        intent.putExtra("record_id", "-1");
        intent.putExtra("chnId", "0");
        intent.putExtra("category", "camera");
        intent.putExtra("uuid", "");
        intent.putExtra("userName", "");
        intent.putExtra("imgUrl", "");
        intent.putExtra("alias", "");
        intent.putExtra("iac", "");
        intent.putExtra("summaryDate", "");
        intent.putExtra("date", "");
        intent.putExtra("code", "");
        intent.putExtra("agentHubDeviceId", "");
        intent.putExtra("extData", "");
        intent.putExtra("hardDiskName", "");
        intent.putExtra("agentNvrChannelDeviceID", "");
        return intent;
    }
}
