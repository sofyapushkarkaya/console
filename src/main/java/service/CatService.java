
package service;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class CatService {

    private static final String API_URL =
            "https://api.thecatapi.com/v1/images/search?limit=1";

    private final HttpClient client = HttpClient.newHttpClient();

    private final String apiKey = System.getenv("CAT_API_KEY");


    public String getRandomCat() throws IOException, InterruptedException {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .timeout(Duration.ofSeconds(15))
                .GET();

        if (apiKey != null && !apiKey.isBlank()) {
            builder.header("x-api-key", apiKey);
        }

        HttpRequest request = builder.build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException("Ошибка TheCatAPI: " + response.statusCode());
        }

        JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(response.body());

        if (!json.isArray() || json.isEmpty()
                || !json.get(0).hasNonNull("url")) {
            throw new IOException("API не вернул ссылку на изображение");
        }

        return json.get(0).get("url").asText();
    }

}
