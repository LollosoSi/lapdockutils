package roccaccino.lapdockmanagerndk;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class BlackScreenActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Manteniamo sveglio il telefono (evita lo sleep system-wide)
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // 2. Forza la luminosità a zero assoluto a livello di driver WindowManager
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = 0.0f;
        getWindow().setAttributes(params);

        // 3. Creiamo una view letteralmente nera che nasconde la UI di sistema (Immersive mode)
        View blackView = new View(this);
        blackView.setBackgroundColor(Color.BLACK);
        blackView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );

        // Doppio tap per uscire dalla modalità "schermo spento"
        blackView.setOnTouchListener(new View.OnTouchListener() {
            long lastTap = 0;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    if (System.currentTimeMillis() - lastTap < 300) {
                        finish(); // Chiude l'activity e torna al menu
                    }
                    lastTap = System.currentTimeMillis();
                }
                return true;
            }
        });

        setContentView(blackView);
    }
}