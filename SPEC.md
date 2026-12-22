# SPEC.md - 项目规格说明书

## 1. 项目概述

- **项目名称**: test-storageManage
- **项目类型**: other（Java 项目）
- **项目描述**: 电商库存管理系统，防止超卖。使用 Redis 原子操作 + 分布式锁实现高并发库存扣减。

## 2. 技术栈

- Java
- Redis（Lua 脚本原子操作）
- Redisson（分布式锁）
- MySQL

## 3. 项目结构

```
test-storageManage/
├── pom.xml                 # Spring Boot 4.2.1 Maven 构建与 Enforcer 收敛配置
├── src/main/java/com/josp/storage/
│   ├── StockApplication.java   # 启动入口与 RedissonClient 配置
│   ├── StockService.java       # 库存服务核心类（StringRedisTemplate + Lua + Redisson）
│   ├── StockController.java    # 库存 REST 控制器
│   ├── RedisLock.java          # Redisson 分布式锁封装
│   ├── IStockCallback.java     # 库存初始化回调接口
│   └── demo001.java            # 示例入口
├── src/test/java/com/josp/storage/StockServiceTest.java  # 真实 Redis 单元与并发防超卖测试
├── README.md               # 项目说明
├── LICENSE                 # 许可证
└── .gitignore              # Git 忽略配置
```

## 4. 核心功能

- 库存扣减（Redis Lua 脚本保证原子性）
- 库存初始化
- 库存查询
- 分布式锁（Redisson）
- 数据库同步

## 5. 验证运行

本机 Redis（127.0.0.1:6379）运行中执行 `mvn clean verify` 跑测试，或 `mvn spring-boot:run` 启动服务后访问 `/stock`、`/getStock`、`/addStock`。

## 6. Git 状态

- 仓库状态: clean
- 分支: main