//package com.example.Hotel;
//
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Component;
//import org.telegram.telegrambots.bots.TelegramLongPollingBot;
//import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
//import org.telegram.telegrambots.meta.api.objects.Update;
//import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
//
//@Component
//public class MyBot extends TelegramLongPollingBot {
//
//    @Value("${telegram.bot.token}")
//    private String token;
//
//    @Value("${telegram.bot.username}")
//    private String username;
//
//    @Override
//    public String getBotToken() {
//        return token;
//    }
//
//    @Override
//    public String getBotUsername() {
//        return username;
//    }
//
//    @Override
//    public void onUpdateReceived(Update update) {
//        processNonCommandUpdate(update);
//    }
//
//    public void processNonCommandUpdate(Update update) {
//        if (update.hasMessage() && update.getMessage().hasText()) {
//            Long chatId = update.getMessage().getChatId();
//            String text = update.getMessage().getText();
//
//            SendMessage message = new SendMessage();
//            message.setChatId(chatId.toString());
//            message.setText("Вы написали: " + text);
//            try {
//                execute(message);
//            } catch (TelegramApiException e) {
//                e.printStackTrace();
//            }
//        }
//    }
//}