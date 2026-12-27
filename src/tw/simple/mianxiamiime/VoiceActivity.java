package tw.simple.mianxiamiime;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Transparent trampoline that only asks for the microphone permission
 * (an IME service cannot request runtime permissions itself).
 * Recognition itself happens inline in the keyboard:
 * tap mic, speak, text appears in place.
 */
public class VoiceActivity extends Activity {

    private static final int REQ_MIC = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            finish();
            return;
        }
        requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        Toast.makeText(this,
                granted ? "已允許麥克風，再按一次麥克風開始說話"
                        : "沒有麥克風權限，語音輸入不能用",
                Toast.LENGTH_LONG).show();
        finish();
    }
}
