package id.agendefault.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Layar error: stack trace tampil dan bisa disalin untuk diagnosis. */
public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String stack = getIntent() == null ? "" : getIntent().getStringExtra("stack");
        if (stack == null) stack = "(tidak ada detail error)";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(17, 24, 39));
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Agen Default error — kirim teks ini ke pengembang");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        root.addView(title);

        Button copy = new Button(this);
        copy.setText("Salin error");
        copy.setAllCaps(false);
        final String text = stack;
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Agen Default error", text));
            Toast.makeText(this, "Error disalin", Toast.LENGTH_SHORT).show();
        });
        root.addView(copy);

        ScrollView scroll = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(stack);
        body.setTextColor(Color.rgb(209, 213, 219));
        body.setTextSize(12);
        body.setTextIsSelectable(true);
        scroll.addView(body);
        root.addView(scroll);
        setContentView(root);
    }
}
