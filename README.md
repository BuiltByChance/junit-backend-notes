# JUnit 后端开发复习笔记

从“库存还剩几件”开始，逐步写到“转账失败后，数据库里究竟扣没扣钱”。每章都有可运行的 Java 源码、从项目根目录执行的 Maven 命令、预期结果和自测题。

示例以 **JUnit Jupiter 6.1.3、JDK 17、Maven 3.9** 为基线。JUnit 的行为以对应版本的官方用户指南和 API 文档为依据，构建和事务章节另引 Maven、JDK 与 H2 官方资料。[JUnit 6.1.3 用户指南](https://docs.junit.org/6.1.3/overview.html) · [项目依赖与插件版本](pom.xml)

## 先跑一个例子

在有 `pom.xml` 的目录运行。首次构建需要下载依赖，数据库示例使用进程内的 H2。

```shell
mvn "-Dtest=StockReservationTest#reservationReportsRemainingStock" test
```

预期 **1 项通过**。打开测试，可以看到初始库存为 3，预留 2 件后，测试分别核对回执上的订单号、预留数 2 和余量 1。把三项检查放进 `assertAll` 后，一次失败报告可以列出多个有误的字段。[库存测试源码](src/test/java/notes/basics/StockReservationTest.java)

## 按问题复习

| 章节 | 读完后应该能回答 | 可复现实验 |
| --- | --- | --- |
| [00 · 测试怎么运行](docs/00-running.md) | 谁发现 `@Test`？`test` 和 `verify` 分别跑什么？ | 用同一个配置测试观察类筛选、方法筛选、依赖树与报告 |
| [01 · 库存预留与测试隔离](docs/01-jupiter.md) | 异常抛对了，库存和订单记录就一定对吗？ | 用断言组检查回执，用 `@Nested` 构造售罄状态，用文件验证生命周期 |
| [02 · 参数化、重复与动态测试](docs/02-data.md) | 如何把重试规则做成可读的用例表？准备方法会执行几次？ | 分别输入状态码、空幂等键和请求对象，对照每类调用的生命周期 |
| [03 · 控制测试的执行](docs/03-execution.md) | 标签过滤、禁用和前提不成立在报告中有何区别？ | 切换报表开关，用临时文件复核导出，再观察超时线程和并发资源锁 |
| [04 · 服务单测与 JDBC 事务](docs/04-backend.md) | 怎么发现重复记账？怎样证明两条 SQL 一起提交或回滚？ | 注入固定时钟、记录记账指令，用独立连接读取成功与失败后的余额 |
| [05 · 从 JUnit 4 迁移](docs/05-migration.md) | 两套测试能否并跑？迁移时怎样收窄异常断言？ | 同一超时配置分别用 Vintage 与 Jupiter 执行，再用 JUnit 5 和 6 各跑一次 Jupiter 版本 |

第一次学习可按 00 → 05 阅读。复习时，先遮住第三列，试着为第二列的问题选一个观察值，再运行对应实验。例如，想证明转账回滚，可以先写下“付款账户最终余额应为 10000 分”，然后去看第 04 章究竟在哪条连接上读取这个值。

## 完整验证

```shell
mvn clean verify
```

| 默认构建阶段 | 报告计数 | 预期 |
| --- | ---: | --- |
| Surefire 单测 | 47 | 44 通过，3 跳过，0 失败，0 错误 |
| Failsafe 集成测试 | 2 | 提交和回滚各 1 项，全部通过 |

三个跳过项都来自 `ExportConditionsTest`。旧版表头契约通过 `@Disabled` 暂停，CSV 表头测试等待配置开关，导入测试在缺少样本时由 `assumeTrue` 中止。按第 03 章打开两个开关，报告会从“3 个跳过”变为“2 个通过、1 个跳过”。参数化调用、重复调用与动态子测试均按实际测试次数计数。[条件测试源码](src/test/java/notes/execution/ExportConditionsTest.java)

日常只跑单测可用 `mvn test`。定位问题时，单测报告在 `target/surefire-reports/`，集成测试报告在 `target/failsafe-reports/`。JUnit 4 对照实验使用第 05 章的 `migration` profile 单独运行。
