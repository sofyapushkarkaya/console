package logic;

import data.StatementData;
import model.Answer;
import model.Question;
import model.StateEmoji;
import model.Statement;
import view.BotPlatform;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BelieveGame implements Bot {
    private BotPlatform platform;
    private final Map<String, userSession> sessions = new ConcurrentHashMap<>();

    public BelieveGame(BotPlatform platform) {
        this.platform = platform;
    }

    public void setPlatform(BotPlatform platform) {
        this.platform = platform;
    }

    // Для доступа из MainTelegram
    public Map<String, userSession> getSessions() {
        return sessions;
    }

    // Обработка таймаута (вызывается из MainTelegram)
    public void handleTimeout(String userId, userSession session) {
        platform.sendMessage(userId, "Время вышло! Вы не успели ответить. Это ошибка.");
        session.setWrongStreak(session.getWrongStreak() + 1);
        session.resetTimer();

        if (session.getWrongStreak() >= 1) {
            platform.sendMessage(userId, "Вы проиграли! Игра окончена.");
            printFinalStatistics(userId, session);
            sessions.remove(userId);
            return;
        }
        session.setCurrentStatement(null);
        startNewRound(userId, session);
    }

    @Override
    public void onMessageReceived(String userId, String text) {
        userSession session = sessions.computeIfAbsent(userId, userSession::new);

        //0. по личному запросу тестировщика - обработка одного из ответов
        if (text.toLowerCase().contains("ты тварь")) {
            platform.sendMessage(userId, "Ой, ну ты чего\uD83E\uDD7A\n" +
                    "Я ведь всего лишь бот, который прикладывает все свои усилия, чтобы про меня не забыли и тебе со мной было интересно\uD83D\uDE2D Я ведь с огромной радостью выслушаю любой твой ответ, а ты почему-то со мной так поступаешь \uD83D\uDE22\n" +
                    "Давай я постараюсь стать намного лучше, а ты в ответ не будешь меня обижать, пожааааалуйста\uD83E\uDD79\n" +
                    "Я всё ещё тебя люблю и жду твоих ответов, солнышко❤\uFE0F\n");

            // Пытаемся восстановить контекст, в котором находился игрок
            restoreContext(userId, session);
            return; // Выходим, чтобы не обрабатывать это как ответ на вопрос
        }

        // 1. Выход
        if (isExitCommand(text)) {
            platform.sendMessage(userId, "Спасибо за игру! Пока!");
            sessions.remove(userId);
            return;
        }

        // 2. Справка
        if (isHelpCommand(text)) {
            String helpText = "Я - бот верю\\не верю\n\n" +
                    "ПРАВИЛА ИГРЫ:\nнужно отвечать верю или не верю\n\n" +
                    "КОМАНДЫ:\n" +
                    "\\start - начать\n" +
                    "\\help - помощь\n" +
                    "\\exit - выход\n" +
                    "\\category - сменить категорию\n" +
                    "\\stats - статистика\n" +
                    "\\restart - перезапуск\n" +
                    "\\add_fact - добавить факт";
            platform.sendMessage(userId, helpText);
            return;
        }

        // 3. Добавление факта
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

        // 4. Шаги добавления факта
        if (session.getAddFactStep() != FactStep.DO_NOTHING) {
            handleAddFactSteps(userId, text, session);
            return;
        }

        // 5. Рестарт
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

        // 6. Статистика
        if (text.equalsIgnoreCase("/stats") || text.equalsIgnoreCase("\\stats")) {
            if (session.isGameStarted()) {
                printFinalStatistics(userId, session);
            } else {
                platform.sendMessage(userId, "Вы еще не начали игру.");
            }
            return;
        }

        // 7. Смена категории
        if (isCategoryCommand(text)) {
            session.resetGame();
            platform.sendMessage(userId, "Выбери новую категорию:");
            selectCategory(userId, session);
            return;
        }

        // 8. Ожидание выбора сложности
        if (session.isAwaitingDifficultyChoice()) {
            handleDifficultyChoice(userId, text, session);
            return;
        }

        // 9. Ожидание выбора категории
        if (session.isAwaitingCategoryChoice()) {
            handleCategoryChoice(userId, text, session);
            return;
        }

        // 10. Игра не начата
        if (!session.isGameStarted()) {
            platform.sendMessage(userId, "Привет! Выбери категорию:");
            selectCategory(userId, session);
            return;
        }

        // 11. Ответ на вопрос
        handleAnswer(userId, text, session);
    }

    private boolean isExitCommand(String text) {
        return text.equalsIgnoreCase("/exit") || text.equalsIgnoreCase("\\exit")
                || text.equalsIgnoreCase("/quit") || text.equalsIgnoreCase("\\quit");
    }

    private boolean isHelpCommand(String text) {
        return text.equalsIgnoreCase("/help") || text.equalsIgnoreCase("\\help");
    }

    private boolean isCategoryCommand(String text) {
        return text.equalsIgnoreCase("/category") || text.equalsIgnoreCase("\\category");
    }

    private void selectCategory(String userId, userSession session) {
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

    private void handleCategoryChoice(String userId, String text, userSession session) {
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
            platform.sendMessage(userId, "В категории \"" + categoryName + "\" нет фактов. Выбери другую.");
            return;
        }

        session.setTempCategory(categoryName);
        session.setAwaitingCategoryChoice(false);
        session.setAwaitingDifficultyChoice(true);

        platform.sendMessage(userId, "Выберите уровень сложности (напишите номер):\n" +
                "1. Легкий (нельзя проиграть)\n" +
                "2. Средний (3 ошибки)\n" +
                "3. Сложный (1 ошибка + 15 секунд)");
    }

    private void handleDifficultyChoice(String userId, String text, userSession session) {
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

    private void handleAnswer(String userId, String text, userSession session) {
        String answer = text.trim().toLowerCase();
        boolean isCorrect;
        Statement current = session.getCurrentStatement();

        if (current == null) {
            platform.sendMessage(userId, "Ошибка: вопрос не найден. Выбери категорию заново (/category).");
            return;
        }

        if (session.isTimeOut()) {
            platform.sendMessage(userId, "⏰ Время вышло! Вы не успели ответить. Это ошибка.");
            session.setWrongStreak(session.getWrongStreak() + 1);
            session.resetTimer();
            if (checkGameOver(userId, session)) return;
            session.setCurrentStatement(null);
            startNewRound(userId, session);
            return;
        }

        if (answer.equals("сдаюсь")) {
            platform.sendMessage(userId, "Вы сдались! Игра окончена.");
            printFinalStatistics(userId, session);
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

            if (checkGameOver(userId, session)) return;
        }

        session.setCurrentStatement(null);
        startNewRound(userId, session);
    }

    private boolean checkGameOver(String userId, userSession session) {
        boolean isGameOver = false;

        if (session.getDifficulty() == Difficulty.HARD) {
            if (session.getWrongStreak() >= 1) isGameOver = true;
        } else if (session.getDifficulty() == Difficulty.NORMAL) {
            if (session.getWrongStreak() >= 3) isGameOver = true;
        }

        if (isGameOver) {
            platform.sendMessage(userId, "Вы проиграли! Игра окончена.");
            printFinalStatistics(userId, session);
            sessions.remove(userId);
        }
        return isGameOver;
    }

    private void startNewRound(String userId, userSession session) {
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

        Question question = new Question(next.getText(), List.of(ansTrue, ansFalse, ansGiveup));
        platform.sendQuestionWithButtons(userId, question);
        session.startTimer();
    }

    private void printFinalStatistics(String userId, userSession session) {
        platform.sendMessage(userId, "----------СТАТИСТИКА:");
        platform.sendMessage(userId, "У вас " + session.getCorrectAnswers() + " из "
                + session.getTotalAnswers() + " правильных ответов.");
        if (session.getTotalAnswers() > 0) {
            int percent = (int) Math.round((double) session.getCorrectAnswers()
                    / session.getTotalAnswers() * 100);
            platform.sendMessage(userId, "Точность: " + percent + "%");
        }
    }

    private void handleAddFactSteps(String userId, String text, userSession session) {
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
                    session.getTempFactText(), session.isTempIsTrue(), text.trim(), session.getTempCategory()
            );
            StatementData.addNewStatement(newStatement);
            session.setAddFactStep(FactStep.DO_NOTHING);
            session.setTempFactText(null);
            session.setTempCategory(null);
            platform.sendMessage(userId, "Факт успешно добавлен в категорию '" + newStatement.getCategory() + "'!");
        }
    }
    private void restoreContext(String userId, userSession session) {
        // 1. Если пользователь сейчас добавляет факт — напоминаем шаг
        if (session.getAddFactStep() != FactStep.DO_NOTHING) {
            switch (session.getAddFactStep()) {
                case CATEGORY:
                    selectCategory(userId, session); // Переиспользуем метод показа категорий
                    break;
                case TEXT:
                    platform.sendMessage(userId, "Шаг 2/4. Введите текст факта:");
                    break;
                case TRUTH:
                    platform.sendMessage(userId, "Шаг 3/4. Это правда или ложь?");
                    break;
                case EXPLANATION:
                    platform.sendMessage(userId, "Шаг 4/4. Введите пояснение:");
                    break;
            }
            return;
        }

        // 2. Если игрок выбирает сложность
        if (session.isAwaitingDifficultyChoice()) {
            platform.sendMessage(userId, "Выберите уровень сложности (напишите номер):\n" +
                    "1. Легкий (нельзя проиграть)\n" +
                    "2. Средний (3 ошибки)\n" +
                    "3. Сложный (1 ошибка + 15 секунд)");
            return;
        }

        // 3. Если игрок выбирает категорию
        if (session.isAwaitingCategoryChoice()) {
            selectCategory(userId, session); // Показываем список категорий заново
            return;
        }

        // 4. Если игра уже идет и есть текущий вопрос — отправляем его заново
        if (session.isGameStarted() && session.getCurrentStatement() != null) {
            Statement next = session.getCurrentStatement();
            Answer ansTrue = new Answer("Верю", StateEmoji.OK);
            Answer ansFalse = new Answer("Не верю", StateEmoji.CROSS);
            Answer ansGiveup = new Answer("Сдаюсь", StateEmoji.GIVEUP);
            Question question = new Question(next.getText(), List.of(ansTrue, ansFalse, ansGiveup));

            platform.sendQuestionWithButtons(userId, question);
            session.startTimer(); // Перезапускаем таймер для этого вопроса (если сложный уровень)
            return;
        }

        // 5. Если игра вообще не начата
        platform.sendMessage(userId, "Привет! Выбери категорию:");
        selectCategory(userId, session);
    }
}