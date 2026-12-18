package com.quizarena.platform;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import java.util.Map;

public final class Rabbit {
    public static final String SCORES = "arena.scores";
    public static final String NOTIFICATIONS = "arena.notifications";

    private Rabbit() {
    }

    public static Connection connect() throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setUri(ApiAuthFilter.required("RABBITMQ_URL"));
        factory.setAutomaticRecoveryEnabled(true);
        return factory.newConnection();
    }

    public static void topology(Channel channel) throws Exception {
        channel.exchangeDeclare("arena.dead", "direct", true);
        channel.queueDeclare("arena.dead", true, false, false, null);
        channel.queueBind("arena.dead", "arena.dead", "failed");
        Map<String, Object> arguments = Map.of(
                "x-dead-letter-exchange", "arena.dead", "x-dead-letter-routing-key", "failed");
        channel.queueDeclare(SCORES, true, false, false, arguments);
        channel.queueDeclare(NOTIFICATIONS, true, false, false, arguments);
        channel.basicQos(1);
    }
}
