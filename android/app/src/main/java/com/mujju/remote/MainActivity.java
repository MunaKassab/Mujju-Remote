package com.mujju.remote;

import android.app.Activity;
import android.os.Bundle;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private final int BG = Color.rgb(10, 15, 25);
    private final int CARD = Color.rgb(20, 29, 44);
    private final int CYAN = Color.rgb(0, 212, 255);
    private final int WHITE = Color.WHITE;

    private Socket socket;
    private PrintWriter writer;

    private String currentScreen = "home";
    private EditText ipInput;
    private TextView connectionStatus;

    private float lastX, lastY;
    private boolean moved, twoFinger;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showHome();
    }

    private LinearLayout root() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(18, 18, 18, 18);
        layout.setBackgroundColor(BG);
        return layout;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(WHITE);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void header(LinearLayout layout, String title) {
        Button back = button("← Back", this::showHome);
        layout.addView(back);

        TextView heading = text(title, 25, CYAN);
        heading.setPadding(0, 15, 0, 20);
        layout.addView(heading);
    }

    private void showHome() {
        currentScreen = "home";

        LinearLayout layout = root();

        TextView title = text("MUJJU REMOTE", 30, CYAN);
        title.setPadding(0, 35, 0, 5);
        layout.addView(title);

        layout.addView(text(
            "Wireless PC Controller",
            16, WHITE
        ));

        connectionStatus = text(
            isConnected() ? "● Connected" : "● Not Connected",
            15,
            isConnected() ? Color.GREEN : Color.RED
        );

        connectionStatus.setPadding(0, 25, 0, 25);
        layout.addView(connectionStatus);

        layout.addView(button("CONNECT TO PC", this::showConnect));
        layout.addView(button("⌨  KEYBOARD", this::showKeyboard));
        layout.addView(button("🖱  MOUSE", this::showMouse));
        layout.addView(button("123  NUMPAD & MEDIA", this::showMedia));

        TextView footer = text(
            "Mujju Remote  •  Version 1.0",
            12, Color.GRAY
        );

        LinearLayout.LayoutParams fp =
            new LinearLayout.LayoutParams(-1, 0, 1);

        footer.setGravity(Gravity.BOTTOM | Gravity.CENTER);
        layout.addView(footer, fp);

        setContentView(layout);
    }

    private void showConnect() {
        currentScreen = "connect";

        LinearLayout layout = root();
        header(layout, "CONNECT TO PC");

        ipInput = new EditText(this);
        ipInput.setSingleLine(true);
        ipInput.setHint("PC IP Address");
        ipInput.setHintTextColor(Color.GRAY);
        ipInput.setTextColor(WHITE);
        ipInput.setInputType( android.text.InputType.TYPE_CLASS_TEXT);
        layout.addView(ipInput);

        layout.addView(button("CONNECT", this::connectToPC));

        layout.addView(button("DISCONNECT", this::disconnect));

        TextView status = text(
            isConnected() ? "Connected" : "Not Connected",
            16, isConnected() ? Color.GREEN : Color.RED
        );

        layout.addView(status);

        layout.addView(text(
            "PC Server Port: 8765",
            13, Color.GRAY
        ));

        setContentView(layout);
    }

    private void connectToPC() {
        String ip = ipInput.getText().toString().trim();

        if (ip.isEmpty()) {
            Toast.makeText(this, "Enter PC IP", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(this, "Connecting...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                Socket newSocket = new Socket();
                newSocket.connect(new InetSocketAddress(ip, 8765), 5000);

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        newSocket.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                );

                PrintWriter newWriter = new PrintWriter(
                    new BufferedWriter(
                        new OutputStreamWriter(
                            newSocket.getOutputStream(),
                            StandardCharsets.UTF_8
                        )
                    ), true
                );

                String response = reader.readLine();

                if (response == null || !response.contains("\"connected\"")) {
                    newSocket.close();
                    throw new IOException("Server rejected connection");
                }

                socket = newSocket;
                writer = newWriter;

                runOnUiThread(() -> {
                    Toast.makeText(
                        this, "PC Connected!",
                        Toast.LENGTH_SHORT
                    ).show();
                    showHome();
                });

                while (!newSocket.isClosed()) {
                    if (reader.readLine() == null) break;
                }

                if (socket == newSocket) {
                    closeSocket();
                    runOnUiThread(() -> {
                        if (!isFinishing()) showHome();
                    });
                }

            } catch (Exception e) {
                runOnUiThread(() ->
                    Toast.makeText(
                        this,
                        "Connection failed: " + e.getMessage(),
                        Toast.LENGTH_LONG
                    ).show()
                );
            }
        }).start();
    }

    private boolean isConnected() {
        return socket != null &&
               socket.isConnected() &&
               !socket.isClosed() &&
               writer != null;
    }

    private void send(String json) {
        PrintWriter out = writer;

        if (out == null || !isConnected()) {
            runOnUiThread(() ->
                Toast.makeText(
                    this, "Connect PC first",
                    Toast.LENGTH_SHORT
                ).show()
            );
            return;
        }

        synchronized (out) {
            out.println(json);
        }
    }

    private void disconnect() {
        closeSocket();
        Toast.makeText(this, "Disconnected", Toast.LENGTH_SHORT).show();
        showHome();
    }

    private void closeSocket() {
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {}

        socket = null;
        writer = null;
    }

    private void showKeyboard() {
        currentScreen = "keyboard";

        LinearLayout layout = root();
        header(layout, "WIRELESS KEYBOARD");

        boolean landscape =
            getResources().getConfiguration().orientation ==
            Configuration.ORIENTATION_LANDSCAPE;

        String[][] keys = {
            {"ESC", "F1", "F2", "F3", "F4", "F5",
             "F6", "F7", "F8", "F9", "F10", "F11", "F12"},

            {"`", "1", "2", "3", "4", "5", "6",
             "7", "8", "9", "0", "-", "=", "⌫"},

            {"TAB", "Q", "W", "E", "R", "T", "Y",
             "U", "I", "O", "P", "[", "]"},

            {"CAPS", "A", "S", "D", "F", "G",
             "H", "J", "K", "L", ";", "'", "ENTER"},

            {"SHIFT", "Z", "X", "C", "V", "B",
             "N", "M", ",", ".", "/", "↑"},

            {"CTRL", "WIN", "ALT", "SPACE",
             "ALT", "←", "↓", "→"}
        };

        ScrollView scroll = new ScrollView(this);
        LinearLayout keyboard = new LinearLayout(this);
        keyboard.setOrientation(LinearLayout.VERTICAL);

        for (String[] row : keys) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);

            for (String key : row) {
                Button b = button(key, () -> sendKey(key));

                b.setTextSize(landscape ? 10 : 11);
                b.setPadding(0, 0, 0, 0);

                LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                        0,
                        landscape ? 42 : 48,
                        key.equals("SPACE") ? 3 : 1
                    );

                params.setMargins(2, 3, 2, 3);
                line.addView(b, params);
            }

            keyboard.addView(line);
        }

        scroll.addView(keyboard);
        layout.addView(scroll,
            new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(layout);
    }

    private void sendKey(String key) {
        String value = key;

        if (key.equals("SPACE")) value = " ";
        if (key.equals("⌫")) value = "BACKSPACE";

        send("{\"type\":\"key\",\"key\":\"" + value + "\"}");
    }

    private void showMouse() {
        currentScreen = "mouse";

        LinearLayout layout = root();
        header(layout, "WIRELESS MOUSE");

        TouchPad pad = new TouchPad();
        pad.setBackgroundColor(CARD);

        LinearLayout.LayoutParams padParams =
            new LinearLayout.LayoutParams(-1, 0, 1);

        padParams.setMargins(0, 5, 0, 12);
        layout.addView(pad, padParams);

        LinearLayout clicks = new LinearLayout(this);

        Button left = button("LEFT CLICK",
            () -> send("{\"type\":\"mouse\",\"action\":\"left_click\"}"));

        Button right = button("RIGHT CLICK",
            () -> send("{\"type\":\"mouse\",\"action\":\"right_click\"}"));

        clicks.addView(left, new LinearLayout.LayoutParams(0, 55, 1));
        clicks.addView(right, new LinearLayout.LayoutParams(0, 55, 1));

        layout.addView(clicks);

        layout.addView(button("DOUBLE CLICK",
            () -> send("{\"type\":\"mouse\",\"action\":\"double_click\"}")));

        layout.addView(button("SCROLL UP",
            () -> send("{\"type\":\"mouse\",\"action\":\"scroll\",\"value\":1}")));

        layout.addView(button("SCROLL DOWN",
            () -> send("{\"type\":\"mouse\",\"action\":\"scroll\",\"value\":-1}")));

        setContentView(layout);
    }

    private class TouchPad extends View {

        private final Paint paint = new Paint(3);

        TouchPad() {
            super(MainActivity.this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            paint.setColor(CYAN);
            paint.setTextSize(22);
            paint.setTextAlign(Paint.Align.CENTER);

            canvas.drawText(
                "TOUCHPAD",
                getWidth() / 2f,
                getHeight() / 2f,
                paint
            );

            paint.setTextSize(13);

            canvas.drawText(
                "Move finger • Tap to click • Two fingers to scroll",
                getWidth() / 2f,
                getHeight() / 2f + 30,
                paint
            );
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();

            if (action == MotionEvent.ACTION_DOWN) {
                lastX = event.getX();
                lastY = event.getY();
                moved = false;
                twoFinger = false;
                return true;
            }

            if (action == MotionEvent.ACTION_POINTER_DOWN) {
                twoFinger = true;
                return true;
            }

            if (action == MotionEvent.ACTION_MOVE) {
                float x = event.getX();
                float y = event.getY();

                float dx = x - lastX;
                float dy = y - lastY;

                if (Math.abs(dx) > 2 || Math.abs(dy) > 2) {
                    moved = true;

                    if (twoFinger) {
                        send("{\"type\":\"mouse\",\"action\":\"scroll\",\"value\":"
                            + (int)(-dy) + "}");
                    } else {
                        send("{\"type\":\"mouse\",\"action\":\"move\",\"dx\":"
                            + (int)dx + ",\"dy\":" + (int)dy + "}");
                    }
                }

                lastX = x;
                lastY = y;
                return true;
            }

            if (action == MotionEvent.ACTION_POINTER_UP) {
                if (twoFinger && !moved) {
                    send("{\"type\":\"mouse\",\"action\":\"right_click\"}");
                }
                return true;
            }

            if (action == MotionEvent.ACTION_UP) {
                if (!twoFinger && !moved) {
                    send("{\"type\":\"mouse\",\"action\":\"left_click\"}");
                }
                return true;
            }

            return true;
        }
    }

    private void showMedia() {
        currentScreen = "media";

        LinearLayout layout = root();
        header(layout, "NUMPAD & MEDIA");

        String[] buttons = {
            "7", "8", "9",
            "4", "5", "6",
            "1", "2", "3",
            "0", ".", "ENTER"
        };

        for (String key : buttons) {
            layout.addView(button(key, () ->
                send("{\"type\":\"key\",\"key\":\"" + key + "\"}")
            ));
        }

        layout.addView(button("VOLUME UP",
            () -> send("{\"type\":\"media\",\"action\":\"volume_up\"}")));

        layout.addView(button("VOLUME DOWN",
            () -> send("{\"type\":\"media\",\"action\":\"volume_down\"}")));

        layout.addView(button("PLAY / PAUSE",
            () -> send("{\"type\":\"media\",\"action\":\"play_pause\"}")));

        layout.addView(button("NEXT TRACK",
            () -> send("{\"type\":\"media\",\"action\":\"next\"}")));

        setContentView(layout);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (currentScreen.equals("keyboard")) showKeyboard();
        else if (currentScreen.equals("mouse")) showMouse();
        else if (currentScreen.equals("media")) showMedia();
        else if (currentScreen.equals("connect")) showConnect();
        else showHome();
    }

    @Override
    protected void onDestroy() {
        closeSocket();
        super.onDestroy();
    }
}
