package ru.amoev.finpulse.command;

import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.rates.RateService;

@Component
@Order(6)
public class CurrenciesCommand implements Command {

    private final RateService rates;

    public CurrenciesCommand(RateService rates) {
        this.rates = rates;
    }

    @Override
    public String name() {
        return "currencies";
    }

    @Override
    public List<String> aliases() {
        return List.of("валюты");
    }

    @Override
    public String description() {
        return "список поддерживаемых валют";
    }

    @Override
    public boolean recordsHistory() {
        return false;
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        return BotResponse.text("🌍 <b>Валюты ЦБ РФ</b>\n" + String.join(", ", rates.fiatCodes())
                + "\n\n🪙 <b>Криптовалюты</b>\n" + String.join(", ", rates.cryptoCodes())
                + "\n\nПлюс RUB. Можно писать кодом (usd), символом ($) или словом (доллар, евро, лари, биткоин).");
    }
}
