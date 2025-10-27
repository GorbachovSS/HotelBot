package com.example.Hotel.bot;

import com.example.Hotel.Config.BotConfig;
import com.example.Hotel.model.*;
import com.example.Hotel.repository.RoomSubtypeRepository;
import com.example.Hotel.service.*;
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
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;

@Component
@AllArgsConstructor
public class TelegramBot extends TelegramLongPollingBot {

    static Map<Long, String> userStates = new HashMap<>();
    static Map<Long, Map<String, Object>> userDataMap = new HashMap<>();

    private final BotConfig botConfig;

    @Autowired
    private GuestService guestService;
    @Autowired
    private RoomService roomService;
    @Autowired
    private AmenityService amenityService;
    @Autowired
    private RoomSubtypeRepository roomSubtypeRepository;

    private static final Pattern PASSPORT_PATTERN = Pattern.compile("\\d{10}");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(\\+7|8)\\d{10}$");
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd.MM.yyyy");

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
                handleUserInput(chatId, text);
            }
        } else if (update.hasCallbackQuery()) {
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
                if (text.trim().isEmpty() || !text.matches(".*[a-zA-Zа-яА-Я].*")) {
                    sendMessage(chatId, "ФИО введено некорректно. Пример: Иванов Иван Иванович. Попробуйте снова:");
                    return;
                }
                userData.put("fullName", text);
                userStates.put(chatId, "WAITING_PASSPORT");
                sendMessage(chatId, "Номер паспорта (10 цифр):");
                break;
            case "WAITING_PASSPORT":
                if (!PASSPORT_PATTERN.matcher(text).matches()) {
                    sendMessage(chatId, "Номер паспорта должен состоять из 10 цифр. Пример: 1234567890. Попробуйте снова:");
                    return;
                }
                userData.put("passport", text);
                userStates.put(chatId, "WAITING_PHONE");
                sendMessage(chatId, "Телефон (опционально, формат: +71234567890 или 81234567890):");
                break;
            case "WAITING_PHONE":
                if (!text.isEmpty() && !PHONE_PATTERN.matcher(text).matches()) {
                    sendMessage(chatId, "Телефон введён некорректно. Пример: +71234567890 или 81234567890. Попробуйте снова:");
                    return;
                }
                userData.put("phone", text.isEmpty() ? null : text);
                userStates.put(chatId, "WAITING_CHECK_IN");
                sendMessage(chatId, "Дата заезда. Пример(01.01.2023):");
                break;
            case "WAITING_CHECK_IN":
                if (!isValidDate(text)) {
                    sendMessage(chatId, "Дата заезда введена некорректно. Пример: 01.01.2023. Попробуйте снова:");
                    return;
                }
                userData.put("checkIn", text);
                userStates.put(chatId, "WAITING_CHECK_OUT");
                sendMessage(chatId, "Дата выезда. Пример(01.01.2023):");
                break;
            case "WAITING_CHECK_OUT":
                if (!isValidDate(text)) {
                    sendMessage(chatId, "Дата выезда введена некорректно. Пример: 05.01.2023. Попробуйте снова:");
                    return;
                }
                userData.put("checkOut", text);
                userStates.put(chatId, "WAITING_ROOM_TYPE");
                sendRoomTypeMenu(chatId);
                break;
            case "WAITING_ROOM_TYPE":
                // Переотправляем меню для выбора типа комнаты
                sendRoomTypeMenu(chatId);
                return;
            case "WAITING_ROOM_SUBTYPE":
                // Переотправляем меню для подтипа (нужен roomTypeId из userData)
                Long roomTypeId = (Long) userData.get("roomTypeId");
                if (roomTypeId != null) {
                    sendRoomSubtypeMenu(chatId, roomTypeId);
                } else {
                    sendMessage(chatId, "Ошибка состояния. Начните заново с /start.");
                    resetUser(chatId);
                }
                return;
            case "WAITING_ROOM":
                // Переотправляем меню для номеров (нужны roomTypeId и roomSubtypeId)
                Long rtId = (Long) userData.get("roomTypeId");
                Long rsId = (Long) userData.get("roomSubtypeId");
                if (rtId != null && rsId != null) {
                    sendAvailableRoomsMenu(chatId, rtId, rsId);
                } else {
                    sendMessage(chatId, "Ошибка состояния. Начните заново с /start.");
                    resetUser(chatId);
                }
                return;
            case "WAITING_AMENITIES":
                // Переотправляем меню для услуг
                sendAmenitiesMenu(chatId);
                return;
            case "WAITING_SEARCH_TYPE":
                // Переотправляем меню для типа поиска
                sendSearchMenu(chatId);
                return;
            case "WAITING_SEARCH_QUERY":
                if (text.trim().isEmpty()) {
                    sendMessage(chatId, "Запрос не может быть пустым. Пример: Иванов или 1234567890. Попробуйте снова:");
                    return;
                }
                userData.put("searchQuery", text);
                performSearch(chatId);
                break;
            default:
                sendMessage(chatId, "Неизвестное состояние. Начните заново с /start");
                break;
        }
    }

    private void resetUser(Long chatId) {
        userStates.remove(chatId);
        userDataMap.remove(chatId);
    }

    private boolean isValidDate(String dateStr) {
        try {
            DATE_FORMAT.setLenient(false);
            DATE_FORMAT.parse(dateStr);
            return true;
        } catch (ParseException e) {
            return false;
        }
    }

    private void sendMenu(Long chatId) {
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
        List<RoomType> types = roomService.getAllRoomTypes();
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (RoomType type : types) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(type.getName());
            button.setCallbackData("room_type_" + type.getId());
            rows.add(List.of(button));
        }
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Пожалуйста, выберите тип комнаты:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendRoomSubtypeMenu(Long chatId, Long roomTypeId) {
        List<RoomSubtype> subtypes = roomSubtypeRepository.findByRoomTypeId(roomTypeId);
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (RoomSubtype subtype : subtypes) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(subtype.getTypeName());  // Исправлено: getTypeName()
            button.setCallbackData("room_subtype_" + subtype.getId());
            rows.add(List.of(button));
        }
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Пожалуйста, выберите подтип комнаты:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendAvailableRoomsMenu(Long chatId, Long roomTypeId, Long roomSubtypeId) {
        List<Room> rooms = roomService.getAvailableRooms(roomTypeId, roomSubtypeId);
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (Room room : rooms) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText("Номер " + room.getRoomNumber());
            button.setCallbackData("room_" + room.getRoomNumber());
            rows.add(List.of(button));
        }
        InlineKeyboardButton noRoomButton = new InlineKeyboardButton();
        noRoomButton.setText("Без номера");
        noRoomButton.setCallbackData("room_none");
        rows.add(List.of(noRoomButton));
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Пожалуйста, выберите номер:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendAmenitiesMenu(Long chatId) {
        List<Amenity> amenities = amenityService.getAllAmenities();
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (Amenity amenity : amenities) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(amenity.getName());
            button.setCallbackData("amenity_" + amenity.getId());
            rows.add(List.of(button));
        }
        InlineKeyboardButton noAmenitiesButton = new InlineKeyboardButton();
        noAmenitiesButton.setText("Без услуг");
        noAmenitiesButton.setCallbackData("amenity_no_amenities");
        rows.add(List.of(noAmenitiesButton));
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Пожалуйста, выберите дополнительные услуги:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendMoreAmenitiesQuestion(Long chatId) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton yes = new InlineKeyboardButton();
        yes.setText("Да");
        yes.setCallbackData("more_amenities_yes");

        InlineKeyboardButton no = new InlineKeyboardButton();
        no.setText("Нет");
        no.setCallbackData("more_amenities_no");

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

    private void sendSearchMenu(Long chatId) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();

        InlineKeyboardButton name = new InlineKeyboardButton();
        name.setText("По имени");
        name.setCallbackData("search_name");

        InlineKeyboardButton passport = new InlineKeyboardButton();
        passport.setText("По паспорту");
        passport.setCallbackData("search_passport");

        InlineKeyboardButton service = new InlineKeyboardButton();
        service.setText("По услуге");
        service.setCallbackData("search_service");

        List<InlineKeyboardButton> row = List.of(name, passport, service);
        List<List<InlineKeyboardButton>> rows = List.of(row);
        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Пожалуйста, выберите тип поиска:");
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendAmenitiesSelectionMenu(Long chatId) {
        List<Amenity> amenities = amenityService.getAllAmenities();
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        // Вертикальный список услуг
        for (Amenity amenity : amenities) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(amenity.getName());  // Например, "Завтрак", "Парковка", "Спа"
            button.setCallbackData("select_amenity_" + amenity.getId());
            rows.add(List.of(button));  // Каждая в отдельной строке для вертикального вида
        }

        // Кнопка "Без услуг" – теперь выполняет поиск гостей без услуг
        InlineKeyboardButton noAmenityButton = new InlineKeyboardButton();
        noAmenityButton.setText("Без услуг");
        noAmenityButton.setCallbackData("search_no_amenity");

        rows.add(List.of(noAmenityButton));

        keyboardMarkup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText("Выберите услугу для поиска гостей:");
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
            userStates.put(chatId, "WAITING_SEARCH_TYPE");
            sendSearchMenu(chatId);
        } else if (data.startsWith("room_type_")) {
            Long roomTypeId = Long.parseLong(data.substring(10));
            userData.put("roomTypeId", roomTypeId);
            userStates.put(chatId, "WAITING_ROOM_SUBTYPE");
            sendRoomSubtypeMenu(chatId, roomTypeId);
        } else if (data.startsWith("room_subtype_")) {
            Long roomSubtypeId = Long.parseLong(data.substring(13));
            userData.put("roomSubtypeId", roomSubtypeId);
            userStates.put(chatId, "WAITING_ROOM");
            sendAvailableRoomsMenu(chatId, (Long) userData.get("roomTypeId"), roomSubtypeId);
        } else if (data.startsWith("room_")) {
            String roomNumber = "room_none".equals(data) ? null : data.substring(5);
            userData.put("roomNumber", roomNumber);
            userStates.put(chatId, "WAITING_AMENITIES");
            userData.put("amenityIds", new ArrayList<Long>());
            sendAmenitiesMenu(chatId);
        } else if (data.startsWith("amenity_")) {
            if ("amenity_no_amenities".equals(data)) {
                finishGuestCreation(chatId);
            } else {
                Long amenityId = Long.parseLong(data.substring(8));
                ((List<Long>) userData.get("amenityIds")).add(amenityId);
                sendMoreAmenitiesQuestion(chatId);
            }
        } else if ("more_amenities_yes".equals(data)) {
            sendAmenitiesMenu(chatId);
        } else if ("more_amenities_no".equals(data)) {
            finishGuestCreation(chatId);
        } else if (data.startsWith("search_")) {
            if ("search_service".equals(data)) {
                sendAmenitiesSelectionMenu(chatId);
            } else {
                userData.put("searchType", data.substring(7));
                userStates.put(chatId, "WAITING_SEARCH_QUERY");
                sendMessage(chatId, "Введите запрос:");
            }
        } else if (data.startsWith("select_amenity_")) {
            Long amenityId = Long.parseLong(data.substring(15));
            performAmenitySearch(chatId, amenityId);
        } else if ("search_no_amenity".equals(data)) {
            performNoAmenitySearch(chatId);
        }
    }

    private void finishGuestCreation(Long chatId) {
        Map<String, Object> userData = userDataMap.get(chatId);
        try {
            String fullName = (String) userData.get("fullName");
            String passport = (String) userData.get("passport");
            String phone = (String) userData.get("phone");
            String checkIn = (String) userData.get("checkIn");
            String checkOut = (String) userData.get("checkOut");
            Long roomTypeId = (Long) userData.get("roomTypeId");
            Long roomSubtypeId = (Long) userData.get("roomSubtypeId");
            String roomNumber = (String) userData.get("roomNumber");
            List<Long> amenityIds = (List<Long>) userData.get("amenityIds");

            Guest savedGuest = guestService.saveGuest(fullName, passport, phone, checkIn, checkOut, roomTypeId, roomSubtypeId, roomNumber, amenityIds);
            String card = guestService.formatGuestCard(savedGuest);
            sendMessage(chatId, card);
        } catch (Exception e) {
            sendMessage(chatId, "Ошибка: " + e.getMessage());
        }
        userStates.remove(chatId);
        userDataMap.remove(chatId);
    }

    @Transactional(readOnly = true)
    public void performSearch(Long chatId) {
        Map<String, Object> userData = userDataMap.get(chatId);
        String searchType = (String) userData.get("searchType");
        String query = (String) userData.get("searchQuery");
        List<Guest> guests = new ArrayList<>();
        try {
            switch (searchType) {
                case "name":
                    guests = guestService.findGuestsByName(query);
                    break;
                case "passport":
                    guests = guestService.findGuestsByPassport(query);
                    break;
                default:
                    sendMessage(chatId, "Неизвестный тип поиска.");
                    return;
            }
            if (guests.isEmpty()) {
                sendMessage(chatId, "Гости не найдены.");
            } else {
                for (Guest guest : guests) {
                    sendMessage(chatId, guestService.formatGuestCard(guest));
                }
            }
        } catch (Exception e) {
            sendMessage(chatId, "Ошибка поиска: " + e.getMessage());
        }
        userStates.remove(chatId);
        userDataMap.remove(chatId);
    }

    @Transactional(readOnly = true)
    private void performAmenitySearch(Long chatId, Long amenityId) {
        try {
            List<Guest> guests = guestService.findGuestsByAmenityId(amenityId);
            if (guests.isEmpty()) {
                sendMessage(chatId, "Гости с такой услугой не найдены.");
            } else {
                for (Guest guest : guests) {
                    sendMessage(chatId, guestService.formatGuestCard(guest));
                }
            }
        } catch (Exception e) {
            sendMessage(chatId, "Ошибка поиска: " + e.getMessage());
        }
        userStates.remove(chatId);
        userDataMap.remove(chatId);
    }

    @Transactional(readOnly = true)
    private void performNoAmenitySearch(Long chatId) {
        try {
            List<Guest> guests = guestService.findGuestsWithNoAmenities();
            if (guests.isEmpty()) {
                sendMessage(chatId, "Гости без услуг не найдены.");
            } else {
                for (Guest guest : guests) {
                    sendMessage(chatId, guestService.formatGuestCard(guest));
                }
            }
        } catch (Exception e) {
            sendMessage(chatId, "Ошибка поиска: " + e.getMessage());
        }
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



//package com.example.Hotel.bot;
//
//import com.example.Hotel.Config.BotConfig;
//import com.example.Hotel.model.*;
//import com.example.Hotel.repository.RoomSubtypeRepository;
//import com.example.Hotel.service.*;
//import lombok.AllArgsConstructor;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Component;
//import org.telegram.telegrambots.bots.TelegramLongPollingBot;
//import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
//import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
//import org.telegram.telegrambots.meta.api.objects.Message;
//import org.telegram.telegrambots.meta.api.objects.Update;
//import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
//import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
//import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.text.ParseException;
//import java.text.SimpleDateFormat;
//import java.util.*;
//import java.util.regex.Pattern;
//
//@Component
//@AllArgsConstructor
//public class TelegramBot extends TelegramLongPollingBot {
//
//    static Map<Long, String> userStates = new HashMap<>();
//    static Map<Long, Map<String, Object>> userDataMap = new HashMap<>();
//
//    private final BotConfig botConfig;
//
//    @Autowired
//    private GuestService guestService;
//    @Autowired
//    private RoomService roomService;
//    @Autowired
//    private AmenityService amenityService;
//    @Autowired
//    private RoomSubtypeRepository roomSubtypeRepository;
//
//    private static final Pattern PASSPORT_PATTERN = Pattern.compile("\\d{10}");
//    private static final Pattern PHONE_PATTERN = Pattern.compile("^(\\+7|8)\\d{10}$");
//    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd.MM.yyyy");
//
//    @Override
//    public String getBotUsername() {
//        return botConfig.getBotName();
//    }
//
//    @Override
//    public String getBotToken() {
//        return botConfig.getToken();
//    }
//
//    @Override
//    public void onUpdateReceived(Update update) {
//        if (update.hasMessage() && update.getMessage().hasText()) {
//            Long chatId = update.getMessage().getChatId();
//            String text = update.getMessage().getText();
//
//            if (text.equals("/start")) {
//                sendMenu(chatId);
//            } else {
//                handleUserInput(chatId, text);
//            }
//        } else if (update.hasCallbackQuery()) {
//            handleCallback(update.getCallbackQuery());
//        }
//    }
//
//    private void handleUserInput(Long chatId, String text) {
//        String state = userStates.get(chatId);
//        if (state == null) {
//            sendMessage(chatId, "Пожалуйста, начните с /start");
//            return;
//        }
//
//        userDataMap.putIfAbsent(chatId, new HashMap<>());
//        Map<String, Object> userData = userDataMap.get(chatId);
//
//        switch (state) {
//            case "WAITING_FULL_NAME":
//                if (text.trim().isEmpty() || !text.matches(".*[a-zA-Zа-яА-Я].*")) {
//                    sendMessage(chatId, "ФИО введено некорректно. Пример: Иванов Иван Иванович. Попробуйте снова:");
//                    return;
//                }
//                userData.put("fullName", text);
//                userStates.put(chatId, "WAITING_PASSPORT");
//                sendMessage(chatId, "Номер паспорта (10 цифр):");
//                break;
//            case "WAITING_PASSPORT":
//                if (!PASSPORT_PATTERN.matcher(text).matches()) {
//                    sendMessage(chatId, "Номер паспорта должен состоять из 10 цифр. Пример: 1234567890. Попробуйте снова:");
//                    return;
//                }
//                userData.put("passport", text);
//                userStates.put(chatId, "WAITING_PHONE");
//                sendMessage(chatId, "Телефон (опционально, формат: +71234567890 или 81234567890):");
//                break;
//            case "WAITING_PHONE":
//                if (!text.isEmpty() && !PHONE_PATTERN.matcher(text).matches()) {
//                    sendMessage(chatId, "Телефон введён некорректно. Пример: +71234567890 или 81234567890. Попробуйте снова:");
//                    return;
//                }
//                userData.put("phone", text.isEmpty() ? null : text);
//                userStates.put(chatId, "WAITING_CHECK_IN");
//                sendMessage(chatId, "Дата заезда. Пример(01.01.2023):");
//                break;
//            case "WAITING_CHECK_IN":
//                if (!isValidDate(text)) {
//                    sendMessage(chatId, "Дата заезда введена некорректно. Пример: 01.01.2023. Попробуйте снова:");
//                    return;
//                }
//                userData.put("checkIn", text);
//                userStates.put(chatId, "WAITING_CHECK_OUT");
//                sendMessage(chatId, "Дата выезда. Пример(01.01.2023):");
//                break;
//            case "WAITING_CHECK_OUT":
//                if (!isValidDate(text)) {
//                    sendMessage(chatId, "Дата выезда введена некорректно. Пример: 05.01.2023. Попробуйте снова:");
//                    return;
//                }
//                userData.put("checkOut", text);
//                userStates.put(chatId, "WAITING_ROOM_TYPE");
//                sendRoomTypeMenu(chatId);
//                break;
//            case "WAITING_ROOM_TYPE":
//                // Переотправляем меню для выбора типа комнаты
//                sendRoomTypeMenu(chatId);
//                return;
//            case "WAITING_ROOM_SUBTYPE":
//                // Переотправляем меню для подтипа (нужен roomTypeId из userData)
//                Long roomTypeId = (Long) userData.get("roomTypeId");
//                if (roomTypeId != null) {
//                    sendRoomSubtypeMenu(chatId, roomTypeId);
//                } else {
//                    sendMessage(chatId, "Ошибка состояния. Начните заново с /start.");
//                    resetUser(chatId);
//                }
//                return;
//            case "WAITING_ROOM":
//                // Переотправляем меню для номеров (нужны roomTypeId и roomSubtypeId)
//                Long rtId = (Long) userData.get("roomTypeId");
//                Long rsId = (Long) userData.get("roomSubtypeId");
//                if (rtId != null && rsId != null) {
//                    sendAvailableRoomsMenu(chatId, rtId, rsId);
//                } else {
//                    sendMessage(chatId, "Ошибка состояния. Начните заново с /start.");
//                    resetUser(chatId);
//                }
//                return;
//            case "WAITING_AMENITIES":
//                // Переотправляем меню для услуг
//                sendAmenitiesMenu(chatId);
//                return;
//            case "WAITING_SEARCH_TYPE":
//                // Переотправляем меню для типа поиска
//                sendSearchMenu(chatId);
//                return;
//            case "WAITING_SEARCH_QUERY":
//                if (text.trim().isEmpty()) {
//                    sendMessage(chatId, "Запрос не может быть пустым. Пример: Иванов или 1234567890. Попробуйте снова:");
//                    return;
//                }
//                userData.put("searchQuery", text);
//                performSearch(chatId);
//                break;
//            default:
//                sendMessage(chatId, "Неизвестное состояние. Начните заново с /start");
//                break;
//        }
//    }
//
//    private void resetUser(Long chatId) {
//        userStates.remove(chatId);
//        userDataMap.remove(chatId);
//    }
//
//    private boolean isValidDate(String dateStr) {
//        try {
//            DATE_FORMAT.setLenient(false);
//            DATE_FORMAT.parse(dateStr);
//            return true;
//        } catch (ParseException e) {
//            return false;
//        }
//    }
//
//    private void sendMenu(Long chatId) {
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//
//        InlineKeyboardButton Button1 = new InlineKeyboardButton();
//        Button1.setText("Создать гостя");
//        Button1.setCallbackData("create_guest");
//
//        InlineKeyboardButton Button2 = new InlineKeyboardButton();
//        Button2.setText("Информация о госте");
//        Button2.setCallbackData("info_guest");
//
//        List<InlineKeyboardButton> row = List.of(Button1, Button2);
//        List<List<InlineKeyboardButton>> rows = List.of(row);
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Выберите действие:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendRoomTypeMenu(Long chatId) {
//        List<RoomType> types = roomService.getAllRoomTypes();
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
//        for (RoomType type : types) {
//            InlineKeyboardButton button = new InlineKeyboardButton();
//            button.setText(type.getName());
//            button.setCallbackData("room_type_" + type.getId());
//            rows.add(List.of(button));
//        }
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Пожалуйста, выберите тип комнаты:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendRoomSubtypeMenu(Long chatId, Long roomTypeId) {
//        List<RoomSubtype> subtypes = roomSubtypeRepository.findByRoomTypeId(roomTypeId);
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
//        for (RoomSubtype subtype : subtypes) {
//            InlineKeyboardButton button = new InlineKeyboardButton();
//            button.setText(subtype.getTypeName());  // Исправлено: getTypeName()
//            button.setCallbackData("room_subtype_" + subtype.getId());
//            rows.add(List.of(button));
//        }
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Пожалуйста, выберите подтип комнаты:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendAvailableRoomsMenu(Long chatId, Long roomTypeId, Long roomSubtypeId) {
//        List<Room> rooms = roomService.getAvailableRooms(roomTypeId, roomSubtypeId);
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
//        for (Room room : rooms) {
//            InlineKeyboardButton button = new InlineKeyboardButton();
//            button.setText("Номер " + room.getRoomNumber());
//            button.setCallbackData("room_" + room.getRoomNumber());
//            rows.add(List.of(button));
//        }
//        InlineKeyboardButton noRoomButton = new InlineKeyboardButton();
//        noRoomButton.setText("Без номера");
//        noRoomButton.setCallbackData("room_none");
//        rows.add(List.of(noRoomButton));
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Пожалуйста, выберите номер:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendAmenitiesMenu(Long chatId) {
//        List<Amenity> amenities = amenityService.getAllAmenities();
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
//        for (Amenity amenity : amenities) {
//            InlineKeyboardButton button = new InlineKeyboardButton();
//            button.setText(amenity.getName());
//            button.setCallbackData("amenity_" + amenity.getId());
//            rows.add(List.of(button));
//        }
//        InlineKeyboardButton noAmenitiesButton = new InlineKeyboardButton();
//        noAmenitiesButton.setText("Без услуг");
//        noAmenitiesButton.setCallbackData("amenity_no_amenities");
//        rows.add(List.of(noAmenitiesButton));
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Пожалуйста, выберите дополнительные услуги:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendMoreAmenitiesQuestion(Long chatId) {
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//
//        InlineKeyboardButton yes = new InlineKeyboardButton();
//        yes.setText("Да");
//        yes.setCallbackData("more_amenities_yes");
//
//        InlineKeyboardButton no = new InlineKeyboardButton();
//        no.setText("Нет");
//        no.setCallbackData("more_amenities_no");
//
//        List<InlineKeyboardButton> row = List.of(yes, no);
//        List<List<InlineKeyboardButton>> rows = List.of(row);
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Хотите выбрать ещё одну дополнительную услугу?");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void sendSearchMenu(Long chatId) {
//        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
//
//        InlineKeyboardButton name = new InlineKeyboardButton();
//        name.setText("По имени");
//        name.setCallbackData("search_name");
//
//        InlineKeyboardButton passport = new InlineKeyboardButton();
//        passport.setText("По паспорту");
//        passport.setCallbackData("search_passport");
//
//        InlineKeyboardButton service = new InlineKeyboardButton();
//        service.setText("По услуге");
//        service.setCallbackData("search_service");
//
//        List<InlineKeyboardButton> row = List.of(name, passport, service);
//        List<List<InlineKeyboardButton>> rows = List.of(row);
//        keyboardMarkup.setKeyboard(rows);
//
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText("Пожалуйста, выберите тип поиска:");
//        message.setReplyMarkup(keyboardMarkup);
//
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//
//    private void handleCallback(CallbackQuery callbackQuery) {
//        String data = callbackQuery.getData();
//        Long chatId = callbackQuery.getMessage().getChatId();
//
//        userDataMap.putIfAbsent(chatId, new HashMap<>());
//        Map<String, Object> userData = userDataMap.get(chatId);
//
//        if ("create_guest".equals(data)) {
//            userStates.put(chatId, "WAITING_FULL_NAME");
//            sendMessage(chatId, "Пожалуйста, введите ФИО:");
//        } else if ("info_guest".equals(data)) {
//            userStates.put(chatId, "WAITING_SEARCH_TYPE");
//            sendSearchMenu(chatId);
//        } else if (data.startsWith("room_type_")) {
//            Long roomTypeId = Long.parseLong(data.substring(10));
//            userData.put("roomTypeId", roomTypeId);
//            userStates.put(chatId, "WAITING_ROOM_SUBTYPE");
//            sendRoomSubtypeMenu(chatId, roomTypeId);
//        } else if (data.startsWith("room_subtype_")) {
//            Long roomSubtypeId = Long.parseLong(data.substring(13));
//            userData.put("roomSubtypeId", roomSubtypeId);
//            userStates.put(chatId, "WAITING_ROOM");
//            sendAvailableRoomsMenu(chatId, (Long) userData.get("roomTypeId"), roomSubtypeId);
//        } else if (data.startsWith("room_")) {
//            String roomNumber = "room_none".equals(data) ? null : data.substring(5);
//            userData.put("roomNumber", roomNumber);
//            userStates.put(chatId, "WAITING_AMENITIES");
//            userData.put("amenityIds", new ArrayList<Long>());
//            sendAmenitiesMenu(chatId);
//        } else if (data.startsWith("amenity_")) {
//            if ("amenity_no_amenities".equals(data)) {
//                finishGuestCreation(chatId);
//            } else {
//                Long amenityId = Long.parseLong(data.substring(8));
//                ((List<Long>) userData.get("amenityIds")).add(amenityId);
//                sendMoreAmenitiesQuestion(chatId);
//            }
//        } else if ("more_amenities_yes".equals(data)) {
//            sendAmenitiesMenu(chatId);
//        } else if ("more_amenities_no".equals(data)) {
//            finishGuestCreation(chatId);
//        } else if (data.startsWith("search_")) {
//            userData.put("searchType", data.substring(7));
//            userStates.put(chatId, "WAITING_SEARCH_QUERY");
//            sendMessage(chatId, "Введите запрос:");
//        }
//    }
//
//    private void finishGuestCreation(Long chatId) {
//        Map<String, Object> userData = userDataMap.get(chatId);
//        try {
//            String fullName = (String) userData.get("fullName");
//            String passport = (String) userData.get("passport");
//            String phone = (String) userData.get("phone");
//            String checkIn = (String) userData.get("checkIn");
//            String checkOut = (String) userData.get("checkOut");
//            Long roomTypeId = (Long) userData.get("roomTypeId");
//            Long roomSubtypeId = (Long) userData.get("roomSubtypeId");
//            String roomNumber = (String) userData.get("roomNumber");
//            List<Long> amenityIds = (List<Long>) userData.get("amenityIds");
//
//            Guest savedGuest = guestService.saveGuest(fullName, passport, phone, checkIn, checkOut, roomTypeId, roomSubtypeId, roomNumber, amenityIds);
//            String card = guestService.formatGuestCard(savedGuest);
//            sendMessage(chatId, card);
//        } catch (Exception e) {
//            sendMessage(chatId, "Ошибка: " + e.getMessage());
//        }
//        userStates.remove(chatId);
//        userDataMap.remove(chatId);
//    }
//
//
//@Transactional(readOnly = true)
//    public void performSearch(Long chatId) {
//        Map<String, Object> userData = userDataMap.get(chatId);
//        String searchType = (String) userData.get("searchType");
//        String query = (String) userData.get("searchQuery");
//        List<Guest> guests = new ArrayList<>();
//        try {
//            switch (searchType) {
//                case "name":
//                    guests = guestService.findGuestsByName(query);
//                    break;
//                case "passport":
//                    guests = guestService.findGuestsByPassport(query);
//                    break;
//                case "service":
//                    guests = guestService.findGuestsByService(query);
//                    break;
//                default:
//                    sendMessage(chatId, "Неизвестный тип поиска.");
//                    return;
//            }
//            if (guests.isEmpty()) {
//                sendMessage(chatId, "Гости не найдены.");
//            } else {
//                for (Guest guest : guests) {
//                    sendMessage(chatId, guestService.formatGuestCard(guest));
//                }
//            }
//        } catch (Exception e) {
//            sendMessage(chatId, "Ошибка поиска: " + e.getMessage());
//        }
//        userStates.remove(chatId);
//        userDataMap.remove(chatId);
//    }
//
//
//    private void sendMessage(Long chatId, String text) {
//        SendMessage message = new SendMessage();
//        message.setChatId(chatId.toString());
//        message.setText(text);
//        try {
//            execute(message);
//        } catch (TelegramApiException e) {
//            e.printStackTrace();
//        }
//    }
//}
