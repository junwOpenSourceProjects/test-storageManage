package com.josp.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class StockServiceTest {

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redisTemplate;
    private RedissonClient redissonClient;
    private StockService stockService;
    private StockController controller;
    private final String prefix = "stock_test_" + UUID.randomUUID().toString().replace("-", "") + ":";
    private final List<String> keysToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration serverConfig = new RedisStandaloneConfiguration("127.0.0.1", 6379);
        connectionFactory = new LettuceConnectionFactory(serverConfig);
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        assertEquals("PONG", connectionFactory.getConnection().ping(), "Local Redis 6379 must be reachable");

        Config config = new Config();
        config.setCodec(StringCodec.INSTANCE);
        config.useSingleServer().setAddress("redis://127.0.0.1:6379");
        redissonClient = Redisson.create(config);

        stockService = new StockService(redisTemplate, redissonClient);
        controller = new StockController(stockService, prefix);
    }

    @AfterEach
    void tearDown() {
        if (!keysToDelete.isEmpty()) {
            redisTemplate.delete(keysToDelete);
        }
        if (redissonClient != null) {
            redissonClient.shutdown();
        }
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    private String key(String name) {
        String k = prefix + name;
        keysToDelete.add(k);
        return k;
    }

    @Test
    void stockInitAndDeductWorks() {
        String k = key("basic");
        long remaining = stockService.stock(k, 3600, 2, () -> 1000);
        assertEquals(998L, remaining);
        assertEquals(998, stockService.getStock(k));
    }

    @Test
    void insufficientStockReturnsMinusTwoWithoutOversell() {
        String k = key("insufficient");
        redisTemplate.opsForValue().set(k, "1");
        long result = stockService.stock(k, 3600, 2, () -> 1000);
        assertEquals(-2L, result);
        assertEquals(1, stockService.getStock(k));
    }

    @Test
    void unlimitedStockReturnsMinusOne() {
        String k = key("unlimited");
        redisTemplate.opsForValue().set(k, "-1");
        assertEquals(-1L, stockService.stock(k, 3600, 10, () -> 1000));
    }

    @Test
    void addStockOverloadsDoNotThrowAndIncrement() {
        String k1 = key("addNew");
        assertEquals(5L, stockService.addStock(k1, 5));
        assertEquals(10L, stockService.addStock(k1, 5));

        keysToDelete.add(prefix + "4");
        assertEquals(2L, ((Number) controller.addStock(4)).longValue());
        assertEquals(4L, ((Number) controller.addStock(4)).longValue());
    }

    @Test
    void concurrentStockNeverOversells() throws Exception {
        String k = key("concurrent");
        redisTemplate.opsForValue().set(k, "50");
        int tasks = 120;
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Callable<Long>> calls = new ArrayList<>();
            for (int i = 0; i < tasks; i++) {
                calls.add(() -> stockService.stock(k, 3600, 1, () -> 50));
            }
            List<Future<Long>> futures = pool.invokeAll(calls);
            int success = 0;
            for (Future<Long> f : futures) {
                if (f.get() >= 0) {
                    success++;
                }
            }
            assertEquals(50, success, "Only 50 decrements can succeed out of 120 concurrent calls");
            assertEquals(0, stockService.getStock(k));
        }
    }

    @Test
    void controllerEndpointsBehaveConsistently() {
        keysToDelete.add(prefix + "9");
        boolean ok1 = controller.stock(9);
        boolean ok2 = controller.stock(9);
        assertTrue(ok1 && ok2);
        assertEquals(996, controller.getStock(9));
        Set<String> s = Set.copyOf(keysToDelete);
        assertFalse(s.isEmpty());
    }
}
