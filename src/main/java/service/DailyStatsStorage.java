package service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class DailyStatsStorage {

    private static final String FILE_NAME = "daily_stats.txt";

    public static class DailyStats {
        public LocalDate lastDate;
        public int streak;

        public DailyStats(LocalDate lastDate, int streak) {
            this.lastDate = lastDate;
            this.streak = streak;
        }
    }

    public Map<String, DailyStats> loadAll() {
        Map<String, DailyStats> result = new HashMap<>();
        File file = new File(FILE_NAME);
        if (!file.exists()) return result;

        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\|");
                if (parts.length == 3) {
                    String userId = parts[0];
                    LocalDate date = LocalDate.parse(parts[1]);
                    int streak = Integer.parseInt(parts[2]);
                    result.put(userId, new DailyStats(date, streak));
                }
            }
        } catch (Exception e) {
            System.err.println("Ошибка загрузки daily_stats.txt: " + e.getMessage());
        }
        return result;
    }

    public synchronized void saveAll(Map<String, DailyStats> statsMap) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_NAME, StandardCharsets.UTF_8))) {
            for (Map.Entry<String, DailyStats> entry : statsMap.entrySet()) {
                DailyStats s = entry.getValue();
                writer.write(entry.getKey() + "|" + s.lastDate + "|" + s.streak);
                writer.newLine();
            }
        } catch (IOException e) {
            System.err.println("Ошибка сохранения daily_stats.txt: " + e.getMessage());
        }
    }
}