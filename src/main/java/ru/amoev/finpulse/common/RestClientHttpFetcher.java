package ru.amoev.finpulse.common;

import java.net.URI;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestClientHttpFetcher implements HttpFetcher {

    private final RestClient restClient;

    public RestClientHttpFetcher(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public byte[] get(URI uri, Map<String, String> headers) {
        try {
            byte[] body = restClient.get()
                    .uri(uri)
                    .headers(h -> headers.forEach(h::set))
                    .retrieve()
                    .body(byte[].class);
            if (body == null || body.length == 0) {
                throw new ApiUnavailableException("Пустой ответ от " + uri.getHost());
            }
            return body;
        } catch (RestClientException e) {
            Throwable cause = e.getMostSpecificCause();
            throw new ApiUnavailableException("Сервис " + uri.getHost() + " недоступен ("
                    + cause.getClass().getSimpleName() + ": " + cause.getMessage() + ")", e);
        }
    }
}
