# 01 · 测一笔库存预留

[复习目录](../README.md) · [上一章 · 测试怎么运行](00-running.md) · [下一章 · 用输入矩阵验证重试策略](02-data.md)

仓库里有三件商品。订单取走两件后，调用方应收到写有订单号、预留数量和剩余数量的回执。商品售罄后到达的订单应收到缺货异常，并且不能写入预留记录。这两条约定决定了该检查哪些结果。

## 从一条成功路径开始

在项目根目录执行以下命令。预期运行一个测试，零失败。

```sh
mvn "-Dtest=StockReservationTest#reservationReportsRemainingStock" test
```

实际方法如下。测试类的实例字段 `stock` 初始化为 `new StockLedger(3)`。

```java
@Test
@DisplayName("预留两件后，回执标明订单、数量和余量")
void reservationReportsRemainingStock() {
    String orderId = "order-17";

    StockLedger.Reservation receipt = stock.reserve(orderId, 2);

    assertAll("预留回执",
            () -> assertEquals(orderId, receipt.orderId()),
            () -> assertEquals(2, receipt.quantity()),
            () -> assertEquals(1, receipt.remaining()));
}
```

三个代码段对应 **Arrange、Act、Assert**。先给定库存、订单和数量，再调用一次预留操作，最后从调用方可见的回执验证业务结果。`assertEquals(expected, actual)` 把约定放在前面，断言失败时可以直接读出预期值和实际值。

`@Test` 来自 `org.junit.jupiter.api`。普通测试方法返回 `void`，可以使用包级可见性，不能是 `private` 或 `static`。Java 方法名可用于 Maven 定位，`@DisplayName` 则给 IDE 的测试树提供可读名称。`assertAll` 把几项独立的断言放入不同的 lambda，同次运行即可报告多项不一致。[官方示例](https://docs.junit.org/6.1.3/writing-tests/intro.html) · [测试方法签名](https://docs.junit.org/6.1.3/writing-tests/test-classes-and-methods.html) · [显示名称](https://docs.junit.org/6.1.3/writing-tests/display-names.html) · [断言](https://docs.junit.org/6.1.3/writing-tests/assertions.html)

## 异常、状态变化与记录顺序

运行整份库存测试，预期四个测试通过。下面的方法都在这份测试里，可以直接打开对照。[完整测试](../src/test/java/notes/basics/StockReservationTest.java) · [被测库存模型](../src/test/java/notes/basics/StockLedger.java)

```sh
mvn "-Dtest=StockReservationTest" test
```

| 业务问题 | 复现方法 | 预期与观察 |
| --- | --- | --- |
| 一次成功预留写了什么 | `reservationReportsRemainingStock` | 核对回执的订单号 `order-17`、数量 `2`、余量 `1`。三个字段有独立的失败信息。 |
| 预留记录能否用于顺序回放 | `recordsOrdersInArrivalOrder` | 依次预留 `order-B`、`order-A`，`assertIterableEquals` 按迭代顺序比较全部元素。改成按订单号排序就会失败。 |
| 数量为零时调用方收到什么 | `rejectsZeroQuantity` | `assertThrowsExactly` 要求恰好抛出 `IllegalArgumentException`，调用后可用库存仍为 `3`。 |
| 缺货后有没有写入半笔订单 | `WhenSoldOut.rejectsAdditionalOrderWithoutWritingIt` | `assertThrows` 返回捕获的 `InsufficientStock`。检查异常携带的余量 `0`、实际库存 `0`，以及记录里只有先前成功的 `first`。 |

异常 lambda 里只放预期会抛错的那次调用。若把准备数据的步骤也放进去，测试有可能捕获准备阶段抛出的同类异常。`assertThrows` 接受指定类型及其子类，`assertThrowsExactly` 要求运行时类型完全相同。业务接口若只约定一种异常家族，优先按该家族及其可观察字段判断。[异常断言的类型匹配](https://docs.junit.org/6.1.3/writing-tests/exception-handling.html#expected-assertThrows) · [Assertions API](https://docs.junit.org/6.1.3/api/org.junit.jupiter.api/org/junit/jupiter/api/Assertions.html)

## 一份库存为什么可以被多次卖完

Jupiter 默认使用 `PER_METHOD`。执行不同测试时，测试类会有各自的实例，实例字段 `new StockLedger(3)` 也随之重新创建。前一个测试里的扣减不会带到下一个测试。若把 `stock` 改为 `static`，类字段就会被所有实例共用。同样，数据库中的行和文件内容也需要单独隔离。[测试实例生命周期](https://docs.junit.org/6.1.3/writing-tests/test-instance-lifecycle.html)

`@Nested` 把一组具有共同前提的行为放进非静态内部类。`WhenSoldOut` 可以直接访问外层的 `stock`。其 `@BeforeEach` 先预留三件，随后才运行内层用例。外层的三个用例仍从三件库存开始。IDE 的测试树中可以展开“库存预留 → 已经预留最后三件”。如果外层和内层都定义了 `@BeforeEach`，对于内层用例，外层准备先执行。[嵌套测试](https://docs.junit.org/6.1.3/writing-tests/nested-tests.html)

## 何时选每个类一个实例

审计导出测试在整组用例中复用一个文件句柄。`@TestInstance(PER_CLASS)` 让 `@BeforeAll` 和 `@AfterAll` 可以直接读写测试实例字段，方法也可以写成非静态。要同时复用句柄并隔离文件内容，得把每个动作放在正确的阶段。[完整文件测试](../src/test/java/notes/basics/AuditFileLifecycleTest.java) · [生命周期注解](https://docs.junit.org/6.1.3/writing-tests/annotations.html)

```sh
mvn "-Dtest=AuditFileLifecycleTest" test
```

| 阶段 | 实际发生的事 |
| --- | --- |
| `@BeforeAll` | Jupiter 将 `@TempDir Path` 传给该方法。打开一次 `audit.bin`，其临时目录在类作用域结束时清理。 |
| `@BeforeEach` | 断言文件长度与指针位置均为 `0`。 |
| `@Test` | 一条用例写入订单号 `42` 并验证占用八字节。另一条写入 `72`、`18` 后回读并验证顺序。 |
| `@AfterEach` | 把文件截短到零，文件指针也回到起点。 |
| `@AfterAll` | 关闭文件句柄，让临时文件可以被清理。 |

预期两个测试通过。若在练习副本中临时删去 `audit.setLength(0)`，运行整类时第二个执行的测试会在 `startEmpty` 发现上一次留下的文件长度。独立运行某个方法却可能通过，这正是依赖共享状态的测试难以诊断的原因。恢复截断语句后重跑即可。[临时目录作用域](https://docs.junit.org/6.1.3/api/org.junit.jupiter.api/org/junit/jupiter/api/io/TempDir.html)

## 合上笔记再答

1. 订单预留抛出预期异常，为什么还要查订单列表？若实现先写入再验证余量，单测异常类型会漏掉这笔错误记录。
2. 如果只需复用只读配置，每个测试都必须共用同一份可变库存吗？可以共享只读配置，让每个测试创建自己的 `StockLedger`。
3. 同一个类整跑失败、单跑通过，先查什么？先查类字段、数据库行、临时文件和清理回调，找到哪个测试改变了下一个测试的起点。
