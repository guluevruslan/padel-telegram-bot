package padel.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import padel.bot.BotController;

import java.util.Objects;

public final class UpdateRouter implements LongPollingSingleThreadUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(UpdateRouter.class);

    private final BotController controller;

    public UpdateRouter(BotController controller) {
        this.controller = Objects.requireNonNull(controller, "controller");
    }

    @Override
    public void consume(Update update) {
        try {
            if (update.hasMessage()) {
                routeText(update.getMessage());
                return;
            }
            if (update.hasCallbackQuery()) {
                routeCallback(update.getCallbackQuery());
            }
        } catch (Exception e) {
            log.error("Failed to process update", e);
        }
    }

    private void routeText(Message message) {
        if (!message.hasText() || message.getFrom() == null) {
            return;
        }
        controller.onText(message.getChatId(), message.getFrom().getId(), message.getText());
    }

    private void routeCallback(CallbackQuery callback) {
        MaybeInaccessibleMessage message = callback.getMessage();
        if (message == null || callback.getFrom() == null) {
            return;
        }
        controller.onCallback(message.getChatId(), callback.getFrom().getId(),
                message.getMessageId(), callback.getId(), callback.getData());
    }
}
