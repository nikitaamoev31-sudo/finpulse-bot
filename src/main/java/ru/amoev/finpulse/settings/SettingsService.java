package ru.amoev.finpulse.settings;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.amoev.finpulse.common.UserInputException;

@Service
public class SettingsService {

    private static final BigDecimal MAX_SPREAD = BigDecimal.valueOf(20);

    private final UserSettingsRepository repository;

    public SettingsService(UserSettingsRepository repository) {
        this.repository = repository;
    }

    /** Спред обменника в процентах; 0 — не задан. */
    @Transactional(readOnly = true)
    public BigDecimal spread(long chatId) {
        return repository.findById(chatId).map(UserSettings::getSpreadPercent).orElse(BigDecimal.ZERO);
    }

    @Transactional
    public BigDecimal setSpread(long chatId, BigDecimal percent) {
        if (percent.signum() < 0 || percent.compareTo(MAX_SPREAD) > 0) {
            throw new UserInputException("Спред — от 0 до 20%. Пример: /spread 1,5");
        }
        UserSettings settings = repository.findById(chatId).orElseGet(() -> new UserSettings(chatId, percent));
        settings.setSpreadPercent(percent);
        repository.save(settings);
        return percent;
    }
}
