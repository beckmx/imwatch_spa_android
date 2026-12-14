package mx.prueba.neg;

import android.app.Activity;
import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.InputStream;

public class Neg extends Activity {
    void prueba(SharedPreferences sp, String s) throws Exception {
        onBackPressed();                                   // API 5
        android.util.Base64.encodeToString(new byte[1], 0); // API 8
        if (s.isEmpty()) return;                           // API 9 (Java 6)
        sp.edit().putInt("x", 1).apply();                  // API 9
        try (InputStream in = new ByteArrayInputStream(new byte[1])) { in.read(); } // try-with-resources
        java.util.Objects.requireNonNull(s);               // API 19 (d8 lo backportea)
    }
}
