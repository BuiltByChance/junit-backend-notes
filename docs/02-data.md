# 02 · 用输入矩阵验证重试策略

[复习目录](../README.md) · [上一章 · 库存预留与测试隔离](01-jupiter.md) · [下一章 · 控制测试的执行](03-execution.md)

一个出站 HTTP 客户端最多发送三次请求，首次发送也占一次。本例约定，只有 `429`、`503` 可以触发重试。`GET`、`HEAD` 遇到这两种状态可以再试，`POST` 还需要非空白的幂等键。`completedAttempts` 表示已经完成的发送次数。下面的测试只计算是否允许下一次发送，所有输入都在本地构造。[被测策略](../src/test/java/notes/basics/RetryPolicy.java)

## 把次数边界写成表

```java
@ParameterizedTest(name = "[{index}] HTTP {0}，已试 {1} 次，允许重试 = {2}")
@CsvSource({"503, 2, true", "503, 3, false", "500, 1, false", "200, 1, false"})
void respectsStatusAndBudget(int status, int completedAttempts, boolean expected) {
    assertEquals(expected, policy.mayRetry(new Request(GET, null), status, completedAttempts));
}
```

`@ParameterizedTest` 将每行输入作为一次单独报告的测试调用。Jupiter 按列把 CSV 字段转换成方法参数所需的 `int`、`boolean`。`{index}` 从 1 开始标识行号，`{0}` 对应第一个参数。用方法名筛选仍会运行全部四行。[参数化测试官方指南](https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html)

```sh
mvn "-Dtest=RetryPolicyDataTest#respectsStatusAndBudget" test
```

预期四次通过。前两行锁定“已试 2 次”和“已试 3 次”的边界，后两行锁定状态码策略。若在练习副本中把 `completedAttempts >= maxAttempts` 改成 `>`，单跑上面的命令，第 2 行会报告预期 `false`、实际 `true`。这意味着客户端会多发第四次。恢复 `>=` 即可。

## 按数据形状选择来源

一列常量、多列标量、领域对象各有合适的写法。五组例子均在同一个类中，下面的命令一起运行，共十五次调用。[完整参数化测试](../src/test/java/notes/basics/RetryPolicyDataTest.java)

```sh
mvn "-Dtest=RetryPolicyDataTest" test
```

| 数据来源 | 可单跑的方法 | 实际输入 → 预期 |
| --- | --- | --- |
| `@ValueSource` 提供一列值 | `retriesTransientReadFailure` | `429`、`503` 分别作为读取结果，各一次，均允许再次发送。 |
| `@NullAndEmptySource` 加 `@ValueSource` | `rejectsWriteWithoutUsableKey` | `null`、`""`、一个空格、一个制表符，共四次。携带这些键的 `POST` 均被拒绝重试。`@NullAndEmptySource` 组合了 `@NullSource` 与 `@EmptySource`，空白字符需要显式给出。 |
| `@EnumSource` 指定枚举子集 | `safeReadsNeedNoKey` | 筛出 `GET`、`HEAD` 两个枚举常量。两者在 `503` 且无幂等键时都允许重试。 |
| `@CsvSource` 提供多列标量 | `respectsStatusAndBudget` | 四行分别得到 `true`、`false`、`false`、`false`。 |
| `@MethodSource` 构造领域对象 | `appliesWritePolicy` | 工厂 `writeCases` 提供三个已有类型的 `Request` 和对应的响应、次数、期望。带键且尚有预算的写请求允许重试，缺键或用完预算则拒绝。 |

要单跑表中某个方法，用它替换第一条命令中 `#` 后的 Java 方法名。例子里的参数化注解来自 `org.junit.jupiter.params`，参数源来自其 `provider` 子包。项目中的 `junit-jupiter` 聚合依赖会带入 `junit-jupiter-params`。[参数来源](https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html#sources) · [Jupiter 依赖清单](https://docs.junit.org/6.1.3/appendix.html#dependency-metadata-junit-jupiter)

`@MethodSource("writeCases")` 会查找同名工厂，方法的每个 `Arguments.of(...)` 对应一行，参数顺序与测试形参一致。本例使用默认测试实例生命周期，因此类内工厂声明为 `static`。在 `PER_CLASS` 下可以使用类内实例工厂，外部类的工厂始终需要 `static`。[工厂方法规则](https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html#sources-MethodSource)

## 相同的三条报告可能来自不同的生命周期

打开下面的类。它显式使用 `PER_CLASS`，并在 `@BeforeEach` 里面创建新的 `RetryPolicy`、新的判定日志 `decisions`。这个设计让你能用对象身份和日志内容观察哪一级得到了独立准备。[完整执行方式对照](../src/test/java/notes/basics/RetryExecutionStylesTest.java)

```sh
mvn "-Dtest=RetryExecutionStylesTest" test
```

| 选法 | 在这里观察什么 | 哪一层运行 `@BeforeEach` / `@AfterEach` |
| --- | --- | --- |
| 两行 `@ParameterizedTest` | `eachRowGetsAFreshDecisionLog` 对第 1 次、第 3 次的 `503` 各写一条日志，分别只能读到 `[true]`、`[false]`。 | 每行各一轮。 |
| 三轮 `@RepeatedTest(3)` | `eachRunGetsAFreshDecisionLog` 每轮用相同输入完整算三次，日志每次都应是 `[true, true, false]`。失败消息可通过 `RepetitionInfo` 附上轮次。 | 每次重复各一轮。重复三轮会产生三次结果，此机制不会用后一次成功覆盖先前失败。 |
| 一次 `@TestFactory` 生成三个 `DynamicTest` | `upstreamStatusContracts` 遍历上游状态表。`429`、`503`、`404` 三个节点独立报告，预期分别为 `true`、`true`、`false`。每个节点的 `assertSame` 都能看到工厂开始时的同一个策略对象。 | 围绕工厂运行一轮。每个动态子节点使用自己的 lambda，可在 lambda 内创建需要独占的可变对象。 |

预期共八次通过（2 + 3 + 3）。工厂返回的每个 `DynamicTest` 都有自己的显示名称和可执行代码。若要观察区别，可在 IDE 中对本类的 `prepare` 设断点并运行整类，它应命中六次（2 + 3 + 1）。工厂也可以根据运行时读入的规则生成节点。仅需对照固定的输入输出表时，本章前半的参数化方法能直接展示每行数据。[参数化调用生命周期](https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html#lifecycle-interop-methods) · [重复测试](https://docs.junit.org/6.1.3/writing-tests/repeated-tests.html) · [动态测试](https://docs.junit.org/6.1.3/writing-tests/dynamic-tests.html)

## 合上笔记再答

1. 要新增 `PUT` 的策略，先补哪个例子？按客户端约定确定是否需要幂等键，更新 `Verb` 和策略，再在读请求枚举或写请求工厂里加入相应输入与期望。编译器也会提示需要补全枚举 `switch` 的分支。
2. 为何不能只测“最多三次”中的第 1 次和第 4 次？边界上的 `>=` 与 `>` 在这些输入下给出相同结果。保留第 2 次和第 3 次能捕捉这一位偏差。
3. 每个动态用例都要一份新日志，应放在哪里？把日志创建写入动态节点的 lambda，或改用能为每行触发准备回调的参数化测试。
