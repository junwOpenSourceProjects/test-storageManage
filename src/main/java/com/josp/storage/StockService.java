package com.josp.storage;

import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 扣库存服务：Redis Lua 保证扣减原子性，Redisson 分布式锁保证初始化互斥。
 *
 * @author yuhao.wang
 */
@Service
public class StockService {

    private static final Logger logger = LoggerFactory.getLogger(StockService.class);

    /** 库存未初始化返回值 */
    public static final long UNINITIALIZED_STOCK = -3L;

    /** 扣减库存 Lua 脚本：-3 未初始化，-2 库存不足，-1 不限库存，>=0 扣减后剩余库存 */
    public static final String STOCK_LUA =
            "if (redis.call('exists', KEYS[1]) == 1) then "
                    + "local stock = tonumber(redis.call('get', KEYS[1])); "
                    + "local num = tonumber(ARGV[1]); "
                    + "if (stock == -1) then return -1; end; "
                    + "if (stock >= num) then return redis.call('incrby', KEYS[1], 0 - num); end; "
                    + "return -2; "
                    + "end; "
                    + "return -3;";

    private static final DefaultRedisScript<Long> STOCK_SCRIPT;

    static {
        STOCK_SCRIPT = new DefaultRedisScript<>();
        STOCK_SCRIPT.setScriptText(STOCK_LUA);
        STOCK_SCRIPT.setResultType(Long.class);
    }

    private final StringRedisTemplate redisTemplate;
    private final RedissonClient redissonClient;

    public StockService(StringRedisTemplate redisTemplate, RedissonClient redissonClient) {
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
    }

    public long stock(String key, long expire, int num, IStockCallback stockCallback) {
        long stock = stock(key, num);
        if (stock == UNINITIALIZED_STOCK) {
            RedisLock redisLock = new RedisLock(redissonClient, key + ":lock");
            boolean locked = false;
            try {
                locked = redisLock.tryLock(5, TimeUnit.SECONDS);
                if (locked) {
                    stock = stock(key, num);
                    if (stock == UNINITIALIZED_STOCK) {
                        final int initStock = stockCallback.getStock();
                        redisTemplate.opsForValue().set(key, Integer.toString(initStock), Duration.ofSeconds(expire));
                        stock = stock(key, num);
                    }
                }
            } catch (Exception e) {
                logger.error("库存初始化扣减失败 key={}", key, e);
                throw new IllegalStateException("库存扣减失败: " + key, e);
            } finally {
                if (locked) {
                    redisLock.unlock();
                }
            }
        }
        return stock;
    }

    public long addStock(String key, int num) {
        return addStock(key, 3600L, num);
    }

    public long addStock(String key, Long expire, int num) {
        Boolean hasKey = redisTemplate.hasKey(key);
        if (Boolean.TRUE.equals(hasKey)) {
            Long val = redisTemplate.opsForValue().increment(key, num);
            return val != null ? val : getStock(key);
        }
        Assert.notNull(expire, "初始化库存失败，库存过期时间不能为null");
        RedisLock redisLock = new RedisLock(redissonClient, key + ":lock");
        boolean locked = false;
        try {
            locked = redisLock.tryLock(5, TimeUnit.SECONDS);
            if (locked) {
                hasKey = redisTemplate.hasKey(key);
                if (!Boolean.TRUE.equals(hasKey)) {
                    redisTemplate.opsForValue().set(key, Integer.toString(num), Duration.ofSeconds(expire));
                } else {
                    Long val = redisTemplate.opsForValue().increment(key, num);
                    return val != null ? val : getStock(key);
                }
            }
        } catch (Exception e) {
            logger.error("加库存失败 key={}", key, e);
            throw new IllegalStateException("加库存失败: " + key, e);
        } finally {
            if (locked) {
                redisLock.unlock();
            }
        }
        return getStock(key);
    }

    public int getStock(String key) {
        String value = redisTemplate.opsForValue().get(key);
        return value == null ? -1 : Integer.parseInt(value);
    }

    private long stock(String key, int num) {
        Long result = redisTemplate.execute(STOCK_SCRIPT, List.of(key), Integer.toString(num));
        return result != null ? result : UNINITIALIZED_STOCK;
    }
}
