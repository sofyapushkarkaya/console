
package service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class CatService {

    private static final String API_URL =
            "https://api.thecatapi.com/v1/images/";

    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey = System.getenv("CAT_API_KEY");

    public URL getCatById(String imageId)
            throws IOException, InterruptedException {

        String url = API_URL + imageId;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET();

        if (apiKey != null && !apiKey.isBlank()) {
            builder.header("x-api-key", apiKey);
        }

        HttpRequest request = builder.build();

        HttpResponse<InputStream> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofInputStream()
        );

        try (InputStream body = response.body()) {

            if (response.statusCode() != 200) {
                throw new IOException(
                        "Ошибка TheCatAPI: " + response.statusCode()
                );
            }

            JsonNode json = mapper.readTree(body);

            if (json == null || !json.hasNonNull("url")) {
                throw new IOException(
                        "API не вернул ссылку на изображение"
                );
            }

            String imageUrl = json.get("url").asText();

            if (imageUrl.isBlank()) {
                throw new IOException(
                        "API вернул пустую ссылку на изображение"
                );
            }

            return URI.create(imageUrl).toURL();
        }
    }
}
