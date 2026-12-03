# 00 · 从一条命令看懂测试怎么运行

[复习目录](../README.md) · [下一章 · 库存预留与测试隔离](01-jupiter.md)

先验证一个后端配置约定。配置项 `request.timeout` 采用 ISO-8601 时长格式，`PT2S` 表示两秒，单独写 `2` 应当解析失败。下面所有命令都在含有 `pom.xml` 的项目根目录运行。

## 第一次运行

```shell
mvn -version
mvn "-Dtest=TimeoutSettingTest" test
```

第一条会打印 Maven **实际使用的 JDK**。本项目按 Java 17 编译，本机验证环境为 JDK 17 和 Maven 3.9。首次构建需要能下载 Maven 依赖。第二条运行两个用例。先在输出中找到 `Running notes.migration.TimeoutSettingTest`，再确认 `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`。打开源码，找出哪个用例验证返回值、哪个用例验证错误输入。[完整测试](../src/test/java/notes/migration/TimeoutSettingTest.java)

## 从 `@Test` 到构建结果

| 你看见的东西 | 在这次运行里负责什么 | 怎么核对 |
| --- | --- | --- |
| Jupiter API | 源码中的 `org.junit.jupiter.api.Test` 标记测试，`Assertions` 表达期望 | 打开上述测试的 import 与两个测试方法 |
| Surefire 与 JUnit Platform | Maven 到达 `test` 阶段时，Surefire 使用 Platform 的入口发起测试发现与执行，接收结果并生成报告 | 构建日志中能看到 `surefire` 和 `JUnitPlatformProvider` |
| Jupiter Engine | 发现 Jupiter 测试，创建实例，调用准备方法与测试，报告每次执行的结果 | 在同一命令中指定单个方法，确认计数随之改变 |
| Vintage Engine | 同一 Platform 还可以加载识别旧版 JUnit 的引擎，供有 JUnit 3/4 用例的项目过渡 | 第 05 章的 `migration` 示例同时运行新旧测试 |

引擎识别测试所用的编程模型。Maven 插件决定在哪个构建阶段发起运行。两者都配好，测试才会出现在对应阶段的报告里。[JUnit 架构](https://docs.junit.org/6.1.3/overview.html) · [官方 Maven 配置](https://docs.junit.org/6.1.3/running-tests/build-support.html)

```shell
mvn "-Dtest=TimeoutSettingTest#rejectsBareNumber" test
mvn dependency:tree "-Dincludes=org.junit.jupiter:*,org.junit.platform:*"
```

第一条只运行错误输入，预期 1 项通过。第二条查看实际依赖，能在 `junit-jupiter` 下找到 `junit-jupiter-api`、`junit-jupiter-params` 和 `junit-jupiter-engine`。项目在 `dependencyManagement` 中导入 `junit-bom` 以对齐版本，再在 `dependencies` 中用 `test` 作用域引入 `junit-jupiter`。只导入 BOM 的项目还需要声明实际使用的组件。[项目 POM](../pom.xml) · [JUnit 组件清单](https://docs.junit.org/6.1.3/appendix.html#dependency-metadata)

## 选对阶段，找到对应的报告

| 想验证的范围 | 根目录命令 | 可以观察到什么 |
| --- | --- | --- |
| 平时改动后的快速反馈 | `mvn test` | Surefire 执行本项目命名为 `*Test` 的类。每类的文本和 XML 报告在 `target/surefire-reports/` |
| 完整回归 | `mvn clean verify` | 清理此前的构建输出、运行单测，再由 Failsafe 执行 `JdbcTransferLedgerIT`，到 `verify` 检查集成测试结果 |
| 改动一次转账失败路径 | `mvn "-Dit.test=JdbcTransferLedgerIT#rollsBackDebitWhenRecipientIsMissing" verify` | 单测照常运行，Failsafe 只执行指定的 1 个集成用例。打开 `target/failsafe-reports/notes.backend.JdbcTransferLedgerIT.txt` |

本项目选用 `*Test` 和 `*IT` 这两个命名约定。Surefire 与 Failsafe 各自还支持其他默认模式。写新用例时可以先用类名筛选确认它被发现，再跑一遍完整构建确认阶段正确。Failsafe 把集成测试失败留到 `verify` 阶段处理，故障练习也应运行到这个阶段。[Surefire 的发现规则](https://maven.apache.org/surefire/maven-surefire-plugin/examples/inclusion-exclusion.html) · [Failsafe 的发现规则](https://maven.apache.org/surefire/maven-failsafe-plugin/examples/inclusion-exclusion.html) · [Failsafe 生命周期](https://maven.apache.org/surefire/maven-failsafe-plugin/)

## 如何阅读失败

1. **先看被执行的是谁。** 核对报告目录、类和方法。显式选择一个不存在的类可以复现筛选错误，运行 `mvn "-Dtest=NoSuchNotesExampleTest" test`，预期构建失败，输出含 `No tests matching pattern`。
2. **再看观察值。** 业务断言失败时，先找第一个指向自己测试源码的位置，读 `expected` 与 `actual`。例如预期付款余额为 10000 分，实际为 9750 分，两者差额正好是一笔 250 分的转账。[可复现的事务故障练习](04-backend.md)
3. **最后读跳过原因。** 报告中的 `Skipped` 可能源自禁用条件，也可能是测试进入方法后发现环境前提不成立。第 03 章可以用命令行开关改变这两种结果。[执行控制实验](03-execution.md)

**合上笔记自测**　`mvn test` 全绿能证明 JDBC 回滚正常吗？本项目的 Surefire 只运行匹配单测命名的类。要验证回滚，运行上表中的 `verify` 命令，并到 Failsafe 报告查找回滚方法。
