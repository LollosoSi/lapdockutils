package roccaccino.lapdockmanagerndk;
import android.content.Context;
import android.util.Log;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class LapdockDaemonManager {
    private static final String TAG = "LapdockManager";
    private static final String TARGET_PATH = "/data/local/tmp/lapdock_daemon";

    // Il "tubo" diretto verso la shell di root
    private DataOutputStream outputStream;
    private Process daemonProcess;
    private Context context;

    public LapdockDaemonManager(Context context) {
        this.context = context;
    }

    public boolean startDaemon() {
        try {
            // 1. Estrazione del binario
            File internalFile = new File(context.getFilesDir(), "lapdock_daemon");
            try (InputStream is = context.getAssets().open("lapdock_daemon");
                 FileOutputStream fos = new FileOutputStream(internalFile)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = is.read(buffer)) > 0) {
                    fos.write(buffer, 0, length);
                }
            }

            // 2. Pulizia e Setup
            Process setupProcess = Runtime.getRuntime().exec("su");
            DataOutputStream setupOs = new DataOutputStream(setupProcess.getOutputStream());
            setupOs.writeBytes("killall lapdock_daemon\n");
            setupOs.writeBytes("cp " + internalFile.getAbsolutePath() + " " + TARGET_PATH + "\n");
            setupOs.writeBytes("chmod +x " + TARGET_PATH + "\n");
            setupOs.writeBytes("exit\n");
            setupOs.flush();
            setupProcess.waitFor();

            // 3. IL COLLEGAMENTO DIRETTO (Piping)
            daemonProcess = Runtime.getRuntime().exec("su");
            outputStream = new DataOutputStream(daemonProcess.getOutputStream());

            // Lancia il demone. Tutto ciò che scriviamo su outputStream d'ora in poi
            // andrà dritto dritto in gola al codice C.
            outputStream.writeBytes(TARGET_PATH + "\n");
            outputStream.flush();

            Log.d(TAG, "Demone C avviato e Pipe collegata!");
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Errore avvio demone: " + e.getMessage());
            return false;
        }
    }

    // Usiamo sempre questo metodo nell'Activity. Ritorna true se il tubo è aperto.
    public boolean connectToSocket() {
        return outputStream != null;
    }

    // Aggiunto parametro scrollY
    public void sendInput(int dx, int dy, int clickState, int scrollY) {
        if (outputStream == null) return;
        try {
            String payload = dx + " " + dy + " " + clickState + " " + scrollY + "\n";
            outputStream.writeBytes(payload);
            outputStream.flush();
        } catch (Exception e) {
            Log.e(TAG, "Errore invio dati via Pipe: " + e.getMessage());
        }
    }

    // Il trucco per centrare il cursore (basato su un monitor 1080p standard)
    public void centerCursor() {
        new Thread(() -> {
            // 1. Slam the cursor to Top-Left corner (0,0)
            for(int i = 0; i < 5; i++) {
                sendInput(-2000, -2000, -1, 0);
                try { Thread.sleep(10); } catch (Exception ignored) {}
            }

            // 2. Muovi al centro (1920/2 = +960, 1080/2 = +540)
            sendInput(960, 540, -1, 0);
        }).start();
    }

    public void disconnect() {
        try {
            if (outputStream != null) {
                // Chiudiamo il tubo. Il file C riceverà EOF su fgets e si chiuderà da solo.
                outputStream.close();
            }
            if (daemonProcess != null) daemonProcess.destroy();
            // Colpo di grazia di sicurezza
            Runtime.getRuntime().exec(new String[]{"su", "-c", "killall lapdock_daemon"});
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}