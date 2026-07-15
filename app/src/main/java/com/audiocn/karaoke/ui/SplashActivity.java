package com.audiocn.karaoke.ui;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import com.audiocn.karaoke.MainActivity;
public class SplashActivity extends Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); startActivity(new Intent(this, MainActivity.class)); finish(); }
}
