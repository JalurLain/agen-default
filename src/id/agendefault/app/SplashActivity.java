package id.agendefault.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Layar pembuka Agen Default, lalu masuk ke chat. */
public class SplashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(17, 24, 39));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_foreground);
        int size = Math.round(120 * getResources().getDisplayMetrics().density);
        logo.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        root.addView(logo);
        TextView name = new TextView(this);
        name.setText("Agen Default");
        name.setTextColor(Color.WHITE);
        name.setTextSize(30);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, 24, 0, 0);
        root.addView(name);
        TextView sub = new TextView(this);
        sub.setText("Agen pribadi milik pengguna");
        sub.setTextColor(Color.rgb(209, 213, 219));
        sub.setTextSize(14);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);
        setContentView(root);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }, 800);
    }
}
