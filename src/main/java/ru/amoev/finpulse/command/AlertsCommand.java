package ru.amoev.finpulse.command;

import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.alert.AlertService;
import ru.amoev.finpulse.alert.PriceAlert;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;

@Component
@Order(5)
public class AlertsCommand implements Command, CallbackHandler {

    private final AlertService alerts;

    public AlertsCommand(AlertService alerts) {
        this.alerts = alerts;
    }

    @Override
    public String name() {
        return "alerts";
    }

    @Override
    public List<String> aliases() {
        return List.of("уведомления");
    }

    @Override
    public String description() {
        return "мои уведомления (удаление кнопкой)";
    }

    @Override
    public boolean recordsHistory() {
        return false;
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        return list(chatId, null);
    }

    @Override
    public String callbackPrefix() {
        return "alertdel";
    }

    @Override
    public BotResponse handleCallback(long chatId, String payload) {
        long id;
        try {
            id = Long.parseLong(payload);
        } catch (NumberFormatException e) {
            throw new UserInputException("Кнопка устарела — откройте /alerts заново.");
        }
        PriceAlert removed = alerts.delete(chatId, id);
        return list(chatId, "🗑 Удалено: " + describe(removed));
    }

    private BotResponse list(long chatId, String header) {
        List<PriceAlert> active = alerts.active(chatId);
        StringBuilder sb = new StringBuilder();
        if (header != null) {
            sb.append(header).append("\n\n");
        }
        if (active.isEmpty()) {
            sb.append("Активных уведомлений нет. Создайте: /alert usd &gt; 95");
            return BotResponse.text(sb.toString());
        }
        sb.append("🔔 <b>Ваши уведомления</b>\n\n");
        List<List<BotResponse.Button>> rows = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            PriceAlert a = active.get(i);
            sb.append(i + 1).append(". ").append(describe(a)).append('\n');
            rows.add(List.of(new BotResponse.Button("❌ Удалить " + (i + 1) + ": " + a.getCurrencyCode(),
                    "alertdel:" + a.getId())));
        }
        return BotResponse.text(sb.toString().trim()).withButtons(rows);
    }

    private static String describe(PriceAlert a) {
        return a.getCurrencyCode() + " " + a.getDirection().sign() + " " + Formats.number(a.getThreshold()) + " ₽";
    }
}
