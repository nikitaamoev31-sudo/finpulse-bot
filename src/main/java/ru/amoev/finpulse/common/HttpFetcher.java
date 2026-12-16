package ru.amoev.finpulse.common;

import java.net.URI;
import java.util.Map;

/** Тонкая обёртка над HTTP: позволяет подменять внешние API в тестах. */
public interface HttpFetcher {

    byte[] get(URI uri, Map<String, String> headers);

    default byte[] get(URI uri) {
        return get(uri, Map.of());
    }
}
