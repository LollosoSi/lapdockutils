package roccaccino.lapdockmanagerndk;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Color.parseColor("#121212"));
        layout.setGravity(android.view.Gravity.CENTER);

        Button btnTrackpad = new Button(this);
        btnTrackpad.setText("AVVIA TRACKPAD");
        btnTrackpad.setOnClickListener(v -> startActivity(new Intent(this, TrackpadActivity.class)));

        Button btnBlackScreen = new Button(this);
        btnBlackScreen.setText("SPEGNI SCHERMO (MANTIENI SVEGLIO)");
        btnBlackScreen.setOnClickListener(v -> startActivity(new Intent(this, BlackScreenActivity.class)));

        layout.addView(btnTrackpad);
        layout.addView(btnBlackScreen);

        setContentView(layout);
    }
}