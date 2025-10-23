package com.example.Hotel.bot;

import com.example.Hotel.Config.BotConfig;
import com.example.Hotel.model.Guest;
import com.example.Hotel.service.GuestService;
import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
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

@Component
@AllArgsConstructor
public class TelegramBot extends TelegramLongPollingBot {

    // Хранение состояния пользователя
    static Map<Long, String> userStates = new HashMap<>();
    // Хранение данных пользователя
    static Map<Long, Map<String, Object>> userDataMap = new HashMap<>();

    private final BotConfig botConfig;

    @Autowired
    private GuestService guestService;  // Добавлено для сохранения в БД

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
                // Обработка ввода в зависимости от состояния
                handleUserInput(chatId, text);
            }
        } else if (update.hasCallbackQuery()) {
            // Обработка нажатий на кнопки
            handleCallback(update.getCallbackQuery());
        }
    }

    private void handleUserInput(Long chatId, String text) {
        String state = userStates.get(chatId);
        if (state == null) {
            sendMessage(chatId, "Пожалуйста, начните с /start");
            return;
        }

        userDataMap.putIfAbsent(chatId, new HashMap<>());
        Map<String, Object> userData = userDataMap.get(chatId);

        switch (state) {
            case "WAITING_FULL_NAME":
                userData.put("fullName", text);
                userStates.put(chatId, "WAITING_PASSPORT");
                sendMessage(chatId, "Номер паспорта:");
                break;
            case "WAITING_PASSPORT":
                userData.put("passport", text);
                userStates.put(chatId, "WAITING_CHECK_IN");
                sendMessage(chatId, "Дата заезда (в формате dd.MM.yyyy):");
                break;
            case "WAITING_CHECK_IN":
                userData.put("checkIn", text);
                userStates.put(chatId, "WAITING_CHECK_OUT");
                sendMessage(chatId, "Дата выезда (в формате dd.MM.yyyy):");
                break;
            case "WAITING_CHECK_OUT":
                userData.put("checkOut", text);
                userStates.put(chatId, "WAITING_ROOM_TYPE");
                sendRoomTypeMenu(chatId);
                break;
            default:
                sendMessage(chatId, "Неизвестное состояние. Начните заново с /start");
                break;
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

        List<InlineKeyboardButton> row = List.of(Button1, Button2);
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

    private void sendRoomTypeMenu(Long chatId) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton standard = new InlineKeyboardButton();
        standard.setText("Стандарт");
        standard.setCallbackData("room_standard");

        InlineKeyboardButton lux = new InlineKeyboardButton();
        lux.setText("Люкс");
        lux.setCallbackData("room_lux");

        InlineKeyboardButton premium = new InlineKeyboardButton();
        premium.setText("Премиум");
        premium.setCallbackData("room_premium");

        List<InlineKeyboardButton> row = List.of(standard, lux, premium);
        List<List<InlineKeyboardButton>> rows = List.of(row);
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Какой номер желаете:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendServicesMenu(Long chatId) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton tv = new InlineKeyboardButton();
        tv.setText("Телевизор");
        tv.setCallbackData("service_tv");

        InlineKeyboardButton fridge = new InlineKeyboardButton();
        fridge.setText("Холодильник");
        fridge.setCallbackData("service_fridge");

        InlineKeyboardButton ac = new InlineKeyboardButton();
        ac.setText("Кондиционер");
        ac.setCallbackData("service_ac");

        InlineKeyboardButton singleBed = new InlineKeyboardButton();
        singleBed.setText("Односпальная кровать");
        singleBed.setCallbackData("service_single_bed");

        InlineKeyboardButton doubleBed = new InlineKeyboardButton();
        doubleBed.setText("Двуспальная кровать");
        doubleBed.setCallbackData("service_double_bed");

        InlineKeyboardButton cleaning = new InlineKeyboardButton();
        cleaning.setText("Уборка номера");
        cleaning.setCallbackData("service_cleaning");

        InlineKeyboardButton iron = new InlineKeyboardButton();
        iron.setText("Утюг");
        iron.setCallbackData("service_iron");

        InlineKeyboardButton breakfast = new InlineKeyboardButton();
        breakfast.setText("Завтрак в постель");
        breakfast.setCallbackData("service_breakfast");

        InlineKeyboardButton noServices = new InlineKeyboardButton();
        noServices.setText("Без услуг");
        noServices.setCallbackData("service_no_services");

        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(tv, fridge, ac),
                List.of(singleBed, doubleBed),
                List.of(cleaning, iron, breakfast),
                List.of(noServices)
        );
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Дополнительные услуги:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendMoreServicesQuestion(Long chatId) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton yes = new InlineKeyboardButton();
        yes.setText("Да");
        yes.setCallbackData("more_services_yes");

        InlineKeyboardButton no = new InlineKeyboardButton();
        no.setText("Нет");
        no.setCallbackData("more_services_no");

        List<InlineKeyboardButton> row = List.of(yes, no);
        List<List<InlineKeyboardButton>> rows = List.of(row);
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Хотите выбрать ещё одну дополнительную услугу?");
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

        userDataMap.putIfAbsent(chatId, new HashMap<>());
        Map<String, Object> userData = userDataMap.get(chatId);

        if ("create_guest".equals(data)) {
            userStates.put(chatId, "WAITING_FULL_NAME");
            sendMessage(chatId, "Пожалуйста, введите ФИО:");
        } else if ("info_guest".equals(data)) {
            sendMessage(chatId, "Вы нажали кнопку 'Информация о госте'");
        } else if (data.startsWith("room_")) {
            String roomType = data.substring(5).replace("_", " ");
            userData.put("roomType", roomType);
            userStates.put(chatId, "WAITING_SERVICES");
            userData.put("services", new ArrayList<String>());
            sendServicesMenu(chatId);
        } else if (data.startsWith("service_")) {
            if ("service_no_services".equals(data)) {
                finishGuestCreation(chatId);
            } else {
                String service = data.substring(8).replace("_", " ");
                ((List<String>) userData.get("services")).add(service);
                sendMoreServicesQuestion(chatId);
            }
        } else if ("more_services_yes".equals(data)) {
            sendServicesMenu(chatId);
        } else if ("more_services_no".equals(data)) {
            finishGuestCreation(chatId);
        }
    }

    private void finishGuestCreation(Long chatId) {
        Map<String, Object> userData = userDataMap.get(chatId);
        if (userData == null) {
            sendMessage(chatId, "Ошибка: данные не найдены.");
            return;
        }

        try {
            String fullName = (String) userData.get("fullName");
            String passport = (String) userData.get("passport");
            String checkIn = (String) userData.get("checkIn");
            String checkOut = (String) userData.get("checkOut");
            String roomType = (String) userData.get("roomType");
            List<String> services = (List<String>) userData.get("services");

            // Сохранение в БД
            Guest savedGuest = guestService.saveGuest(fullName, passport, checkIn, checkOut, roomType, services);

            // Формирование и отправка карточки
            StringBuilder card = new StringBuilder();
            card.append("Карточка гостя сохранена! ID: ").append(savedGuest.getId()).append("\n");
            card.append("ФИО: ").append(fullName).append("\n");
            card.append("Номер паспорта: ").append(passport).append("\n");
            card.append("Дата заезда: ").append(checkIn).append("\n");
            card.append("Дата выезда: ").append(checkOut).append("\n");
            card.append("Тип номера: ").append(roomType).append("\n");
            card.append("Дополнительные услуги: ");
            if (services.isEmpty()) {
                card.append("Без услуг");
            } else {
                card.append(String.join(", ", services));
            }

            sendMessage(chatId, card.toString());

        } catch (Exception e) {
            sendMessage(chatId, "Ошибка при сохранении данных: " + e.getMessage());
        }

        // Очистка данных после завершения
        userStates.remove(chatId);
        userDataMap.remove(chatId);
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
