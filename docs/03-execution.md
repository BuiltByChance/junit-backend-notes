# 03 · 控制测试的执行与隔离

[复习目录](../README.md) · [上一章 · 用输入矩阵验证重试策略](02-data.md) · [下一章 · 服务单测与 JDBC 事务](04-backend.md)

从项目根目录运行下列命令。读 Surefire 的摘要时，先看本轮选中了几个测试，再看其中有几个跳过。一个导出用例被标签排除、因配置被禁用、因缺少样本中止，这三种情况发生在不同阶段。

## 用标签挑选提交前要跑的用例

日报导出有两层契约。只改金额格式时，可以只验证内存中拼出的 CSV 行。交付文件前，还需要从磁盘读回表头和数据。整个 `ReportExportTest` 标了 `@Tag("report")`，两个方法分别标了 `fast` 和 `file`。类与方法上的标签都参与筛选。[测试源码](../src/test/java/notes/execution/ReportExportTest.java) · [JUnit 标签](https://docs.junit.org/6.1.3/writing-tests/tagging-and-filtering.html)

```powershell
mvn test "-Dtest=ReportExportTest"
mvn test "-Dtest=ReportExportTest" "-Dgroups=report & fast"
mvn test "-Dtest=ReportExportTest" "-DexcludedGroups=file"
```

第一条运行 2 个测试。第二条选择同时满足 `report` 和 `fast` 的 `encodesRevenueInCents`，第三条从这个类中排除文件用例。后两条均为 1 个通过、0 个跳过。双引号让 shell 把整条标签表达式交给 Maven。可以把第二条中的 `fast` 换成 `file`，观察同一个类里的另一条用例。[JUnit 标签表达式](https://docs.junit.org/6.1.3/running-tests/tags.html) · [Maven 的 groups 与 excludedGroups](https://docs.junit.org/6.1.3/running-tests/build-support.html#maven-filter-tags)

## 用 `@TempDir` 读回实际写出的文件

若测试只断言「文件存在」，把分改写成元也可能通过。这里把目标目录作为参数交给测试，调用导出方法，再按 UTF-8 读回完整的两行。按行比较也避免把平台换行符写进业务契约。JUnit 为本例的方法参数提供临时目录，默认会在该作用域结束时清理。[业务代码](../src/test/java/notes/execution/SalesTotal.java) · [JUnit 临时目录](https://docs.junit.org/6.1.3/writing-tests/built-in-extensions.html#TempDirectory)

```java
@Test
@Tag("file")
void writesDailyReport(@TempDir Path directory) throws IOException {
    Path file = directory.resolve("daily.csv");
    new SalesTotal(2, 1999).export(file);
    assertEquals(List.of("orders,revenue_in_cents", "2,1999"), Files.readAllLines(file, UTF_8));
}
```

```powershell
mvn test "-Dtest=ReportExportTest#writesDailyReport"
```

预期 1 个通过。如果导出表头少了单位，第一行断言就能定位格式变化。方法可以在每轮运行中使用相同的文件名，无需预先创建目录。[完整测试](../src/test/java/notes/execution/ReportExportTest.java)

## 从报告分辨禁用、条件执行和运行中止

| 用例 | 何时判定 | 示例中会看到什么 |
| --- | --- | --- |
| `legacyHeaderUsesYuan` 使用 `@Disabled` | 该方法固定禁用，理由写在注解上 | 报告列出旧表头契约，方法体始终跳过 |
| `csvIncludesColumnNames` 使用 `@EnabledIfSystemProperty` | 执行方法前，用正则匹配 JVM 系统属性 | `notes.export.format=csv` 时读回表头，未设置时跳过 |
| `importedFixtureHasOneOrder` 使用 `assumeTrue` | 进入方法后，检查本轮导入样本是否存在 | 无文件时 JUnit 将用例记为 aborted，提供文件时才断言内容 |

`@Disabled` 用在方法上会跳过相应的 `@BeforeEach` 和 `@AfterEach`。对于运行中才知道的前提，可以像本例一样检查文件，条件不满足就中止。若「必须生成文件」本身是产品要求，应使用断言，让缺文件成为失败。[禁用](https://docs.junit.org/6.1.3/writing-tests/disabling-tests.html) · [系统属性条件](https://docs.junit.org/6.1.3/writing-tests/conditional-test-execution.html#system-properties) · [Assumptions](https://docs.junit.org/6.1.3/writing-tests/assumptions.html)

```powershell
mvn test "-Dtest=ExportConditionsTest"
mvn test "-Dtest=ExportConditionsTest" "-Dnotes.export.format=csv" "-Dnotes.export.fixture=true"
```

默认这 3 个测试在 Surefire 摘要中均计入 `Skipped`。打开 `target/surefire-reports/TEST-notes.execution.ExportConditionsTest.xml`，旧表头和缺少配置的原因写在 `<skipped>` 的 `message` 属性里。缺少样本的用例则带有 `type="org.opentest4j.TestAbortedException"`，节点正文中可见“此轮没有提供导入样本”。第二条命令会打开 CSV 测试，并在临时目录准备样本，结果为 2 个通过、1 个跳过。可以只保留其中一个开关，单独观察对应方法。[完整测试](../src/test/java/notes/execution/ExportConditionsTest.java)

## 给异步等待设时限，同时保留正确的线程上下文

订单任务把租户绑定在普通 `ThreadLocal` 上。示例在 `@BeforeEach` 中保存 `warehouse-eu`，在 `@AfterEach` 中清除，用同一份数据区分三种超时机制。[完整测试](../src/test/java/notes/execution/DeadlineTest.java)

| 机制 | 超时语义 | 对应的可观察结果 |
| --- | --- | --- |
| `assertTimeout` | 在调用线程执行，等代码返回后判断是否超时。永久阻塞也会让调用方一直等待 | `ordinaryTimeoutPreservesTenant` 读到租户 |
| `assertTimeoutPreemptively` | 在另一线程执行，达到上限时报告失败并尝试中断工作线程 | `preemptiveTimeoutUsesAnotherThread` 读到 `null` |
| `@Timeout(threadMode = SAME_THREAD)` | 约束整个方法，在测试线程上执行，超时由另一线程发出中断 | `methodDeadlinePreservesTenant` 读到租户 |

```powershell
mvn test "-Dtest=DeadlineTest"
mvn test "-Dtest=DeadlineTest#missingAcknowledgementExceedsDeadline"
```

第一条预期 4 个通过。第二条单独验证超时分支。模拟消息确认的 `CountDownLatch` 始终没有收到信号，抢占式断言在 100 毫秒的等待上限后报告超时。外层 `assertThrows` 捕获这个预期失败，所以 Maven 的结果是 1 个通过。超时发出的线程中断需要被测代码配合处理。[JUnit 超时断言](https://docs.junit.org/6.1.3/writing-tests/assertions.html) · [JUnit 方法超时与线程模式](https://docs.junit.org/6.1.3/writing-tests/timeouts.html)

这个线程差异也影响 Spring 测试事务。事务上下文绑定到当前线程时，抢占式超时线程里的数据库操作可能独立提交，测试结束时的回滚无法撤销这些写入。验证回滚行为时可采用本例的 `SAME_THREAD` 模式，并为 JDBC 等阻塞操作设置其自身支持的时限。[JUnit 对测试事务的说明](https://docs.junit.org/6.1.3/writing-tests/assertions.html)

## 开启并发后，保护共享的限流配置

假设同一进程里的默认批量上限是 100。两个测试只读默认配置，一个测试会暂时把上限调到 20。若写入期间另一个测试刚好验证「100 条应放行」，结果就取决于调度时机。

`RateLimitConcurrencyTest` 的类上声明了 `@Execution(CONCURRENT)`，三个方法都对同一个资源名 `notes.execution.rate-limit` 声明 `@ResourceLock`。两个读者使用 `READ`，可以并发。修改上限的测试使用 `READ_WRITE`，独占访问。写者还在 `finally` 中恢复原值，锁负责执行时的互斥，恢复操作负责执行后的隔离。方法级锁覆盖相应的 `@BeforeEach` 到 `@AfterEach`。资源名是参与测试间的约定，无法跨 Maven fork 或跨 CI 进程协调访问。[完整测试](../src/test/java/notes/execution/RateLimitConcurrencyTest.java) · [JUnit 并行同步](https://docs.junit.org/6.1.3/writing-tests/parallel-execution.html#synchronization)

```powershell
mvn test "-Dtest=RateLimitConcurrencyTest"
mvn test "-Dtest=RateLimitConcurrencyTest" "-Djunit.jupiter.execution.parallel.enabled=true" "-Djunit.jupiter.execution.parallel.config.strategy=fixed" "-Djunit.jupiter.execution.parallel.config.fixed.parallelism=2"
```

第一条沿用 Jupiter 的串行默认设置。第二条只对这次启动启用并行，并把目标并行度设为 2。类上的 `CONCURRENT` 允许兼容的测试并发。两次都应有 3 个通过，顺序、线程名或加速倍数均不属于断言条件。[JUnit 并行配置](https://docs.junit.org/6.1.3/writing-tests/parallel-execution.html)

## 合上笔记再试一次

1. 想单独验证磁盘导出的日报，既不改代码也不记测试方法名，运行哪条命令？运行 `mvn test "-Dtest=ReportExportTest" "-Dgroups=file"`，预期 1 个通过。
2. CI 显示导入校验跳过，能否据此判断解析器正常？运行两次 `ExportConditionsTest` 的命令，确认只有打开样本开关的那次才执行内容断言。
3. 限流写者用了独占锁，为什么还需要 `finally`？锁释放后，后续读者仍会读取同一个静态字段。恢复值才能让它们重新看到默认上限 100。

