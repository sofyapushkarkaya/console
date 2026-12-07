package view;

import model.Answer;
import model.Question;

public class LocalChatPlatform implements BotPlatform {

    @Override
    public void sendMessage(String userId, String text) {
        System.out.println("[Бот -> " + userId + "]: " + text);
    }

    @Override
    public void sendQuestionWithButtons(String userId, Question question) {
        // выводим сам вопрос
        sendMessage(userId, question.question());

        // выводим варианты ответов (имитация кнопок в консоли)
        System.out.print("[Варианты ответа: ");
        for (int i = 0; i < question.answers().size(); i++) {
            Answer ans = question.answers().get(i);
            // можно выводить просто текст ответа, например: "Верю", "Не верю"
            System.out.print("\"" + ans.answer() + "\"");

            // ставим запятую между вариантами, но не после последнего
            if (i < question.answers().size() - 1) {
                System.out.print(", ");
            }
        }
        System.out.println("]");
    }
    @Override
    public void sendReportMenu(String userId) {
        sendMessage(userId,
                "На что хотите пожаловаться?\n" +
                        "1. Пожаловаться на бота\n" +
                        "2. Пожаловаться на факт");
    }

    @Override
    public void sendPhoto(String userId, String photoUrl, String caption) {
        System.out.println("[Котик для " + userId + "] " + photoUrl);
    }
}