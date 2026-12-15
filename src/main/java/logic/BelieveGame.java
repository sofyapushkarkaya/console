package logic;

import data.StatementData;
import model.Answer;
import model.Question;
import model.StateEmoji;
import model.Statement;
import model.Report;
import model.ReportStep;
import service.ReportFileWriter;
import service.DailyFactManager;
import service.DailyStatsStorage;
import view.BotPlatform;
import model.CatMood;
import service.CatMoodSelector;
import service.CatImageProvider;
import service.CatService;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BelieveGame implements Bot {

    private BotPlatform platform;

    private final Map<String, UserSession> sessions = new ConcurrentHashMap<>();
    private final ReportFileWriter reportFileWriter = new ReportFileWriter();

    private final CatMoodSelector catMoodSelector = new CatMoodSelector();
    private final CatImageProvider catImageProvider = new CatImageProvider();
    private final CatService catService = new CatService();
    private final DailyFactManager dailyFactManager = new DailyFactManager();

    private final DailyStatsStorage dailyStatsStorage = new DailyStatsStorage();
    private final Map<String, DailyStatsStorage.DailyStats> dailyStats = new ConcurrentHashMap<>();

    public BelieveGame(BotPlatform platform) {
        this.platform = platform;
        dailyStats.putAll(dailyStatsStorage.loadAll());
    }

    public void setPlatform(BotPlatform platform) {
        this.platform = platform;
    }

    public Map<String, UserSession> getSessions() {
        return sessions;
    }

    private int updateDailyStats(String userId, LocalDate today) {
        DailyStatsStorage.DailyStats previousStats = dailyStats.get(userId);

        int newStreak;

        if (previousStats == null || previousStats.lastDate == null) {
            newStreak = 1;
        } else if (previousStats.lastDate.equals(today)) {
            return previousStats.streak;
        } else if (previousStats.lastDate.equals(today.minusDays(1))) {
            newStreak = previousStats.streak + 1;
        } else {
            newStreak = 1;
        }

        DailyStatsStorage.DailyStats newStats =
                new DailyStatsStorage.DailyStats(today, newStreak);

        dailyStats.put(userId, newStats);
        dailyStatsStorage.saveAll(dailyStats);

        return newStreak;
    }

    public void handleTimeout(String userId, UserSession session) {
        platform.sendMessage(userId, "Время вышло! Вы не успели ответить. Это ошибка.");

        session.setWrongStreak(session.getWrongStreak() + 1);
        session.resetTimer();
        session.incrementTotalAnswers();

        if (session.getWrongStreak() >= 1) {
            platform.sendMessage(userId, "Вы проиграли! Игра окончена.");
            printFinalStatistics(userId, session);
            sendFinalCat(userId, session);
            sessions.remove(userId);
            return;
        }

        session.setCurrentStatement(null);
        startNewRound(userId, session);
    }

    @Override
    public void onMessageReceived(String userId, String text) {
        UserSession session = sessions.computeIfAbsent(userId, UserSession::new);

        if (text.toLowerCase().contains("ты тварь")) {
            platform.sendMessage(
                    userId,
                    "Ой, ну ты чего🥺\n" +
                            "Я ведь всего лишь бот, который прикладывает все свои усилия, чтобы про меня не забыли и тебе со мной было интересно😭 Я ведь с огромной радостью выслушаю любой твой ответ, а ты почему-то со мной так поступаешь 😢\n" +
                            "Давай я постараюсь стать намного лучше, а ты в ответ не будешь меня обижать, пожааааалуйста🥹\n" +
                            "Я всё ещё тебя люблю и жду твоих ответов, солнышко❤️\n"
            );

            restoreContext(userId, session);
            return;
        }

        if (text.equalsIgnoreCase("/cancel") || text.equalsIgnoreCase("\\cancel")) {
            if (session.getReportStep() != ReportStep.DO_NOTHING) {
                clearReportSession(session);
                platform.sendMessage(userId, "Оформление жалобы отменено.");
                restoreContext(userId, session);
            } else {
                platform.sendMessage(userId, "Сейчас нет активного оформления жалобы.");
            }
            return;
        }

        if (isExitCommand(text)) {
            platform.sendMessage(userId, "Спасибо за игру! Пока!");
            sessions.remove(userId);
            return;
        }

        if (isHelpCommand(text)) {
            String helpText =
                    "Я - бот верю\\не верю\n\n" +
                            "ПРАВИЛА ИГРЫ:\n" +
                            "Нужно отвечать верю или не верю.\n\n" +
                            "КОМАНДЫ:\n" +
                            "/start - начать\n" +
                            "/daily - факт дня\n" +
                            "/help - помощь\n" +
                            "/exit - выход\n" +
                            "/category - сменить категорию\n" +
                            "/stats - статистика\n" +
                            "/restart - перезапуск\n" +
                            "/add_fact - добавить факт\n" +
                            "/report - пожаловаться\n" +
                            "/cancel - отменить действие";

            platform.sendMessage(userId, helpText);
            return;
        }

        if (text.equalsIgnoreCase("/daily") || text.equalsIgnoreCase("\\daily")) {
            LocalDate today = dailyFactManager.getCurrentDailyDate();

            // Проверяем по сохранённой статистике
            DailyStatsStorage.DailyStats stats = dailyStats.get(userId);

            if (stats != null && stats.lastDate != null && stats.lastDate.equals(today)) {
                platform.sendMessage(userId,
                        "Вы уже отвечали на факт дня сегодня! Возвращайтесь завтра после 12:00.\n" +
                                "Ваша серия: " + stats.streak + " дней подряд.");
                session.resetGame();
                session.resetStats();

                platform.sendMessage(userId, "Игра перезапущена! Выбери категорию:");
                selectCategory(userId, session);

                return;
            }

            Integer dailyId = dailyFactManager.getDailyFactId(today);
            if (dailyId == null) {
                platform.sendMessage(userId, "Нет фактов для факта дня.");
                return;
            }

            Statement dailyStatement = StatementData.getStatementById(dailyId);
            session.saveGameContext();
            session.setAwaitingCategoryChoice(false);
            session.setAwaitingDifficultyChoice(false);
            session.setAddFactStep(FactStep.DO_NOTHING);
            session.setReportStep(ReportStep.DO_NOTHING);
            session.setCurrentStatement(dailyStatement);
            session.setAnsweringDailyFact(true);
            session.resetTimer();

            Answer ansTrue = new Answer("Верю", StateEmoji.OK);
            Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);

            Question question = new Question("Факт дня:\n" + dailyStatement.getText(), List.of(ansTrue, ansFalse));
            platform.sendQuestionWithButtons(userId, question);
            return;
        }

        if (text.equalsIgnoreCase("/report") || text.equalsIgnoreCase("\\report")) {
            clearReportSession(session);
            session.setReportStep(ReportStep.CHOOSE_TYPE);
            platform.sendReportMenu(userId);
            return;
        }

        if (text.equalsIgnoreCase("/add_fact") || text.equalsIgnoreCase("\\add_fact")) {
            session.setAddFactStep(FactStep.CATEGORY);

            List<String> categories = StatementData.getAllCategories();
            StringBuilder sb = new StringBuilder("Шаг 1/4. Выберите категорию (напишите номер):\n");

            for (int i = 0; i < categories.size(); i++) {
                sb.append(i + 1).append(". ").append(categories.get(i)).append("\n");
            }

            platform.sendMessage(userId, sb.toString().trim());
            return;
        }

        if (session.getReportStep() == ReportStep.CHOOSE_TYPE) {
            handleReportTypeChoice(userId, text, session);
            return;
        }

        if (session.getReportStep() == ReportStep.ENTER_DESCRIPTION) {
            handleReportDescription(userId, text, session);
            return;
        }

        if (session.getAddFactStep() != FactStep.DO_NOTHING) {
            handleAddFactSteps(userId, text, session);
            return;
        }

        if (text.equalsIgnoreCase("/restart") || text.equalsIgnoreCase("\\restart")) {
            if (session.isGameStarted()) {
                platform.sendMessage(userId, "Игра перезапущена!");
                printFinalStatistics(userId, session);
            }

            session.resetGame();
            platform.sendMessage(userId, "Привет! Выбери категорию:");
            selectCategory(userId, session);
            return;
        }

        if (text.equalsIgnoreCase("/stats") || text.equalsIgnoreCase("\\stats")) {
            if (session.isGameStarted()) {
                printFinalStatistics(userId, session);
            } else {
                platform.sendMessage(userId, "Вы еще не начали игру.");
            }
            return;
        }

        if (isCategoryCommand(text)) {
            session.resetGame();
            platform.sendMessage(userId, "Выбери новую категорию:");
            selectCategory(userId, session);
            return;
        }

        if (session.isAwaitingDifficultyChoice()) {
            handleDifficultyChoice(userId, text, session);
            return;
        }

        if (session.isAwaitingCategoryChoice()) {
            handleCategoryChoice(userId, text, session);
            return;
        }

        if (!session.isGameStarted() && !session.isAnsweringDailyFact()) {
            platform.sendMessage(userId, "Привет! Выбери категорию:");
            selectCategory(userId, session);
            return;
        }

        handleAnswer(userId, text, session);
    }

    private void sendFinalCat(String userId, UserSession session) {
        double accuracy = 0;

        if (session.getTotalAnswers() > 0) {
            accuracy = (double) session.getCorrectAnswers()
                    / session.getTotalAnswers() * 100;
        }

        CatMood mood = catMoodSelector.getMood(accuracy);

        String imageId = catImageProvider.getImageId(mood);

        try {
            URL imageUrl = catService.getCatById(imageId);

            platform.sendPhoto(
                    userId,
                    imageUrl.toString(),
                    "Твой котик за результат игры 🐱"
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            e.printStackTrace();

        } catch (IOException e) {
            e.printStackTrace();
            platform.sendMessage(userId, "Не удалось получить котика 😿");
        }
    }

    private boolean isExitCommand(String text) {
        return text.equalsIgnoreCase("/exit")
                || text.equalsIgnoreCase("\\exit")
                || text.equalsIgnoreCase("/quit")
                || text.equalsIgnoreCase("\\quit");
    }

    private boolean isHelpCommand(String text) {
        return text.equalsIgnoreCase("/help")
                || text.equalsIgnoreCase("\\help");
    }

    private boolean isCategoryCommand(String text) {
        return text.equalsIgnoreCase("/category")
                || text.equalsIgnoreCase("\\category");
    }

    private void handleReportTypeChoice(String userId, String text, UserSession session) {
        switch (text.trim()) {
            case "1" -> startBotReport(userId, session);
            case "2" -> startFactReport(userId, session);
            default -> platform.sendMessage(
                    userId,
                    "Введите 1 для жалобы на бота или 2 для жалобы на факт."
            );
        }
    }

    private void startBotReport(String userId, UserSession session) {
        session.setReportType("BOT");
        session.setReportedStatementId(null);
        session.setReportStep(ReportStep.ENTER_DESCRIPTION);
        platform.sendMessage(userId, "Опишите проблему с ботом:");
    }

    private void startFactReport(String userId, UserSession session) {
        Statement current = session.getCurrentStatement();
        Integer currentId = session.getCurrentStatementId();

        if (current == null || currentId == null) {
            platform.sendMessage(
                    userId,
                    "Сейчас нет текущего факта. Для жалобы на факт нужно сначала начать игру и получить вопрос."
            );
            return;
        }

        session.setReportType("FACT");
        session.setReportedStatementId(currentId);
        session.setReportStep(ReportStep.ENTER_DESCRIPTION);
        platform.sendMessage(userId, "Опишите, что не так с этим фактом:");
    }

    private void handleReportDescription(String userId, String text, UserSession session) {
        if (text.trim().isEmpty()) {
            platform.sendMessage(userId, "Описание жалобы не может быть пустым.");
            return;
        }

        Report report = new Report(
                userId,
                session.getReportType(),
                session.getReportedStatementId(),
                text.trim()
        );

        try {
            reportFileWriter.saveReport(report);
            clearReportSession(session);

            platform.sendMessage(
                    userId,
                    "Спасибо! Ваша жалоба принята ❤️\n\n" +
                            "Вы можете продолжить игру или начать новую.\n" +
                            "Напишите /restart, чтобы начать заново, или /help, чтобы посмотреть команды."
            );

            restoreContext(userId, session);

        } catch (RuntimeException e) {
            platform.sendMessage(userId, "Не удалось сохранить жалобу. Попробуйте позже.");
            e.printStackTrace();
        }
    }

    private void clearReportSession(UserSession session) {
        session.setReportStep(ReportStep.DO_NOTHING);
        session.setReportType(null);
        session.setReportedStatementId(null);
    }

    public void onCallbackReceived(String userId, String callbackData) {
        UserSession session = sessions.computeIfAbsent(userId, UserSession::new);

        switch (callbackData) {
            case "report_bot" -> startBotReport(userId, session);
            case "report_fact" -> startFactReport(userId, session);
        }
    }

    private void selectCategory(String userId, UserSession session) {
        List<String> categories = StatementData.getAllCategories();

        if (categories.size() <= 1) {
            platform.sendMessage(userId, "Пока нет ни одного факта. Попробуйте позже.");
            return;
        }

        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < categories.size(); i++) {
            sb.append(i + 1).append(". ").append(categories.get(i)).append("\n");
        }

        platform.sendMessage(userId, sb.toString().trim());
        session.setAwaitingCategoryChoice(true);
    }

    private void handleCategoryChoice(String userId, String text, UserSession session) {
        List<String> categories = StatementData.getAllCategories();
        String categoryName = "Все";

        int choice;

        try {
            choice = Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            platform.sendMessage(userId, "Неверный ввод. Играю со всеми фактами.");
            choice = categories.size();
        }

        if (choice >= 1 && choice <= categories.size()) {
            categoryName = categories.get(choice - 1);
        }

        List<Integer> ids = StatementData.getStatementIdsByCategory(categoryName);

        if (ids.isEmpty()) {
            platform.sendMessage(
                    userId,
                    "В категории \"" + categoryName + "\" нет фактов. Выбери другую."
            );
            return;
        }

        session.setTempCategory(categoryName);
        session.setAwaitingCategoryChoice(false);
        session.setAwaitingDifficultyChoice(true);

        platform.sendMessage(
                userId,
                "Выберите уровень сложности (напишите номер):\n" +
                        "1. Легкий (нельзя проиграть)\n" +
                        "2. Средний (3 ошибки)\n" +
                        "3. Сложный (1 ошибка + 15 секунд)"
        );
    }

    private void handleDifficultyChoice(String userId, String text, UserSession session) {
        int choice;

        try {
            choice = Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            platform.sendMessage(userId, "Введите 1, 2 или 3:");
            return;
        }

        Difficulty diff = Difficulty.fromNumber(choice);

        if (choice < 1 || choice > 3) {
            platform.sendMessage(userId, "Вы ввели что-то странное. По умолчанию выбран средний уровень.");
        }

        session.setDifficulty(diff);
        session.setAwaitingDifficultyChoice(false);

        List<Integer> ids = StatementData.getStatementIdsByCategory(session.getTempCategory());

        session.startGame(ids);
        session.resetStats();
        session.resetTimer();

        platform.sendMessage(userId, "Сложность: " + diff.getDisplayName());
        platform.sendMessage(userId, "Отлично! Категория: " + session.getTempCategory());

        startNewRound(userId, session);
    }

    private void handleAnswer(String userId, String text, UserSession session) {
        String answer = text.trim().toLowerCase();
        boolean isCorrect;
        Statement current = session.getCurrentStatement();

        if (current == null) {
            platform.sendMessage(userId, "Ошибка: вопрос не найден. Выбери категорию заново (/category).");
            return;
        }

        if (session.isAnsweringDailyFact()) {

            if (answer.equals("сдаюсь")) {
                LocalDate today = dailyFactManager.getCurrentDailyDate();
                int streak = updateDailyStats(userId, today);

                platform.sendMessage(userId, "Вы сдались! Факт дня засчитан.");

                String correctAnswer = current.isTrue() ? "Верю" : "Не верю";

                platform.sendMessage(
                        userId,
                        "Правильный ответ: " + correctAnswer + "\n" +
                                current.getExplanation()
                );

                platform.sendMessage(
                        userId,
                        "Ваша серия: " + streak + " дней подряд!"
                );

            } else {
                boolean isCorrectDaily;

                if (answer.equals("верю")) {
                    isCorrectDaily = current.isTrue();
                } else if (answer.equals("не верю") || answer.equals("неверю")) {
                    isCorrectDaily = !current.isTrue();
                } else {
                    platform.sendMessage(
                            userId,
                            "Я не понял. Нажми «Верю», «Не верю» или «Сдаюсь»."
                    );
                    return;
                }

                LocalDate today = dailyFactManager.getCurrentDailyDate();
                int streak = updateDailyStats(userId, today);

                if (isCorrectDaily) {
                    platform.sendMessage(userId, "Верно! " + current.getExplanation());
                } else {
                    platform.sendMessage(userId, "Неверно! " + current.getExplanation());
                }

                platform.sendMessage(
                        userId,
                        "Ваша серия: " + streak + " дней подряд"
                );
            }

            // Восстанавливаем обычную игру
            if (session.restoreGameContext()) {
                platform.sendMessage(userId, "Возвращаемся к вашей обычной игре!");

                showCurrentQuestion(userId, session);

            } else {
                session.setAnsweringDailyFact(false);
                session.resetGame();

                platform.sendMessage(userId, "Привет! Выбери категорию:");
                selectCategory(userId, session);
            }

            return;
        }

        if (session.isTimeOut()) {
            platform.sendMessage(userId, "Время вышло! Вы не успели ответить. Это ошибка.");

            session.incrementTotalAnswers();
            session.setWrongStreak(session.getWrongStreak() + 1);
            session.resetTimer();

            if (checkGameOver(userId, session)) {
                return;
            }

            session.setCurrentStatement(null);
            startNewRound(userId, session);
            return;
        }

        if (answer.equals("сдаюсь")) {
            platform.sendMessage(userId, "Вы сдались! Игра окончена.");
            printFinalStatistics(userId, session);
            sendFinalCat(userId, session);
            sessions.remove(userId);
            return;
        }

        if (answer.equals("верю")) {
            isCorrect = current.isTrue();
        } else if (answer.equals("не верю") || answer.equals("неверю")) {
            isCorrect = !current.isTrue();
        } else {
            platform.sendMessage(userId, "Я не понял. Напиши 'верю' или 'не верю'.");
            return;
        }

        session.incrementTotalAnswers();

        if (isCorrect) {
            session.incrementCorrectAnswers();
            session.setWrongStreak(0);

            if (current.isTrue()) {
                platform.sendMessage(userId, "Верно! Это правда. " + current.getExplanation());
            } else {
                platform.sendMessage(userId, "Верно! Это ложь. " + current.getExplanation());
            }
        } else {
            session.setWrongStreak(session.getWrongStreak() + 1);

            if (current.isTrue()) {
                platform.sendMessage(userId, "Неверно! Это правда. " + current.getExplanation());
            } else {
                platform.sendMessage(userId, "Неверно! Это ложь. " + current.getExplanation());
            }

            if (checkGameOver(userId, session)) {
                return;
            }
        }

        session.setCurrentStatement(null);
        startNewRound(userId, session);
    }

    private boolean checkGameOver(String userId, UserSession session) {
        boolean isGameOver = false;

        if (session.getDifficulty() == Difficulty.HARD) {
            if (session.getWrongStreak() >= 1) {
                isGameOver = true;
            }
        } else if (session.getDifficulty() == Difficulty.NORMAL) {
            if (session.getWrongStreak() >= 3) {
                isGameOver = true;
            }
        }

        if (isGameOver) {
            platform.sendMessage(userId, "Вы проиграли! Игра окончена.");
            printFinalStatistics(userId, session);
            sendFinalCat(userId, session);
            sessions.remove(userId);
        }

        return isGameOver;
    }

    private void startNewRound(String userId, UserSession session) {
        if (!session.hasStatements()) {
            platform.sendMessage(userId, "Нет фактов для игры. Завершаю работу.");
            return;
        }

        Statement next = session.getNextStatement();

        if (next == null) {
            platform.sendMessage(userId, "Не удалось загрузить вопрос.");
            return;
        }

        session.setCurrentStatement(next);

        Answer ansTrue = new Answer("Верю", StateEmoji.OK);
        Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);
        Answer ansGiveup = new Answer("Сдаюсь", StateEmoji.GIVEUP);

        Question question = new Question(
                next.getText(),
                List.of(ansTrue, ansFalse, ansGiveup)
        );

        platform.sendQuestionWithButtons(userId, question);
        session.startTimer();
    }
    private void showCurrentQuestion(String userId, UserSession session) {
        Statement current = session.getCurrentStatement();

        if (current == null) {
            platform.sendMessage(userId, "Не удалось восстановить вопрос.");
            return;
        }

        Answer ansTrue = new Answer("Верю", StateEmoji.OK);
        Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);
        Answer ansGiveup = new Answer("Сдаюсь", StateEmoji.GIVEUP);

        Question question = new Question(
                current.getText(),
                List.of(ansTrue, ansFalse, ansGiveup)
        );

        platform.sendQuestionWithButtons(userId, question);
        session.startTimer();
    }

    private void printFinalStatistics(String userId, UserSession session) {
        platform.sendMessage(userId, "----------СТАТИСТИКА:");
        platform.sendMessage(
                userId,
                "У вас " + session.getCorrectAnswers() + " из " + session.getTotalAnswers() + " правильных ответов."
        );

        if (session.getTotalAnswers() > 0) {
            int percent = (int) Math.round(
                    (double) session.getCorrectAnswers() / session.getTotalAnswers() * 100
            );

            platform.sendMessage(userId, "Точность: " + percent + "%");
        }
    }

    private void handleAddFactSteps(String userId, String text, UserSession session) {
        FactStep step = session.getAddFactStep();

        if (step == FactStep.CATEGORY) {
            List<String> categories = StatementData.getAllCategories();
            int choice;

            try {
                choice = Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                platform.sendMessage(userId, "Введите номер категории:");
                return;
            }

            if (choice < 1 || choice > categories.size()) {
                platform.sendMessage(userId, "Неверный номер.");
                return;
            }

            session.setTempCategory(categories.get(choice - 1));
            session.setAddFactStep(FactStep.TEXT);
            platform.sendMessage(userId, "Шаг 2/4. Введите текст факта:");
        } else if (step == FactStep.TEXT) {
            if (text.trim().isEmpty()) {
                platform.sendMessage(userId, "Текст не может быть пустым.");
                return;
            }

            session.setTempFactText(text.trim());
            session.setAddFactStep(FactStep.TRUTH);
            platform.sendMessage(userId, "Шаг 3/4. Это правда или ложь?");
        } else if (step == FactStep.TRUTH) {
            String input = text.trim().toLowerCase();

            if (input.equals("правда") || input.equals("true")) {
                session.setTempIsTrue(true);
            } else if (input.equals("ложь") || input.equals("false")) {
                session.setTempIsTrue(false);
            } else {
                platform.sendMessage(userId, "Напишите 'правда' или 'ложь':");
                return;
            }

            session.setAddFactStep(FactStep.EXPLANATION);
            platform.sendMessage(userId, "Шаг 4/4. Введите пояснение:");
        } else if (step == FactStep.EXPLANATION) {
            if (text.trim().isEmpty()) {
                platform.sendMessage(userId, "Пояснение не может быть пустым.");
                return;
            }

            Statement newStatement = new Statement(
                    session.getTempFactText(),
                    session.isTempIsTrue(),
                    text.trim(),
                    session.getTempCategory()
            );

            StatementData.addNewStatement(newStatement);

            session.setAddFactStep(FactStep.DO_NOTHING);
            session.setTempFactText(null);
            session.setTempCategory(null);

            platform.sendMessage(
                    userId,
                    "Факт успешно добавлен в категорию '" + newStatement.getCategory() + "'!"
            );
        }
    }

    private void restoreContext(String userId, UserSession session) {
        if (session.getReportStep() == ReportStep.CHOOSE_TYPE) {
            platform.sendReportMenu(userId);
            return;
        }

        if (session.getReportStep() == ReportStep.ENTER_DESCRIPTION) {
            platform.sendMessage(
                    userId,
                    "Вы оформляете жалобу. Введите её описание или /cancel для отмены."
            );
            return;
        }

        if (session.getAddFactStep() != FactStep.DO_NOTHING) {
            switch (session.getAddFactStep()) {
                case CATEGORY -> selectCategory(userId, session);
                case TEXT -> platform.sendMessage(userId, "Шаг 2/4. Введите текст факта:");
                case TRUTH -> platform.sendMessage(userId, "Шаг 3/4. Это правда или ложь?");
                case EXPLANATION -> platform.sendMessage(userId, "Шаг 4/4. Введите пояснение:");
            }
            return;
        }

        if (session.isAwaitingDifficultyChoice()) {
            platform.sendMessage(
                    userId,
                    "Выберите уровень сложности (напишите номер):\n" +
                            "1. Легкий (нельзя проиграть)\n" +
                            "2. Средний (3 ошибки)\n" +
                            "3. Сложный (1 ошибка + 15 секунд)"
            );
            return;
        }

        if (session.isAwaitingCategoryChoice()) {
            selectCategory(userId, session);
            return;
        }

        if (session.isAnsweringDailyFact() && session.getCurrentStatement() != null) {
            Statement next = session.getCurrentStatement();

            Answer ansTrue = new Answer("Верю", StateEmoji.OK);
            Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);

            Question question = new Question("Факт дня:\n" + next.getText(), List.of(ansTrue, ansFalse));
            platform.sendQuestionWithButtons(userId, question);
            return;
        }

        if (session.isGameStarted() && session.getCurrentStatement() != null) {
            Statement next = session.getCurrentStatement();

            Answer ansTrue = new Answer("Верю", StateEmoji.OK);
            Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);
            Answer ansGiveup = new Answer("Сдаюсь", StateEmoji.GIVEUP);

            Question question = new Question(
                    next.getText(),
                    List.of(ansTrue, ansFalse, ansGiveup)
            );

            platform.sendQuestionWithButtons(userId, question);
            session.startTimer();
            return;
        }

        platform.sendMessage(userId, "Привет! Выбери категорию:");
        selectCategory(userId, session);
    }
}