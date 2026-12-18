package com.quizarena.analytics;

import com.quizarena.platform.ApiAuthFilter;
import com.quizarena.platform.Event;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class GameEventConsumer implements DisposableBean {
    private static final Logger LOG = Logger.getLogger(GameEventConsumer.class.getName());
    private final KafkaConsumer<String, String> consumer;
    private final AnalyticsStore store;
    private final TransactionTemplate transactions;

    public GameEventConsumer(AnalyticsStore store, TransactionTemplate transactions) {
        this.store = store;
        this.transactions = transactions;
        Properties properties = new Properties();
        properties.put("bootstrap.servers", ApiAuthFilter.required("KAFKA_BOOTSTRAP_SERVERS"));
        properties.put("group.id", "arena-analytics-v1");
        properties.put("key.deserializer", StringDeserializer.class.getName());
        properties.put("value.deserializer", StringDeserializer.class.getName());
        properties.put("enable.auto.commit", "false");
        properties.put("auto.offset.reset", "earliest");
        properties.put("max.poll.records", "50");
        consumer = new KafkaConsumer<>(properties);
        consumer.subscribe(List.of("arena.events"));
    }

    @Scheduled(fixedDelay = 500)
    public synchronized void consume() {
        try {
            var records = consumer.poll(Duration.ofMillis(200));
            for (var record : records) {
                Event event = Event.parse(record.value());
                transactions.executeWithoutResult(status -> store.accept(event));
            }
            if (!records.isEmpty()) {
                consumer.commitSync();
            }
        } catch (RuntimeException exception) {
            LOG.log(Level.SEVERE, "Analytics consumer failed; uncommitted events will be replayed", exception);
            consumer.assignment().forEach(partition -> consumer.seek(partition,
                    java.util.Optional.ofNullable(consumer.committed(java.util.Set.of(partition)).get(partition))
                            .map(offset -> offset.offset()).orElse(0L)));
        }
    }

    @Override
    public synchronized void destroy() {
        consumer.close();
    }
}
