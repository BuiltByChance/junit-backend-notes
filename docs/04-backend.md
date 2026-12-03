# 04 · 从服务单测到 JDBC 事务

[复习目录](../README.md) · [上一章 · 控制测试的执行](03-execution.md) · [下一章 · 迁移旧测试](05-migration.md)

账户 1 向账户 2 转 250 分。调用方要拿到带时间的回执，两边的余额要同时变动。如果收款账户不存在，即使第一条扣款 SQL 已经成功，付款账户也应保留原余额。围绕这三项承诺，可以写出两组各有明确观察点的测试。

| 要验证的行为 | 用例 | 观察点 |
| --- | --- | --- |
| 一笔合法请求产生一笔记账指令，回执带有入账时间 | `TransferServiceTest.postsOnceAndDatesReceipt` | 记录到的指令列表与返回值 |
| 金额小于等于零或转给自己时拒绝记账 | `rejectsNonPositiveAmountBeforePosting`、`rejectsSameAccountBeforePosting` | 异常类型与空列表 |
| 两条 SQL 一起提交，第二条失败时撤销第一条 | `JdbcTransferLedgerIT` 的两个方法 | 独立连接查询到的完整余额表 |

## 服务单测如何观察副作用？

服务通过构造器接收 `Ledger` 和 `Clock`。前者接收记账指令，后者提供回执时间。在单测里，把一个列表的 `add` 方法传作 `Ledger` 实现，每次记账都会留下一条可断言的记录。金额统一用整数表示，单位为分，输入、数据库余额和断言使用同一口径。[服务实现](../src/main/java/notes/backend/TransferService.java) · [完整单测](../src/test/java/notes/backend/TransferServiceTest.java)

```java
TransferService service = new TransferService(posted::add, clock);
TransferService.Instruction expected = new TransferService.Instruction(1, 2, 250);

TransferService.Receipt receipt = service.transfer(1, 2, 250);

assertEquals(List.of(expected), posted);
assertEquals(expected, receipt.instruction());
assertEquals(Instant.parse("2025-01-01T00:00:00Z"), receipt.bookedAt());
```

第一个断言同时检查指令内容与次数。如果实现多扣一次，列表有两项，即使回执看上去正确，这个断言也会失败。异常路径则先用 `assertThrows` 执行调用，再检查列表为空。如果服务先发出指令再报错，第二个断言能发现副作用。

从项目根目录运行下面的命令。这一组共执行 4 次，包括合法转账 1 次、金额 0 和 −1 各 1 次、同账户转账 1 次。预期全部通过。

```shell
mvn "-Dtest=TransferServiceTest" test
```

## 自定义扩展如何把时间固定下来？

`Clock.fixed` 会持续返回指定的瞬间。回执的期望值因此可以精确到一个 `Instant`。两个测试类都使用同一套时钟约定，于是将时钟的构造放进 `FixedClockExtension`。类上的 `@ExtendWith(FixedClockExtension.class)` 将其注册给 Jupiter。扩展先用 `supportsParameter` 匹配声明类型为 `Clock` 的参数，再由 `resolveParameter` 提供对象。[时钟扩展源码](../src/test/java/notes/backend/FixedClockExtension.java) · [JUnit 扩展注册](https://docs.junit.org/6.1.3/extensions/registering-extensions.html) · [JUnit 参数解析](https://docs.junit.org/6.1.3/extensions/parameter-resolution.html) · [JDK Clock](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Clock.html)

```java
@Override
public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
    return parameter.getParameter().getType() == Clock.class;
}

@Override
public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
    return Clock.fixed(Instant.parse("2025-01-01T00:00:00Z"), ZoneOffset.UTC);
}
```

只运行依赖时钟的成功用例。预期 1 项通过，回执时间等于固定的 UTC 瞬间。集成测试的 `@BeforeEach` 也声明了 `Clock clock`，展示同一扩展如何为生命周期方法提供参数。

```shell
mvn "-Dtest=TransferServiceTest#postsOnceAndDatesReceipt" test
```

参数化方法 `rejectsNonPositiveAmountBeforePosting(long cents, Clock clock)` 同时使用了两种参数来源。`@ValueSource` 按位置提供 `cents`，自定义扩展提供末尾的 `clock`。如果在多个扩展中都声称能解析同一个参数，Jupiter 会报告 `ParameterResolutionException`。[JUnit 参数化方法的参数顺序](https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html#consuming-arguments) · [JUnit 参数解析冲突](https://docs.junit.org/6.1.3/extensions/parameter-resolution.html)

## 怎样证明两条 SQL 构成一个事务？

`JdbcTransferLedger.post` 从数据源获取连接并关闭自动提交。扣款语句带有 `cents >= ?` 条件，转入语句用收款账户的主键定位。两条语句都要求恰好更新一行，然后才调用 `commit()`。中途出现 SQL 异常或业务异常都会进入 `rollback()` 分支。[事务实现](../src/main/java/notes/backend/JdbcTransferLedger.java) · [JDBC Connection 的事务语义](https://docs.oracle.com/en/java/javase/17/docs/api/java.sql/java/sql/Connection.html)

每个用例的 `@BeforeEach` 都为 H2 生成独立的内存数据库名，打开一条观察连接，建表并存入初始余额。生产代码从同一数据源另取写入连接。写入结束后，测试在观察连接上查询两行余额。观察连接一直开到 `@AfterEach`，以便写入连接关闭后仍能读取结果。H2 的具名内存库可由同一 JVM 和类加载器中的多个连接访问，默认在最后一条连接关闭后销毁。[完整集成测试](../src/test/java/notes/backend/JdbcTransferLedgerIT.java) · [H2 内存数据库](https://h2database.github.io/html/features.html#in_memory_databases)

| 方法 | 操作 | 观察连接上的预期结果（分） |
| --- | --- | --- |
| `commitsBothBalances` | 账户 1 向账户 2 转 250 | 账户 1 从 10000 变成 9750，账户 2 从 1000 变成 1250 |
| `rollsBackDebitWhenRecipientIsMissing` | 账户 1 向不存在的账户 99 转 250。扣款命中一行，入账命中零行 | 抛出收款账户缺失异常。账户 1 仍为 10000，账户 2 仍为 1000，表中仍只有两行 |

重点看第二行。如果用负金额制造失败，服务会在进入数据库前拒绝请求，即使事务实现有缺陷，测试也可能通过。选择不存在的收款账户，可以把故障放到两次写入之间，再用账户 1 的最终余额验证失败的转账有没有留下扣款。

```shell
mvn "-Dit.test=JdbcTransferLedgerIT" verify
```

这条命令会先运行 Maven 生命周期中的单测，随后由 Failsafe 运行选定的集成测试。查看 `target/failsafe-reports/notes.backend.JdbcTransferLedgerIT.txt`，预期 `Tests run: 2`，失败、错误和跳过均为 0。该用例验证 JDBC 路径在 H2 上的行为。面向特定生产数据库的方言、锁竞争或隔离级别，需要在相应数据库引擎上设计场景。[Maven Failsafe 生命周期](https://maven.apache.org/surefire/maven-failsafe-plugin/) · [按集成测试类筛选](https://maven.apache.org/surefire/maven-failsafe-plugin/examples/single-test.html)

## 故障练习 · 让扣款提前提交

在项目副本中，将 `JdbcTransferLedger.post` 的 `connection.setAutoCommit(false)` 改成 `connection.setAutoCommit(true)`，保留现有测试。单独筛选回滚方法。

```shell
mvn "-Dit.test=JdbcTransferLedgerIT#rollsBackDebitWhenRecipientIsMissing" verify
```

Failsafe 报告会显示 `Tests run: 1, Failures: 1`。付款账户预期余额为 **10000** 分，实际为 **9750** 分，账户 2 仍为 **1000** 分。异常类型与原因的断言已经通过，最后的余额断言才捕获了提前提交的扣款。在副本中恢复 `false` 并再次运行同一命令，预期这 1 项通过。

## 合上代码后回答

1. 服务如果发出两条完全相同的记账指令，哪个断言先暴露这个问题？  
   **核对**　`assertEquals(List.of(expected), posted)`。只比较最后一条指令会漏掉重复记账。
2. 服务如果改用 `Instant.now()`，什么能发现它绕过了注入的时钟？  
   **核对**　成功用例精确比较预设瞬间与回执时间。只检查时间非空会漏掉这个变化。
3. 收款账户缺失时，只断言异常是否足够？  
   **核对**　还要从独立连接读付款余额。开启自动提交时，第二条更新同样可能抛出预期异常，但第一条扣款已经生效。
