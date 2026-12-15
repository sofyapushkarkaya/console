
import logic.BelieveGame;
import model.Question;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import view.BotPlatform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class FakeBotPlatform implements BotPlatform {

    public List<String> messages = new CopyOnWriteArrayList<>();
    public List<Question> questions = new CopyOnWriteArrayList<>();

    @Override
    public void sendMessage(String userId, String text) {
        messages.add(userId + ": " + text);
    }

    @Override
    public void sendQuestionWithButtons(String userId, Question question) {
        questions.add(question);
        messages.add(userId + ": " + question.question());
    }

    @Override
    public void sendReportMenu(String userId) {
        messages.add(userId + ": меню жалоб");
    }

    @Override
    public void sendPhoto(String userId, String photoUrl, String caption) {
        messages.add(userId + ": " + caption + " " + photoUrl);
    }

    public boolean hasMessageContaining(String text) {
        return messages.stream().anyMatch(m -> m.contains(text));
    }
}

public class BelieveGameTest {

    private BelieveGame game;
    private FakeBotPlatform fakePlatform;

    @BeforeEach
    public void setUp() {
        fakePlatform = new FakeBotPlatform();
        game = new BelieveGame(fakePlatform);
    }

    // Добавление нового факта
    @Test
    public void testAddFact() {
        game.onMessageReceived("User1", "/add_fact");

        game.onMessageReceived("User1", "1");
        game.onMessageReceived("User1", "Новый факт про животных");
        game.onMessageReceived("User1", "правда");
        game.onMessageReceived("User1", "Это пояснение");

        assertTrue(
                fakePlatform.hasMessageContaining("Факт успешно добавлен"),
                "Бот должен подтвердить добавление факта"
        );
    }

    // Проверка команды помощи
    @Test
    public void testHelpCommand() {
        game.onMessageReceived("User1", "/help");

        assertTrue(
                fakePlatform.hasMessageContaining("ПРАВИЛА ИГРЫ"),
                "Бот должен показать правила игры"
        );
    }

    // Перезапуск игры
    @Test
    public void testRestartCommand() {
        game.onMessageReceived("User1", "привет");
        game.onMessageReceived("User1", "1"); // Выбор категории
        game.onMessageReceived("User1", "2"); // Выбор сложности

        assertFalse(
                fakePlatform.questions.isEmpty(),
                "Перед перезапуском должен появиться вопрос"
        );

        game.onMessageReceived("User1", "верю");
        game.onMessageReceived("User1", "/restart");

        assertTrue(
                fakePlatform.hasMessageContaining("Игра перезапущена")
                        || fakePlatform.hasMessageContaining("Выбери новую категорию")
                        || fakePlatform.hasMessageContaining("Выбери категорию"),
                "Бот должен предложить перезапустить игру"
        );
    }

    // Проверка статистики
    @Test
    public void testStatsCommand() {
        game.onMessageReceived("User1", "привет");
        game.onMessageReceived("User1", "1"); // Выбор категории
        game.onMessageReceived("User1", "2"); // Выбор сложности

        assertFalse(
                fakePlatform.questions.isEmpty(),
                "Игра должна начаться и отправить вопрос"
        );

        game.onMessageReceived("User1", "верю");
        game.onMessageReceived("User1", "/stats");

        assertTrue(
                fakePlatform.hasMessageContaining("----------СТАТИСТИКА"),
                "Должна выводиться статистика"
        );
    }

    // Проверка отправки вопроса с кнопками
    @Test
    public void testQuestionWithButtonsIsSent() {
        game.onMessageReceived("User1", "привет");
        game.onMessageReceived("User1", "1"); // Выбор категории
        game.onMessageReceived("User1", "2"); // Выбор сложности

        assertFalse(
                fakePlatform.questions.isEmpty(),
                "Бот должен отправить вопрос после выбора сложности"
        );

        Question lastQuestion = fakePlatform.questions.get(
                fakePlatform.questions.size() - 1
        );

        assertNotNull(
                lastQuestion.question(),
                "У вопроса должен быть текст"
        );

        assertEquals(
                3,
                lastQuestion.answers().size(),
                "Должно быть 3 варианта ответа"
        );
    }

    // Проверка одновременного добавления фактов
    @Test
    public void testConcurrentAddFact() throws InterruptedException {

        Thread t1 = new Thread(() -> {
            game.onMessageReceived("User1", "/add_fact");
            game.onMessageReceived("User1", "1");
            game.onMessageReceived("User1", "Факт 1");
            game.onMessageReceived("User1", "правда");
            game.onMessageReceived("User1", "Пояснение 1");
        });

        Thread t2 = new Thread(() -> {
            game.onMessageReceived("User2", "/add_fact");
            game.onMessageReceived("User2", "1");
            game.onMessageReceived("User2", "Факт 2");
            game.onMessageReceived("User2", "ложь");
            game.onMessageReceived("User2", "Пояснение 2");
        });

        t1.start();
        t2.start();

        t1.join();
        t2.join();

        assertTrue(
                fakePlatform.hasMessageContaining("Факт успешно добавлен"),
                "Хотя бы один факт должен быть успешно добавлен"
        );
    }
}
