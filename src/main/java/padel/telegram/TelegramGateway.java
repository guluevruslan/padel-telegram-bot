package padel.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.MessageEntity;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ForceReplyKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import padel.bot.BotGateway;
import padel.bot.Button;
import padel.bot.Screen;
import padel.bot.TextStyle;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TelegramGateway implements BotGateway {
    private static final String NOT_MODIFIED = "message is not modified";

    private static final Logger log = LoggerFactory.getLogger(TelegramGateway.class);

    private final TelegramClient client;

    public TelegramGateway(TelegramClient client) {
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public void send(long chatId, Screen screen) {
        SendMessage message = new SendMessage(Long.toString(chatId), screen.text());
        if (!screen.styles().isEmpty()) {
            message.setEntities(entities(screen));
        }
        ReplyKeyboard keyboard = replyKeyboard(screen);
        if (keyboard != null) {
            message.setReplyMarkup(keyboard);
        }
        try {
            client.execute(message);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to chat {}", chatId, e);
        }
    }

    @Override
    public void edit(long chatId, int messageId, Screen screen) {
        if (screen.forceReply()) {
            throw new IllegalArgumentException("forceReply screen must not edit a message");
        }
        EditMessageText message = EditMessageText.builder()
                .chatId(Long.toString(chatId))
                .messageId(messageId)
                .text(screen.text())
                .replyMarkup(inlineKeyboard(screen))
                .build();
        if (!screen.styles().isEmpty()) {
            message.setEntities(entities(screen));
        }
        try {
            client.execute(message);
        } catch (TelegramApiRequestException e) {
            handleEditError(chatId, screen, e);
        } catch (TelegramApiException e) {
            log.error("Failed to edit message {} in chat {}", messageId, chatId, e);
        }
    }

    @Override
    public void answer(String callbackId, String text) {
        AnswerCallbackQuery query = new AnswerCallbackQuery(callbackId);
        if (text != null) {
            query.setText(text);
        }
        try {
            client.execute(query);
        } catch (TelegramApiException e) {
            log.error("Failed to answer callback {}", callbackId, e);
        }
    }

    @Override
    public boolean sendPhoto(long chatId, byte[] png, Screen caption) {
        Objects.requireNonNull(png, "png");
        SendPhoto photo = new SendPhoto(
                Long.toString(chatId), new InputFile(new ByteArrayInputStream(png), "results.png"));
        photo.setCaption(caption.text());
        if (!caption.styles().isEmpty()) {
            photo.setCaptionEntities(entities(caption));
        }
        if (!caption.rows().isEmpty()) {
            photo.setReplyMarkup(inlineKeyboard(caption));
        }
        try {
            client.execute(photo);
            return true;
        } catch (TelegramApiException e) {
            log.error("Failed to send photo to chat {}", chatId, e);
            return false;
        }
    }

    private void handleEditError(long chatId, Screen screen, TelegramApiRequestException e) {
        Integer code = e.getErrorCode();
        String response = e.getApiResponse();
        if (isBadRequest(code)) {
            if (isNotModified(response)) {
                return;
            }
            send(chatId, screen);
            return;
        }
        log.error("Telegram rejected edit in chat {}: code {}, response {}", chatId, code, response, e);
    }

    private static boolean isBadRequest(Integer code) {
        return code != null && code == 400;
    }

    private static boolean isNotModified(String response) {
        return response != null && response.contains(NOT_MODIFIED);
    }

    private static ReplyKeyboard replyKeyboard(Screen screen) {
        if (screen.forceReply()) {
            return new ForceReplyKeyboard(true);
        }
        if (screen.rows().isEmpty()) {
            return null;
        }
        return inlineKeyboard(screen);
    }

    private static InlineKeyboardMarkup inlineKeyboard(Screen screen) {
        List<InlineKeyboardRow> rows = new ArrayList<>(screen.rows().size());
        for (List<Button> row : screen.rows()) {
            List<InlineKeyboardButton> buttons = new ArrayList<>(row.size());
            for (Button button : row) {
                InlineKeyboardButton inline = new InlineKeyboardButton(button.text());
                inline.setCallbackData(button.data());
                buttons.add(inline);
            }
            rows.add(new InlineKeyboardRow(buttons));
        }
        return new InlineKeyboardMarkup(rows);
    }

    private static List<MessageEntity> entities(Screen screen) {
        List<MessageEntity> entities = new ArrayList<>(screen.styles().size());
        for (TextStyle style : screen.styles()) {
            String type = style.kind() == TextStyle.Kind.BOLD ? "bold" : "pre";
            entities.add(new MessageEntity(type, style.offset(), style.length()));
        }
        return entities;
    }
}
