package com.quizarena.notification;

import com.quizarena.platform.ApiAuthFilter;
import com.quizarena.platform.Event;
import com.quizarena.platform.Membership;
import com.quizarena.platform.Rabbit;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPubSub;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

@RestController
public class LiveNotifications implements DisposableBean {
    private static final Logger LOG = Logger.getLogger(LiveNotifications.class.getName());
    private final ConcurrentHashMap<String, Set<SseEmitter>> clients = new ConcurrentHashMap<>();
    private final Membership membership = new Membership();
    private final JedisPool pool = new JedisPool(ApiAuthFilter.required("REDIS_URL"));
    private final ExecutorService subscriber = Executors.newSingleThreadExecutor();
    private final Connection connection;
    private volatile boolean running = true;
    private volatile Jedis listening;

    public LiveNotifications() throws Exception {
        subscriber.submit(() -> {
            while (running) {
                try (Jedis jedis = pool.getResource()) {
                    listening = jedis;
                    jedis.subscribe(new JedisPubSub() {
                        @Override
                        public void onMessage(String channel, String message) {
                            Event event = Event.parse(message);
                            broadcast(event.gameId(), "game", message);
                        }
                    }, "arena.live");
                } catch (RuntimeException exception) {
                    if (running) {
                        LOG.log(Level.WARNING, "Redis subscription disconnected; retrying", exception);
                        try {
                            Thread.sleep(1000);
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                }
            }
        });
        connection = Rabbit.connect();
        Channel channel = connection.createChannel();
        Rabbit.topology(channel);
        channel.basicConsume(Rabbit.NOTIFICATIONS, false, (tag, delivery) -> {
            try (Jedis jedis = pool.getResource()) {
                String json = new String(delivery.getBody(), StandardCharsets.UTF_8);
                Event.parse(json);
                jedis.publish("arena.live", json);
                channel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
            } catch (RuntimeException exception) {
                LOG.log(Level.WARNING, "Notification delivery failed; retry once, then dead-letter", exception);
                channel.basicNack(delivery.getEnvelope().getDeliveryTag(), false,
                        !delivery.getEnvelope().isRedeliver());
            }
        }, tag -> LOG.warning("Notification consumer cancelled: " + tag));
    }

    @GetMapping(value = "/api/notifications/games/{gameId}/events", produces = "text/event-stream")
    public SseEmitter subscribe(@PathVariable String gameId, Principal user) throws IOException {
        membership.require(gameId, user.getName());
        SseEmitter emitter = new SseEmitter(60_000L);
        clients.compute(gameId, (key, current) -> {
            Set<SseEmitter> room = current == null ? ConcurrentHashMap.newKeySet() : current;
            room.add(emitter);
            return room;
        });
        Runnable remove = () -> clients.computeIfPresent(gameId, (key, current) -> {
            current.remove(emitter);
            return current.isEmpty() ? null : current;
        });
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        emitter.send(SseEmitter.event().name("connected").data("{\"connected\":true}"));
        return emitter;
    }

    @Scheduled(fixedDelay = 15_000)
    public void heartbeat() {
        clients.keySet().forEach(room -> broadcast(room, "heartbeat", "{}"));
    }

    private void broadcast(String gameId, String name, String message) {
        Set<SseEmitter> room = clients.get(gameId);
        if (room == null) {
            return;
        }
        for (SseEmitter emitter : room) {
            try {
                emitter.send(SseEmitter.event().name(name).data(message));
            } catch (IOException | IllegalStateException exception) {
                LOG.fine("Live connection closed: " + exception.getMessage());
                room.remove(emitter);
                emitter.complete();
            }
        }
    }

    @Override
    public void destroy() throws Exception {
        running = false;
        connection.close();
        if (listening != null) {
            listening.close();
        }
        subscriber.shutdownNow();
        clients.values().forEach(room -> room.forEach(SseEmitter::complete));
        pool.close();
    }
}
