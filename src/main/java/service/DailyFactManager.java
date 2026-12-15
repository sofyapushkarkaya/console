package service;

import data.StatementData;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;

public class DailyFactManager {

    private static final LocalTime UPDATE_TIME = LocalTime.of(12, 0);
    public LocalDate getCurrentDailyDate() {
        LocalDateTime now = LocalDateTime.now();
        if (now.toLocalTime().isBefore(UPDATE_TIME)) {
            return now.toLocalDate().minusDays(1);
        }
        return now.toLocalDate();
    }

    public Integer getDailyFactId(LocalDate dailyDate) {
        List<Integer> allIds = StatementData.getStatementIdsByCategory("Все");
        if (allIds.isEmpty()) return null;

        // Используем дату как сид — значит, для всех пользователей и всех запусков
        // в один и тот же день будет один и тот же факт.
        Random random = new Random(dailyDate.toEpochDay());
        return allIds.get(random.nextInt(allIds.size()));
    }

    public Integer getTodayFactId() {
        return getDailyFactId(getCurrentDailyDate());
    }
}