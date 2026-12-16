package ru.amoev.finpulse.command;

import java.util.List;

/**
 * Ответ бота, не зависящий от Telegram: текст (HTML), картинка, кнопки под сообщением
 * и флаг «показать главное меню».
 */
public record BotResponse(String html, byte[] image, List<List<Button>> buttons, boolean mainMenu) {

    public record Button(String text, String callbackData) {}

    public static BotResponse text(String html) {
        return new BotResponse(html, null, List.of(), false);
    }

    public static BotResponse photo(byte[] png, String caption, List<List<Button>> buttons) {
        return new BotResponse(caption, png, buttons, false);
    }

    public BotResponse withButtons(List<List<Button>> rows) {
        return new BotResponse(html, image, rows, mainMenu);
    }

    public BotResponse withMainMenu() {
        return new BotResponse(html, image, buttons, true);
    }

    public boolean hasImage() {
        return image != null;
    }
}
