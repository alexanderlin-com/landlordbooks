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

## License

MIT
