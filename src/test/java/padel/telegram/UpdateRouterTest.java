package padel.telegram;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.User;
import padel.bot.BotController;
import padel.bot.CallbackData;
import padel.bot.FakeGateway;
import padel.bot.InMemorySessionRepository;
import padel.bot.Screens;
import padel.domain.Mode;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.Phase;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class UpdateRouterTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final long CHAT = 100L;
    private static final long OWNER = 1L;
    private static final long OTHER = 2L;
    private static final int MESSAGE_ID = 7;

    private final FakeGateway gateway = new FakeGateway();
    private final InMemorySessionRepository repository = new InMemorySessionRepository();
    private final BotController controller =
            new BotController(repository, gateway, new Random(42));
    private final UpdateRouter router = new UpdateRouter(controller);

    private static Update textUpdate(Long chatId, Long fromId, String text) {
        Update update = new Update();
        Message message = new Message();
        if (chatId != null) {
            message.setChat(new Chat(chatId, "private"));
        }
        if (fromId != null) {
            message.setFrom(new User(fromId, "Иван", false));
        }
        message.setText(text);
        update.setMessage(message);
        return update;
    }

    private static Update callbackUpdate(Long chatId, Long fromId, String data) {
        Update update = new Update();
        CallbackQuery callback = new CallbackQuery();
        callback.setId("cb1");
        if (fromId != null) {
            callback.setFrom(new User(fromId, "Иван", false));
        }
        if (chatId != null) {
            Message message = new Message();
            message.setChat(new Chat(chatId, "private"));
            message.setMessageId(MESSAGE_ID);
            callback.setMessage(message);
        }
        callback.setData(data);
        update.setCallbackQuery(callback);
        return update;
    }

    @Test
    void textMessageGoesToOnText() {
        router.consume(textUpdate(CHAT, OWNER, "/start"));

        assertThat(gateway.sent()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(repository.find(CHAT).orElseThrow().ownerId()).isEqualTo(OWNER);
        assertThat(repository.find(CHAT).orElseThrow().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
    }

    @Test
    void callbackGoesToOnCallback() {
        router.consume(textUpdate(CHAT, OWNER, "/start"));
        router.consume(callbackUpdate(CHAT, OWNER, CallbackData.LANGUAGE_RU));
        router.consume(callbackUpdate(CHAT, OWNER, CallbackData.mode(Mode.AMERICANO)));

        assertThat(gateway.edited()).hasSize(2);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseScoring(TEXTS));
        assertThat(gateway.answers()).containsExactly((String) null, null);
        assertThat(repository.find(CHAT).orElseThrow().mode()).isEqualTo(Mode.AMERICANO);
    }

    @Test
    void callbackWithoutSessionGetsStaleAnswer() {
        router.consume(callbackUpdate(CHAT, OWNER, CallbackData.mode(Mode.AMERICANO)));

        assertThat(gateway.answers()).containsExactly(TEXTS.get("answer.stale"));
        assertThat(gateway.sent()).isEmpty();
        assertThat(gateway.edited()).isEmpty();
    }

    @Test
    void messageWithoutTextIsIgnored() {
        Update update = new Update();
        Message message = new Message();
        message.setChat(new Chat(CHAT, "private"));
        message.setFrom(new User(OWNER, "Иван", false));
        update.setMessage(message);

        router.consume(update);

        assertThat(gateway.sent()).isEmpty();
        assertThat(gateway.edited()).isEmpty();
        assertThat(gateway.answered()).isEmpty();
        assertThat(repository.find(CHAT)).isEmpty();
    }

    @Test
    void messageWithoutSenderIsIgnored() {
        router.consume(textUpdate(CHAT, null, "/start"));

        assertThat(gateway.sent()).isEmpty();
        assertThat(repository.find(CHAT)).isEmpty();
    }

    @Test
    void updateWithoutMessageIsIgnored() {
        router.consume(new Update());
        router.consume(callbackUpdate(CHAT, null, CallbackData.mode(Mode.AMERICANO)));
        router.consume(callbackUpdate(null, OWNER, CallbackData.mode(Mode.AMERICANO)));

        assertThat(gateway.sent()).isEmpty();
        assertThat(gateway.edited()).isEmpty();
        assertThat(gateway.answered()).isEmpty();
        assertThat(repository.find(CHAT)).isEmpty();
    }

    @Test
    void exceptionInOneUpdateDoesNotStopTheNext() {
        assertThatCode(() -> router.consume(textUpdate(null, OWNER, "/start")))
                .doesNotThrowAnyException();
        assertThat(gateway.sent()).isEmpty();

        router.consume(textUpdate(CHAT, OWNER, "/start"));

        assertThat(gateway.sent()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(repository.find(CHAT).orElseThrow().ownerId()).isEqualTo(OWNER);
    }
}
