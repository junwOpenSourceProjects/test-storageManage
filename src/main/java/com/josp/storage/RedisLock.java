package com.josp.storage;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;

/**
 * 基于 Redisson 的分布式锁封装，自动处理当前线程持锁判断。
 */
public class RedisLock {

    private final RLock lock;

    public RedisLock(RedissonClient redissonClient, String lockKey) {
        this.lock = redissonClient.getLock(lockKey);
    }

    public boolean tryLock() {
        return tryLock(3, TimeUnit.SECONDS);
    }

    public boolean tryLock(long timeout, TimeUnit unit) {
        try {
            return lock.tryLock(timeout, unit);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void unlock() {
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}
