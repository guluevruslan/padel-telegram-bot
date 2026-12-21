package padel.telegram;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ForceReplyKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import padel.bot.Button;
import padel.bot.Screen;
import padel.bot.Screens;
import padel.bot.TextStyle;
import padel.i18n.Language;
import padel.i18n.Texts;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TelegramGatewayTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final long CHAT = 100L;
    private static final int MESSAGE_ID = 7;

    private static final Screen PLAIN = new Screen("Просто текст", List.of(), false);

    private static final Screen STYLED = new Screen("Заголовок\n\nБлок текста", List.of(), false, List.of(
            new TextStyle(TextStyle.Kind.BOLD, 0, "Заголовок".length()),
            new TextStyle(TextStyle.Kind.PRE, 11, "Блок текста".length())));

    private static final Screen WITH_BUTTONS = new Screen("С кнопками", List.of(
            List.of(new Button("Раз", "one")),
            List.of(new Button("Два", "two"), new Button("Три", "three"))), false);

    private static final String WINNER_TITLE = "Победитель — ";

    private static final Screen CAPTION = new Screen(WINNER_TITLE + "Иван", List.of(
            List.of(new Button("🎾 Новый турнир", "new"))), false, List.of(
            new TextStyle(TextStyle.Kind.BOLD, WINNER_TITLE.length(), "Иван".length())));

    private final List<Object> executed = new ArrayList<>();
    private TelegramApiException nextFailure;

    private final TelegramGateway gateway = new TelegramGateway(client());

    private TelegramClient client() {
        return (TelegramClient) Proxy.newProxyInstance(
                TelegramClient.class.getClassLoader(),
                new Class<?>[] {TelegramClient.class},
                (proxy, method, args) -> {
                    if ("execute".equals(method.getName()) && args != null && args.length == 1) {
                        executed.add(args[0]);
                        if (nextFailure != null) {
                            TelegramApiException failure = nextFailure;
                            nextFailure = null;
                            throw failure;
                        }
                        return null;
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(method.getName())) {
                        return "FakeTelegramClient";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == char.class) {
            return '\0';
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        return 0;
    }

    private static TelegramApiRequestException requestError(Integer code, String response) {
        return new TelegramApiRequestException("test") {
            @Override
            public Integer getErrorCode() {
                return code;
            }

            @Override
            public String getApiResponse() {
                return response;
            }
        };
    }

    private static List<String> buttonTexts(InlineKeyboardMarkup markup) {
        List<String> texts = new ArrayList<>();
        for (InlineKeyboardRow row : markup.getKeyboard()) {
            for (InlineKeyboardButton button : row) {
                texts.add(button.getText());
            }
        }
        return texts;
    }

    private static List<String> buttonData(InlineKeyboardMarkup markup) {
        List<String> data = new ArrayList<>();
        for (InlineKeyboardRow row : markup.getKeyboard()) {
            for (InlineKeyboardButton button : row) {
                data.add(button.getCallbackData());
            }
        }
        return data;
    }

    @Test
    void sendBuildsSendMessageWithInlineKeyboard() {
        gateway.send(CHAT, WITH_BUTTONS);

        assertThat(executed).hasSize(1);
        SendMessage message = (SendMessage) executed.get(0);
        assertThat(message.getChatId()).isEqualTo("100");
        assertThat(message.getText()).isEqualTo("С кнопками");
        assertThat(message.getReplyMarkup()).isInstanceOf(InlineKeyboardMarkup.class);
        InlineKeyboardMarkup markup = (InlineKeyboardMarkup) message.getReplyMarkup();
        assertThat(markup.getKeyboard()).hasSize(2);
        assertThat(markup.getKeyboard().get(0)).hasSize(1);
        assertThat(markup.getKeyboard().get(1)).hasSize(2);
        assertThat(buttonTexts(markup)).containsExactly("Раз", "Два", "Три");
        assertThat(buttonData(markup)).containsExactly("one", "two", "three");
    }

    @Test
    void sendBuildsForceReplyKeyboard() {
        gateway.send(CHAT, Screens.enterPoints(TEXTS));

        assertThat(executed).hasSize(1);
        SendMessage message = (SendMessage) executed.get(0);
        assertThat(message.getReplyMarkup()).isInstanceOf(ForceReplyKeyboard.class);
        assertThat(((ForceReplyKeyboard) message.getReplyMarkup()).getForceReply()).isTrue();
    }

    @Test
    void sendWithoutButtonsAndForceReplyHasNoKeyboard() {
        gateway.send(CHAT, PLAIN);

        assertThat(executed).hasSize(1);
        SendMessage message = (SendMessage) executed.get(0);
        assertThat(message.getText()).isEqualTo("Просто текст");
        assertThat(message.getReplyMarkup()).isNull();
    }

    @Test
    void sendErrorIsLoggedAndNotThrown() {
        nextFailure = new TelegramApiException("network unavailable");

        assertThatCode(() -> gateway.send(CHAT, PLAIN)).doesNotThrowAnyException();
        assertThat(executed).hasSize(1);
    }

    @Test
    void sendSetsEntitiesFromStyles() {
        gateway.send(CHAT, STYLED);

        SendMessage message = (SendMessage) executed.get(0);
        assertThat(message.getEntities()).hasSize(2);
        assertThat(message.getEntities().get(0).getType()).isEqualTo("bold");
        assertThat(message.getEntities().get(0).getOffset()).isZero();
        assertThat(message.getEntities().get(0).getLength()).isEqualTo("Заголовок".length());
        assertThat(message.getEntities().get(1).getType()).isEqualTo("pre");
        assertThat(message.getEntities().get(1).getOffset()).isEqualTo(11);
        assertThat(message.getEntities().get(1).getLength()).isEqualTo("Блок текста".length());
    }

    @Test
    void sendWithoutStylesHasNoEntities() {
        gateway.send(CHAT, PLAIN);

        SendMessage message = (SendMessage) executed.get(0);
        assertThat(message.getEntities()).isNull();
    }

    @Test
    void sendPhotoBuildsSendPhotoWithCaptionEntitiesAndKeyboard() {
        byte[] png = {1, 2, 3, 4};

        boolean sent = gateway.sendPhoto(CHAT, png, CAPTION);

        assertThat(sent).isTrue();
        assertThat(executed).hasSize(1);
        SendPhoto photo = (SendPhoto) executed.get(0);
        assertThat(photo.getChatId()).isEqualTo("100");
        assertThat(photo.getCaption()).isEqualTo("Победитель — Иван");
        assertThat(photo.getCaptionEntities()).hasSize(1);
        assertThat(photo.getCaptionEntities().get(0).getType()).isEqualTo("bold");
        assertThat(photo.getCaptionEntities().get(0).getOffset()).isEqualTo(WINNER_TITLE.length());
        assertThat(photo.getCaptionEntities().get(0).getLength()).isEqualTo("Иван".length());
        assertThat(photo.getReplyMarkup()).isInstanceOf(InlineKeyboardMarkup.class);
        assertThat(buttonTexts((InlineKeyboardMarkup) photo.getReplyMarkup()))
                .containsExactly("🎾 Новый турнир");
        assertThat(buttonData((InlineKeyboardMarkup) photo.getReplyMarkup())).containsExactly("new");
        assertThat(pngOf(photo)).isEqualTo(png);
    }

    @Test
    void sendPhotoWithoutStylesAndButtonsHasNoEntitiesAndNoKeyboard() {
        Screen plain = new Screen("Просто подпись", List.of(), false);

        assertThat(gateway.sendPhoto(CHAT, new byte[] {9}, plain)).isTrue();

        SendPhoto photo = (SendPhoto) executed.get(0);
        assertThat(photo.getCaption()).isEqualTo("Просто подпись");
        assertThat(photo.getCaptionEntities()).isNull();
        assertThat(photo.getReplyMarkup()).isNull();
    }

    @Test
    void sendPhotoErrorIsLoggedAndReturnsFalse() {
        nextFailure = new TelegramApiException("network unavailable");

        assertThat(gateway.sendPhoto(CHAT, new byte[] {1, 2}, CAPTION)).isFalse();
        assertThat(executed).hasSize(1);
    }

    private static byte[] pngOf(SendPhoto photo) {
        try (InputStream in = photo.getPhoto().getNewMediaStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void editBuildsEditMessageTextWithInlineKeyboard() {
        gateway.edit(CHAT, MESSAGE_ID, WITH_BUTTONS);

        assertThat(executed).hasSize(1);
        EditMessageText message = (EditMessageText) executed.get(0);
        assertThat(message.getChatId()).isEqualTo("100");
        assertThat(message.getMessageId()).isEqualTo(MESSAGE_ID);
        assertThat(message.getText()).isEqualTo("С кнопками");
        assertThat(message.getReplyMarkup()).isInstanceOf(InlineKeyboardMarkup.class);
        assertThat(buttonTexts((InlineKeyboardMarkup) message.getReplyMarkup()))
                .containsExactly("Раз", "Два", "Три");
    }

    @Test
    void editWithoutButtonsClearsOldKeyboard() {
        gateway.edit(CHAT, MESSAGE_ID, PLAIN);

        assertThat(executed).hasSize(1);
        EditMessageText message = (EditMessageText) executed.get(0);
        assertThat(message.getReplyMarkup()).isInstanceOf(InlineKeyboardMarkup.class);
        assertThat(((InlineKeyboardMarkup) message.getReplyMarkup()).getKeyboard()).isEmpty();
    }

    @Test
    void editRejectsForceReplyScreen() {
        assertThatThrownBy(() -> gateway.edit(CHAT, MESSAGE_ID, Screens.enterPoints(TEXTS)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(executed).isEmpty();
    }

    @Test
    void editIgnoresMessageNotModified() {
        nextFailure = requestError(400, "Bad Request: message is not modified");

        assertThatCode(() -> gateway.edit(CHAT, MESSAGE_ID, WITH_BUTTONS)).doesNotThrowAnyException();
        assertThat(executed).hasSize(1);
        assertThat(executed.get(0)).isInstanceOf(EditMessageText.class);
    }

    @Test
    void editSendsNewMessageOnOtherBadRequest() {
        nextFailure = requestError(400, "Bad Request: message can't be edited");

        assertThatCode(() -> gateway.edit(CHAT, MESSAGE_ID, WITH_BUTTONS)).doesNotThrowAnyException();
        assertThat(executed).hasSize(2);
        assertThat(executed.get(0)).isInstanceOf(EditMessageText.class);
        SendMessage resent = (SendMessage) executed.get(1);
        assertThat(resent.getChatId()).isEqualTo("100");
        assertThat(resent.getText()).isEqualTo("С кнопками");
        assertThat(resent.getReplyMarkup()).isInstanceOf(InlineKeyboardMarkup.class);
    }

    @Test
    void editLogsOtherTelegramErrorsWithoutThrowing() {
        nextFailure = requestError(403, "Forbidden: bot was blocked");

        assertThatCode(() -> gateway.edit(CHAT, MESSAGE_ID, WITH_BUTTONS)).doesNotThrowAnyException();
        assertThat(executed).hasSize(1);
    }

    @Test
    void editLogsNetworkErrorWithoutThrowing() {
        nextFailure = new TelegramApiException("network unavailable");

        assertThatCode(() -> gateway.edit(CHAT, MESSAGE_ID, WITH_BUTTONS)).doesNotThrowAnyException();
        assertThat(executed).hasSize(1);
    }

    @Test
    void editSetsEntitiesFromStyles() {
        gateway.edit(CHAT, MESSAGE_ID, STYLED);

        EditMessageText message = (EditMessageText) executed.get(0);
        assertThat(message.getEntities()).hasSize(2);
        assertThat(message.getEntities().get(0).getType()).isEqualTo("bold");
        assertThat(message.getEntities().get(0).getOffset()).isZero();
        assertThat(message.getEntities().get(0).getLength()).isEqualTo("Заголовок".length());
        assertThat(message.getEntities().get(1).getType()).isEqualTo("pre");
        assertThat(message.getEntities().get(1).getOffset()).isEqualTo(11);
        assertThat(message.getEntities().get(1).getLength()).isEqualTo("Блок текста".length());
    }

    @Test
    void editWithoutStylesHasNoEntities() {
        gateway.edit(CHAT, MESSAGE_ID, PLAIN);

        EditMessageText message = (EditMessageText) executed.get(0);
        assertThat(message.getEntities()).isNull();
    }

    @Test
    void resendAfterBadRequestKeepsEntities() {
        nextFailure = requestError(400, "Bad Request: message can't be edited");

        assertThatCode(() -> gateway.edit(CHAT, MESSAGE_ID, STYLED)).doesNotThrowAnyException();
        assertThat(executed).hasSize(2);
        SendMessage resent = (SendMessage) executed.get(1);
        assertThat(resent.getEntities()).hasSize(2);
        assertThat(resent.getEntities().get(0).getType()).isEqualTo("bold");
        assertThat(resent.getEntities().get(1).getType()).isEqualTo("pre");
    }

    @Test
    void answerSetsText() {
        gateway.answer("cb1", "Готово");

        assertThat(executed).hasSize(1);
        AnswerCallbackQuery query = (AnswerCallbackQuery) executed.get(0);
        assertThat(query.getCallbackQueryId()).isEqualTo("cb1");
        assertThat(query.getText()).isEqualTo("Готово");
    }

    @Test
    void answerWithoutTextLeavesTextNull() {
        gateway.answer("cb1", null);

        assertThat(executed).hasSize(1);
        AnswerCallbackQuery query = (AnswerCallbackQuery) executed.get(0);
        assertThat(query.getCallbackQueryId()).isEqualTo("cb1");
        assertThat(query.getText()).isNull();
    }

    @Test
    void answerErrorIsLoggedAndNotThrown() {
        nextFailure = requestError(400, "Bad Request: query is too old");

        assertThatCode(() -> gateway.answer("cb1", "Готово")).doesNotThrowAnyException();
        assertThat(executed).hasSize(1);
    }
}
