import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.stream.IntStream;

/** Uso: java LoadTest.java [peticiones] */
void main(String[] args) throws Exception {
    int requests = args.length > 0 ? Integer.parseInt(args[0]) : 50;
    String base = "http://localhost:8080/courses/";
    try (HttpClient client = HttpClient.newHttpClient()) {
        long start = System.nanoTime();
        var responses = IntStream.rangeClosed(1, requests)
                .mapToObj(id -> client.sendAsync(
                        HttpRequest.newBuilder(URI.create(base + id)).build(), BodyHandlers.discarding()))
                .toList();
        long ok = responses.stream().filter(response -> response.join().statusCode() == 200).count();
        long millis = (System.nanoTime() - start) / 1_000_000;
        String peak = client.send(
                HttpRequest.newBuilder(URI.create(base + "peak")).build(), BodyHandlers.ofString()).body();
        IO.println("Peticiones correctas: " + ok + "/" + requests);
        IO.println("Tiempo total: " + millis + " ms");
        IO.println("Pico de llamadas al proveedor de precios: " + peak);
    }
}
