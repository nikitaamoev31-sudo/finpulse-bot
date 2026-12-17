package ru.amoev.finpulse;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.HttpFetcher;

/** Отдаёт фикстуры вместо настоящих ЦБ и CoinGecko; умеет «падать». */
public class FakeHttpFetcher implements HttpFetcher {

    public final List<String> requests = new ArrayList<>();
    public boolean cbrDown;
    public boolean coinGeckoDown;
    public boolean mirrorDown;

    @Override
    public byte[] get(URI uri, Map<String, String> headers) {
        String url = uri.toString();
        requests.add(url);
        if (url.contains("cbr.test")) {
            if (cbrDown) throw new ApiUnavailableException("cbr down");
            if (url.contains("XML_dynamic")) return fixture("cbr-dynamic-usd.xml");
            if (url.contains("date_req=")) return fixture("cbr-daily-previous.xml");
            return fixture("cbr-daily-latest.xml");
        }
        if (url.contains("cbr-mirror.test")) {
            if (mirrorDown) throw new ApiUnavailableException("mirror down");
            if (url.endsWith("/daily_json.js") && !url.contains("archive")) return fixture("mirror-daily.json");
            if (url.contains("/archive/2026/12/15/")) return fixture("mirror-archive-2026-12-15.json");
            if (url.contains("/archive/2026/12/16/")) return fixture("mirror-archive-2026-12-16.json");
            if (url.contains("/archive/2026/12/17/")) return fixture("mirror-daily.json");
            throw new ApiUnavailableException("404 " + url);
        }
        if (url.contains("coingecko.test")) {
            if (coinGeckoDown) throw new ApiUnavailableException("coingecko down");
            if (url.contains("market_chart")) return fixture("coingecko-chart-bitcoin.json");
            if (url.contains("simple/price")) return fixture("coingecko-price-bitcoin.json");
        }
        throw new ApiUnavailableException("unexpected url " + url);
    }

    public static byte[] fixture(String name) {
        try (InputStream in = FakeHttpFetcher.class.getResourceAsStream("/fixtures/" + name)) {
            if (in == null) throw new IllegalStateException("no fixture " + name);
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
