import socket
import json
import threading

HOST = "0.0.0.0"
PORT = 8765
MAX_DEVICES = 3

connected_devices = set()
lock = threading.Lock()


def handle_client(client, address):
    with lock:
        if len(connected_devices) >= MAX_DEVICES:
            client.sendall(b'{"status":"error","message":"Maximum devices reached"}\n')
            client.close()
            return

        connected_devices.add(address)

    print(f"[CONNECTED] {address}")

    try:
        client.sendall(b'{"status":"connected","app":"Mujju Remote"}\n')

        buffer = b""

        while True:
            data = client.recv(4096)

            if not data:
                break

            buffer += data

            while b"\n" in buffer:
                line, buffer = buffer.split(b"\n", 1)

                try:
                    message = json.loads(line.decode("utf-8"))
                    print(f"[COMMAND] {address}: {message}")

                    response = {
                        "status": "received",
                        "message": "Command received successfully"
                    }

                    client.sendall(
                        (json.dumps(response) + "\n").encode("utf-8")
                    )

                except json.JSONDecodeError:
                    client.sendall(
                        b'{"status":"error","message":"Invalid JSON"}\n'
                    )

    except ConnectionError:
        pass

    finally:
        with lock:
            connected_devices.discard(address)

        client.close()
        print(f"[DISCONNECTED] {address}")


def start_server():
    server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    server.bind((HOST, PORT))
    server.listen(MAX_DEVICES)

    print("================================")
    print("       MUJJU REMOTE SERVER")
    print("================================")
    print(f"Server running on port: {PORT}")
    print(f"Maximum devices: {MAX_DEVICES}")
    print("Waiting for connections...")

    while True:
        client, address = server.accept()

        thread = threading.Thread(
            target=handle_client,
            args=(client, address),
            daemon=True
        )
        thread.start()


if __name__ == "__main__":
    start_server()
