package roccaccino.lapdockmanagerndk;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

public class TrackpadActivity extends Activity {

    private LapdockDaemonManager daemonManager;
    private TextView statusText;

    private float lastX, lastY;
    private long touchDownTime;
    private long lastTapTime = 0;

    // Stati del trackpad
    private boolean isDragging = false;
    private boolean isScrolling = false;
    private boolean isMoving = false;

    private static final int CLICK_TIMEOUT = 200; // ms per tap rapido
    private static final int DOUBLE_CLICK_TIMEOUT = 250; // ms tra due tap
    private static final int MOVE_THRESHOLD = 15;
    private static final float SENSITIVITY = 1.3f;
    private static final float SCROLL_SENSITIVITY = 0.05f; // Lo scroll Linux è molto sensibile

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout layout = new FrameLayout(this);
        layout.setBackgroundColor(Color.parseColor("#121212"));

        statusText = new TextView(this);
        statusText.setText("Avvio demone in corso...");
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(16f);
        statusText.setGravity(Gravity.CENTER);
        layout.addView(statusText, new FrameLayout.LayoutParams(-1, -1));

        // Bottone per centrare il cursore
        Button btnCenter = new Button(this);
        btnCenter.setText("CENTRA CURSORE");
        btnCenter.setBackgroundColor(Color.parseColor("#333333"));
        btnCenter.setTextColor(Color.WHITE);
        FrameLayout.LayoutParams btnParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        btnParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        btnParams.bottomMargin = 50;
        layout.addView(btnCenter, btnParams);

        setContentView(layout);

        daemonManager = new LapdockDaemonManager(this);

        new Thread(() -> {
            boolean isConnected = daemonManager.startDaemon() && daemonManager.connectToSocket();
            runOnUiThread(() -> {
                if (isConnected) {
                    statusText.setText("Trackpad Attivo\n1 Dito: Muovi / Tap / Drag\n2 Dita: Scroll / Tasto Destro");
                    // Centra il cursore automaticamente all'avvio!
                    daemonManager.centerCursor();
                } else {
                    statusText.setText("Errore Avvio Demone.");
                }
            });
        }).start();

        btnCenter.setOnClickListener(v -> {
            if (daemonManager != null) daemonManager.centerCursor();
        });

        // IL MOTORE DELLE GESTURE
        layout.setOnTouchListener((v, event) -> {
            int pointerCount = event.getPointerCount();

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    touchDownTime = System.currentTimeMillis();
                    isMoving = false;
                    isScrolling = false;

                    // Click and Drag logica (se tocco di nuovo subito dopo un tap)
                    if (System.currentTimeMillis() - lastTapTime < DOUBLE_CLICK_TIMEOUT) {
                        isDragging = true;
                        daemonManager.sendInput(0, 0, 1, 0); // Tieni premuto il sinistro
                        layout.setBackgroundColor(Color.parseColor("#442222")); // Rosso scuro per Drag
                    } else {
                        isDragging = false;
                        layout.setBackgroundColor(Color.parseColor("#2A2A2A"));
                    }
                    break;

                case MotionEvent.ACTION_POINTER_DOWN:
                    // Secondo dito toccato -> passiamo a modalità Scroll/Right click
                    isScrolling = true;
                    isDragging = false;
                    lastY = event.getY(0); // Tracciamo la Y del primo dito per lo scroll
                    layout.setBackgroundColor(Color.parseColor("#224422")); // Verde scuro per 2 dita
                    break;

                case MotionEvent.ACTION_MOVE:
                    if (isScrolling && pointerCount >= 2) {
                        // GESTIONE SCROLL (2 dita)
                        float currentY = event.getY(0);
                        int scrollDelta = (int) ((currentY - lastY) * SCROLL_SENSITIVITY);

                        if (scrollDelta != 0) {
                            // Invertiamo il delta per avere lo scroll "naturale" stile Mac/Windows
                            daemonManager.sendInput(0, 0, -1, -scrollDelta);
                            lastY = currentY;
                        }
                    } else {
                        // GESTIONE MOVIMENTO o DRAG (1 dito)
                        float currentX = event.getX();
                        float currentY = event.getY();

                        int dx = (int) ((currentX - lastX) * SENSITIVITY);
                        int dy = (int) ((currentY - lastY) * SENSITIVITY);

                        if (Math.abs(currentX - lastX) > MOVE_THRESHOLD || Math.abs(currentY - lastY) > MOVE_THRESHOLD) {
                            isMoving = true;
                        }

                        if ((dx != 0 || dy != 0) && (isMoving || isDragging)) {
                            daemonManager.sendInput(dx, dy, -1, 0);
                            lastX = currentX;
                            lastY = currentY;
                        }
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP:
                    layout.setBackgroundColor(Color.parseColor("#121212"));
                    long timeTapped = System.currentTimeMillis() - touchDownTime;

                    if (isDragging) {
                        // Rilascia il click sinistro del drag
                        daemonManager.sendInput(0, 0, 0, 0);
                        isDragging = false;
                    }
                    else if (isScrolling) {
                        // Se eravamo con 2 dita, non ci siamo mossi ed è durato poco -> CLICK DESTRO!
                        if (timeTapped < CLICK_TIMEOUT) {
                            daemonManager.sendInput(0, 0, 3, 0); // Right Down
                            daemonManager.sendInput(0, 0, 2, 0); // Right Up
                        }
                        isScrolling = false;
                    }
                    else if (!isMoving && timeTapped < CLICK_TIMEOUT) {
                        // Tap normale (1 dito) -> CLICK SINISTRO
                        daemonManager.sendInput(0, 0, 1, 0);
                        daemonManager.sendInput(0, 0, 0, 0);
                        lastTapTime = System.currentTimeMillis(); // Salviamo il tempo per l'eventuale doppio click/drag
                    }
                    break;
            }
            return true;
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (daemonManager != null) daemonManager.disconnect();
    }
}