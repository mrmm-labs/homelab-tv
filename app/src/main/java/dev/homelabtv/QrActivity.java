package dev.homelabtv;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

/** Shows the phone-setup QR code. The web page behind it lives only while this screen is open. */
public class QrActivity extends Activity {
    private WebConfig web;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setGravity(Gravity.CENTER);
        root.setPadding(Ui.dp(this, 64), Ui.dp(this, 24), Ui.dp(this, 64), Ui.dp(this, 24));
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(Ui.dp(this, 36), 0, 0, 0);
        side.addView(Ui.text(this, "Set up from your phone", 30, Ui.TEXT, true));
        side.addView(Ui.text(this, "Scan the code with your phone camera. The phone must be on the same network as this TV.", 18, Ui.MUTED, false));
        TextView url = Ui.text(this, "", 15, Ui.TEXT, false);
        url.setPadding(0, Ui.dp(this, 14), 0, 0);
        side.addView(url);
        TextView note = Ui.text(this, "The link works once and stops when you leave this screen or after 5 minutes. Press Back to cancel.", 15, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 14), 0, 0);
        side.addView(note);
        ImageView img = new ImageView(this);
        img.setBackgroundColor(Color.WHITE);
        img.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        root.addView(img, new LinearLayout.LayoutParams(Ui.dp(this, 300), Ui.dp(this, 300)));
        root.addView(side, new LinearLayout.LayoutParams(0, -2, 1f));
        setContentView(root);

        web = new WebConfig(this, () -> h.post(() -> {
            Toast.makeText(this, "Settings saved", Toast.LENGTH_LONG).show();
            finish();
        }));
        try {
            String address = web.start();
            url.setText(address.substring(0, address.indexOf('?')) + "  (token in the QR code)");
            img.setImageBitmap(qr(address));
            h.postDelayed(this::finish, 5 * 60_000L);
        } catch (Exception e) {
            url.setText("Could not start: " + e.getMessage());
            url.setTextColor(Ui.RED);
        }
    }

    @Override
    protected void onStop() {
        web.stop();
        h.removeCallbacksAndMessages(null);
        super.onStop();
        finish();
    }

    private static Bitmap qr(String text) throws Exception {
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0);
        int scale = 8, w = m.getWidth() * scale, ht = m.getHeight() * scale;
        int[] px = new int[w * ht];
        for (int y = 0; y < ht; y++) for (int x = 0; x < w; x++) px[y * w + x] = m.get(x / scale, y / scale) ? Color.BLACK : Color.WHITE;
        return Bitmap.createBitmap(px, w, ht, Bitmap.Config.ARGB_8888);
    }
}
