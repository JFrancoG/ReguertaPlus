"""Private SMTP sink. No DNS, delivery agent, authentication or forwarding."""
import json
import smtplib
import socketserver
import sys
import threading
from email import policy
from email.message import EmailMessage
from email.parser import BytesParser

inbox = []
sender = "watch@example.invalid"
recipient = "admin@example.invalid"


class Sink(socketserver.StreamRequestHandler):
    def handle(self):
        self.connection.settimeout(4)
        self.wfile.write(b"220 localhost\r\n")
        while line := self.rfile.readline():
            command = line.split()[0].upper()
            if command == b"QUIT":
                self.wfile.write(b"221 bye\r\n")
                return
            if command == b"DATA":
                self.wfile.write(b"354 data\r\n")
                raw = bytearray()
                while (line := self.rfile.readline()) != b".\r\n":
                    if not line:
                        return
                    raw.extend(line[1:] if line.startswith(b"..") else line)
                inbox.append(BytesParser(policy=policy.default).parsebytes(raw))
            self.wfile.write(b"250 OK\r\n")


cases = json.load(sys.stdin)
with socketserver.TCPServer(("127.0.0.1", 0), Sink) as server:
    thread = threading.Thread(target=server.handle_request, daemon=True)
    thread.start()
    with smtplib.SMTP(*server.server_address, local_hostname="localhost", timeout=4) as smtp:
        for case in cases:
            msg = EmailMessage()
            msg["From"], msg["To"] = sender, recipient
            msg["Subject"] = "PRUEBA · " + case["subject"]
            msg.set_content(case["body"], cte="quoted-printable")
            smtp.send_message(msg)
    thread.join(timeout=4)

count = 3 if sys.argv[1:] == ["reviews"] else 7
assert len(inbox) == len(cases) == len({m["Subject"] for m in inbox}) == count
for msg, case in zip(inbox, cases):
    assert msg["To"] == recipient and msg["From"] == sender
    assert msg["Subject"] == "PRUEBA · " + case["subject"]
    assert msg.get_content().splitlines() == case["body"].splitlines()
    assert "@" not in case["body"]
print(f"{count} received")
