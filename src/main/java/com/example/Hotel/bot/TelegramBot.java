package com.example.Hotel.bot;

import com.example.Hotel.Config.BotConfig;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.*;

import static com.pengrad.telegrambot.utility.kotlin.extension.TelegramAwareExtensionKt.execute;

@Component
@AllArgsConstructor
public class TelegramBot extends TelegramLongPollingBot {

    // Хранение состояния пользователя
    static Map<Long, String> userStates = new HashMap<>();
    // Хранение данных пользователя
    static Map<Long, Map<String, String>> userDataMap = new HashMap<>();


    private final BotConfig botConfig;

    @Override
    public String getBotUsername() {
        return botConfig.getBotName();
    }

    @Override
    public String getBotToken() {
        return botConfig.getToken();
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            Long chatId = update.getMessage().getChatId();
            String text = update.getMessage().getText();

            if (text.equals("/start")) {
                sendMenu(chatId);
            } else {
                // Обработка других сообщений
                SendMessage message = new SendMessage();
                message.setChatId(chatId.toString());
                message.setText("Вы написали: " + text);
                try {
                    execute(message);
                } catch (TelegramApiException e) {
                    e.printStackTrace();
                }
            }
        } else if (update.hasCallbackQuery()) {
            // Обработка нажатий на кнопки
            handleCallback(update.getCallbackQuery());
        }
    }


    private void sendMenu(Long chatId) {
        // Создание inline-клавиатуры с одной кнопкой
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton Button1 = new InlineKeyboardButton();
        Button1.setText("Создать гостя");
        Button1.setCallbackData("create_guest");

        InlineKeyboardButton Button2 = new InlineKeyboardButton();
        Button2.setText("Информация о госте");
        Button2.setCallbackData("info_guest");

        List<InlineKeyboardButton> row = List.of(
                Button1,
                Button2);
        List<List<InlineKeyboardButton>> rows = List.of(row);
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Выберите действие:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void handleCallback(CallbackQuery callbackQuery) {
        String data = callbackQuery.getData();
        Long chatId = callbackQuery.getMessage().getChatId();

        if ("create_guest".equals(data)) {
            // Действия по созданию гостя или сообщению
            sendMessage(chatId, "Вы нажали кнопку 'Создать гостя'");
            // Можно дополнительно реализовать логику создания гостя
        }if ("info_guest".equals(data)) {
            // Действия по созданию гостя или сообщению
            sendMessage(chatId, "Вы нажали кнопку 'Информация о госте'");
            // Можно дополнительно реализовать логику создания гостя
        }
    }

    private void sendMessage(Long chatId, String textToSend) {
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(String.valueOf(chatId));
        sendMessage.setText(textToSend);
        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {

        }
    }
}
