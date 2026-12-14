package view;

import logic.BelieveGame;
import model.Answer;
import model.Question;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;

import java.util.ArrayList;
import java.util.List;

public class TelegramPlatform extends TelegramLongPollingBot implements BotPlatform {

    private final BelieveGame game;
    private final String botUsername;

    public TelegramPlatform(BelieveGame game, String botUsername) {
        this.game = game;
        this.botUsername = botUsername;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public String getBotToken() {
        String token = System.getenv("BOT_TOKEN");
        if (token == null || token.isEmpty()) {
            throw new IllegalStateException("Не задана переменная окружения BOT_TOKEN! Настройте её в Run Configuration.");
        }
        return token;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String userId = update.getMessage().getChatId().toString();
            String text = update.getMessage().getText();

            //соо
            System.out.println("👤 [Входящее] User " + userId + ": " + text);

            game.onMessageReceived(userId, text);
        }
        else if (update.hasCallbackQuery()) {
            String userId = update.getCallbackQuery()
                    .getMessage()
                    .getChatId()
                    .toString();

            String callbackData = update.getCallbackQuery().getData();

            System.out.println(
                    "👆 [Кнопка] User " + userId + ": " + callbackData
            );

            try {
                execute(new AnswerCallbackQuery(
                        update.getCallbackQuery().getId()
                ));
            } catch (TelegramApiException e) {
                e.printStackTrace();
            }

            if (callbackData.startsWith("answer_")) {
                String answer = callbackData.replace("answer_", "");
                game.onMessageReceived(userId, answer);
            } else {
                game.onCallbackReceived(userId, callbackData);
            }
        }
    }

    public void sendReportMenu(String userId) {

        SendMessage message = new SendMessage();

        message.setChatId(userId);
        message.setText("На что вы хотите пожаловаться?");

        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();

        InlineKeyboardButton botButton = new InlineKeyboardButton();
        botButton.setText("🤖 Пожаловаться на бота");
        botButton.setCallbackData("report_bot");

        InlineKeyboardButton factButton = new InlineKeyboardButton();
        factButton.setText("📚 Пожаловаться на факт");
        factButton.setCallbackData("report_fact");

        keyboard.setKeyboard(List.of(
                List.of(botButton),
                List.of(factButton)
        ));

        message.setReplyMarkup(keyboard);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendMessage(String userId, String text) {
        // лог исходящего соо
        System.out.println("БОТ___ [Бот -> " + userId + "]: " + text);

        SendMessage message = new SendMessage();
        message.setChatId(userId);
        message.setText(text);
        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendPhoto(String userId, String photoUrl, String caption) {
        SendPhoto photo = new SendPhoto();

        photo.setChatId(userId);
        photo.setPhoto(new InputFile(photoUrl));
        photo.setCaption(caption);

        try {
            execute(photo);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendQuestionWithButtons(String userId, Question question) {
        //лог вопроса с кнопками
        System.out.println("БОТ___[Вопрос -> " + userId + "]: " + question.question());

        SendMessage message = new SendMessage();
        message.setChatId(userId);
        message.setText(question.question());

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();

        for (Answer ans : question.answers()) {
            InlineKeyboardButton btn = new InlineKeyboardButton();

            btn.setText(ans.emoji().getEmoji() + " " + ans.answer());
            btn.setCallbackData("answer_" + ans.answer().toLowerCase());

            row.add(btn);
        }

        rows.add(row);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}