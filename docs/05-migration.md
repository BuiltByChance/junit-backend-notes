# 05 · 迁移旧测试时，怎样确认两边验证的是同一件事？

[复习目录](../README.md) · [上一章 · 服务单测与 JDBC 事务](04-backend.md)

服务的请求超时配置应该遵守同一份约定，无论测试用哪个版本编写。配置 `PT2S` 应读为两秒，配置裸数字 `2` 应报告格式错误。把老用例和新用例放到同一次构建，就能逐项核对这两条行为。[JUnit 4 版本](../src/migration-test/java/notes/migration/LegacyTimeoutSettingTest.java) · [Jupiter 版本](../src/test/java/notes/migration/TimeoutSettingTest.java)

## 先让新旧测试并跑

```shell
mvn -Pmigration "-Dtest=LegacyTimeoutSettingTest,TimeoutSettingTest" test
```

预期两份报告，各 2 个用例，共 4 项通过。`migration` 是 [项目 POM](../pom.xml) 里的可选 Maven profile。它将 `src/migration-test/java` 加入测试源码，加载 `junit:junit:4.13.2` 和 `junit-vintage-engine`，把报告写入 `target/migration/surefire-reports/`。Jupiter 和 Vintage 共用 Platform，各自发现相应注解的测试。JUnit 官方将 Vintage 标为已弃用，定位是迁移期间运行历史用例。[官方 JUnit 4 迁移指南](https://docs.junit.org/6.1.3/migrating-from-junit4.html)

## 逐项比较这两个类

| 观察点 | JUnit 4 示例 | Jupiter 示例 |
| --- | --- | --- |
| 测试入口 | `org.junit.Test`，这里的类和方法均为 `public` | `org.junit.jupiter.api.Test`，这里使用包可见性 |
| 每次准备配置 | `@Before` 写入默认配置 | `@BeforeEach` 写入同样的默认配置 |
| 断言失败提示 | `assertEquals(提示, 期望, 实际)` | `assertEquals(期望, 实际, 提示)` |
| 抛出格式错误 | `@Test(expected = DateTimeParseException.class)` 检查方法内抛出的异常 | `assertThrows` 把范围缩到解析调用，返回异常对象以核对出错的配置值 |

当期望、实际和提示都是字符串时，参数位置写错仍可能编译通过。迁移时对照调用点读一遍三个参数，再运行成功与失败两条路径。JUnit 4.13 本身也提供 `Assert.assertThrows`，旧项目可以先缩小异常检查范围，再迁注解。[JUnit 4 的异常测试说明](https://junit.org/junit4/javadoc/4.13.2/org/junit/Test.html) · [Jupiter 的断言](https://docs.junit.org/6.1.3/writing-tests/assertions.html)

```java
String raw = config.getProperty("request.timeout");
DateTimeParseException error = assertThrows(DateTimeParseException.class,
        () -> Duration.parse(raw));
assertEquals("2", error.getParsedString());
```

单独验证这个迁移后的方法。预期 1 项通过，且异常中的原始文本为 `2`。

```shell
mvn "-Dtest=TimeoutSettingTest#rejectsBareNumber" test
```

## 已经使用 JUnit 5 的项目从哪里看起？

先看测试的 import。如果已经是 `org.junit.jupiter.api.Test`，使用的就是 Jupiter 编程模型。从 JUnit 5.14 升至 JUnit 6 时，测试运行环境的最低要求从 Java 8 提高到 Java 17。本项目自身使用 Java 17 语法。迁移构建时，请核对运行 Maven 的 JDK、BOM、构建插件和项目用到的具体 API。[JUnit 5.14.5 概览](https://docs.junit.org/5.14.5/overview.html) · [JUnit 6.1.3 概览](https://docs.junit.org/6.1.3/overview.html) · [JUnit 6 构建支持](https://docs.junit.org/6.1.3/running-tests/build-support.html)

在同一 JDK 17 下分别选择两个 BOM，运行同一个 Jupiter 测试类。两次的预期均为 2 项通过。这能验证本例使用的注解、生命周期和断言在两个版本上都可用。已接入 Spring Boot 依赖管理的生产项目，还应核对该 Boot 版本管理的整套测试依赖。[官方构建支持](https://docs.junit.org/6.1.3/running-tests/build-support.html)

```shell
mvn "-Djunit.version=5.14.5" "-Dtest=TimeoutSettingTest" test
mvn "-Dtest=TimeoutSettingTest" test
```

**合上笔记自测**　老方法中有两个可能抛出同种异常的解析调用，如何证明坏配置触发的是第二个？把准备工作放在断言前，lambda 中只保留目标调用，再检查返回异常的 `getParsedString()`。上面的单方法命令即可验证这版写法。
