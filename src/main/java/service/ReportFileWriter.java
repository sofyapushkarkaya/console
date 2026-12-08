package service;

import model.Report;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

public class ReportFileWriter {

    private static final Path FILE_PATH = Path.of("reports.txt");

    public synchronized void saveReport(Report report) {

        String statementId = report.getStatementId() == null
                ? "Не указан"
                : report.getStatementId().toString();

        String description = report.getDescription()
                .replace("\r", " ")
                .replace("\n", " ");

        String content = """

                ==============================
                Дата: %s
                Пользователь: %s
                Тип жалобы: %s
                ID факта: %s
                Описание: %s
                ==============================
                """.formatted(
                LocalDateTime.now(),
                report.getUserId(),
                report.getType(),
                statementId,
                description
        );

        try {
            Files.writeString(
                    FILE_PATH,
                    content,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            throw new RuntimeException("Не удалось сохранить жалобу", e);
        }
    }
}