package com.quizarena.game.events;

import com.quizarena.game.service.GameSessionService;
import com.quizarena.platform.Event;
import com.quizarena.platform.Rabbit;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class ScoringWorker implements DisposableBean {
    private static final Logger LOG = Logger.getLogger(ScoringWorker.class.getName());
    private final Connection connection;

    public ScoringWorker(GameSessionService games) throws Exception {
        connection = Rabbit.connect();
        Channel channel = connection.createChannel();
        Rabbit.topology(channel);
        channel.basicConsume(Rabbit.SCORES, false, (tag, delivery) -> {
            long deliveryTag = delivery.getEnvelope().getDeliveryTag();
            try {
                Event event = Event.parse(new String(delivery.getBody(), StandardCharsets.UTF_8));
                games.scoreQuestion(event.gameId(), event.data().get("questionId").asText());
                channel.basicAck(deliveryTag, false);
            } catch (IllegalArgumentException exception) {
                LOG.log(Level.SEVERE, "Invalid scoring job sent to dead-letter queue", exception);
                channel.basicReject(deliveryTag, false);
            } catch (RuntimeException exception) {
                LOG.log(Level.WARNING, "Scoring failed; retry once, then dead-letter", exception);
                channel.basicNack(deliveryTag, false, !delivery.getEnvelope().isRedeliver());
            }
        }, tag -> LOG.warning("Scoring consumer cancelled: " + tag));
    }

    @Override
    public void destroy() throws Exception {
        connection.close();
    }
}
