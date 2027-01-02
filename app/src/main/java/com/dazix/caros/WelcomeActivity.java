package com.dazix.caros;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class WelcomeActivity extends Activity {

    private static final int DISPLAY_DURATION = 6000; // 6 saat
    private Handler handler = new Handler();
    private boolean launched = false;

    private final Runnable goToMainRunnable = new Runnable() {
        @Override
        public void run() {
            goToMain();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Skrin penuh tanpa bar atas
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        // Susunan layout gelap minimalis
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0D0D0D"));
        root.setPadding(64, 48, 64, 48);

        // Tajuk kecil atas
        TextView title = new TextView(this);
        title.setText("DAZIX CAR OS");
        title.setTextColor(Color.parseColor("#888888"));
        title.setTextSize(14);
        title.setLetterSpacing(0.25f);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);

        // Doa (Teks Arab)
        TextView arabic = new TextView(this);
        arabic.setText("سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ\nوَإِنَّا إِلَىٰ رَبِّنَا لَمُنْقَلِبُونَ");
        arabic.setTextColor(Color.parseColor("#F5D78E")); // Emas lembut
        arabic.setTextSize(28);
        arabic.setGravity(Gravity.CENTER);
        arabic.setLineSpacing(16, 1.3f);
        arabic.setPadding(0, 0, 0, 32);
        root.addView(arabic);

        // Maksud Bahasa Melayu
        TextView meaning = new TextView(this);
        meaning.setText("“Maha Suci Tuhan yang telah memudahkan kenderaan ini untuk kami, sedang kami sebelum itu tidak terdaya menguasainya. Dan sesungguhnya kepada Tuhan kamilah kami akan kembali.”");
        meaning.setTextColor(Color.parseColor("#CCCCCC"));
        meaning.setTextSize(16);
        meaning.setTypeface(null, Typeface.ITALIC);
        meaning.setGravity(Gravity.CENTER);
        meaning.setLineSpacing(8, 1.2f);
        meaning.setPadding(40, 0, 40, 48);
        root.addView(meaning);

        // Petunjuk skip
        TextView hint = new TextView(this);
        hint.setText("Sentuh skrin untuk teruskan");
        hint.setTextColor(Color.parseColor("#666666"));
        hint.setTextSize(12);
        hint.setGravity(Gravity.CENTER);
        root.addView(hint);

        setContentView(root);

        // Tap skrin untuk teruskan awal
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goToMain();
            }
        });

        // Auto terus ke MainActivity selepas 6 saat
        handler.postDelayed(goToMainRunnable, DISPLAY_DURATION);
    }

    private void goToMain() {
        if (launched) return;
        launched = true;
        handler.removeCallbacks(goToMainRunnable);
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(goToMainRunnable);
    }
}
