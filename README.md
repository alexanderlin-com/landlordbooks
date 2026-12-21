# LandlordBooks

Locally hosted, double-entry bookkeeping for small landlords. It runs on your own
computer and you use it in a browser. Your data stays in one SQLite file on your machine.

Early proof of concept. Not ready for real books yet.

## Run it

Needs a Java 25 JDK.

```bash
./mvnw test
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Then open http://127.0.0.1:8080. The `demo` profile loads fake data into its own
database file.

## Opening it from another machine

The app listens only on `127.0.0.1`, so other machines can't reach it directly.
That is deliberate. If you run it on a remote machine over SSH, forward the port
from the computer your browser is on:

```bash
ssh -N -L 8080:127.0.0.1:8080 <remote-host>
```

Leave that running, then open http://localhost:8080. The command prints nothing
while the tunnel is open; Ctrl+C closes it. VS Code Remote users can forward
port 8080 from the Ports tab instead.

Keep the local port at 8080. A planned `Host` header check will refuse
requests addressed to any other port.

If the page won't load, first check that the server answers on the remote
machine itself:

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8080/
```

`200` means the server is fine and the tunnel is the problem. A connection error
means the app isn't running.

## License

MIT
