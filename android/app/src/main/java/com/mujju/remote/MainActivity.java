package com.mujju.remote;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private EditText ipAddress;
    private TextView statusText;
    private Button connectButton;
    private Button testButton;
    private Button disconnectButton;

    private volatile Socket socket;
    private volatile PrintWriter writer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ipAddress = findViewById(R.id.ipAddress);
        statusText = findViewById(R.id.statusText);
        connectButton = findViewById(R.id.connectButton);
        testButton = findViewById(R.id.testButton);
        disconnectButton = findViewById(R.id.disconnectButton);

        connectButton.setOnClickListener(v -> connectToPC());

        testButton.setOnClickListener(v -> sendTestCommand());

        disconnectButton.setOnClickListener(v -> disconnect());
    }

    private void connectToPC() {
        String ip = ipAddress.getText().toString().trim();

        if (ip.isEmpty()) {
            Toast.makeText(this, "Enter PC IP address", Toast.LENGTH_SHORT).show();
            return;
        }

        connectButton.setEnabled(false);
        statusText.setText("Status: Connecting...");
        statusText.setTextColor(0xFFFFC107);

        new Thread(() -> {
            try {
                Socket newSocket = new Socket();
                newSocket.connect(new InetSocketAddress(ip, 8765), 5000);

                PrintWriter newWriter = new PrintWriter(
                    new BufferedWriter(
                        new OutputStreamWriter(
                            newSocket.getOutputStream(),
                            StandardCharsets.UTF_8
                        )
                    ),
                    true
                );

                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                        newSocket.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                );

                String response = reader.readLine();

                if (response == null || !response.contains("\"connected\"")) {
                    newSocket.close();
                    throw new Exception("Server rejected connection");
                }

                socket = newSocket;
                writer = newWriter;

                runOnUiThread(() -> {
                    statusText.setText("Status: Connected to PC");
                    statusText.setTextColor(0xFF00E676);
                    testButton.setEnabled(true);
                    disconnectButton.setEnabled(true);
                    connectButton.setEnabled(false);
                });

                while (!newSocket.isClosed()) {
                    String message = reader.readLine();

                    if (message == null) break;

                    runOnUiThread(() ->
                        statusText.setText("PC: " + message)
                    );
                }

            } catch (Exception e) {
                closeConnection();

                runOnUiThread(() -> {
                    statusText.setText("Status: Connection Failed");
                    statusText.setTextColor(0xFFFF5252);
                    connectButton.setEnabled(true);
                    testButton.setEnabled(false);
                    disconnectButton.setEnabled(false);

                    Toast.makeText(
                        this,
                        e.getMessage(),
                        Toast.LENGTH_LONG
                    ).show();
                });
            }
        }).start();
    }

    private void sendTestCommand() {
        PrintWriter currentWriter = writer;

        if (currentWriter == null) return;

        new Thread(() -> {
            try {
                currentWriter.println(
                    "{\"type\":\"test\",\"message\":\"Hello from Android\"}"
                );
            } catch (Exception e) {
                runOnUiThread(() ->
                    Toast.makeText(
                        this,
                        "Command sending failed",
                        Toast.LENGTH_SHORT
                    ).show()
                );
            }
        }).start();
    }

    private void disconnect() {
        closeConnection();

        statusText.setText("Status: Disconnected");
        statusText.setTextColor(0xFFFF5252);

        connectButton.setEnabled(true);
        testButton.setEnabled(false);
        disconnectButton.setEnabled(false);
    }

    private void closeConnection() {
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {}

        socket = null;
        writer = null;
    }

    @Override
    protected void onDestroy() {
        closeConnection();
        super.onDestroy();
    }
}
