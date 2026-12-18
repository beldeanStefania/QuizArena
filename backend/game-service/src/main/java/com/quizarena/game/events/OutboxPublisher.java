package com.quizarena.game.events;

import com.quizarena.platform.ApiAuthFilter;
import com.quizarena.platform.Event;
import com.quizarena.platform.Rabbit;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class OutboxPublisher implements DisposableBean {
    private static final Logger LOG = Logger.getLogger(OutboxPublisher.class.getName());
    private final JdbcTemplate jdbc;
    private final KafkaProducer<String, String> kafka;
    private final Connection connection;
    private final Channel rabbit;

    public OutboxPublisher(DataSource dataSource, Outbox outbox) throws Exception {
        jdbc = new JdbcTemplate(dataSource);
        Properties properties = new Properties();
        properties.put("bootstrap.servers", ApiAuthFilter.required("KAFKA_BOOTSTRAP_SERVERS"));
        properties.put("key.serializer", StringSerializer.class.getName());
        properties.put("value.serializer", StringSerializer.class.getName());
        properties.put("acks", "all");
        properties.put("enable.idempotence", "true");
        properties.put("max.block.ms", "10000");
        properties.put("delivery.timeout.ms", "15000");
        properties.put("request.timeout.ms", "10000");
        kafka = new KafkaProducer<>(properties);
        connection = Rabbit.connect();
        rabbit = connection.createChannel();
        Rabbit.topology(rabbit);
        rabbit.confirmSelect();
    }

    @Scheduled(fixedDelay = 500)
    @Transactional
    public void publish() {
        jdbc.query("SELECT id, destination, message FROM arena_outbox ORDER BY id LIMIT 50 FOR UPDATE SKIP LOCKED",
                result -> {
                    long id = result.getLong("id");
                    String destination = result.getString("destination");
                    String message = result.getString("message");
                    try {
                        Event event = Event.parse(message);
                        if (destination.equals("kafka")) {
                            kafka.send(new ProducerRecord<>("arena.events", event.gameId(), message))
                                    .get(20, java.util.concurrent.TimeUnit.SECONDS);
                        } else {
                            rabbit.basicPublish("", destination, new AMQP.BasicProperties.Builder()
                                    .deliveryMode(2).messageId(event.eventId()).contentType("application/json").build(),
                                    message.getBytes(StandardCharsets.UTF_8));
                            rabbit.waitForConfirmsOrDie(10_000);
                        }
                        jdbc.update("DELETE FROM arena_outbox WHERE id = ?", id);
                    } catch (Exception exception) {
                        LOG.log(Level.WARNING, "Outbox delivery failed; transaction will retry", exception);
                        throw new IllegalStateException("Outbox delivery failed", exception);
                    }
                });
    }

    @Override
    public void destroy() throws Exception {
        kafka.close();
        connection.close();
    }
}
