import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.TimeUnit;

/**
 * 结构化并发（JEP 453，JDK 21 预览 API）示例：ShutdownOnFailure / ShutdownOnSuccess。
 * 需要 --enable-preview：
 *   java -Dfile.encoding=UTF-8 --enable-preview --source 21 code/src/StructuredConcurrencyDemo.java
 */
public class StructuredConcurrencyDemo {

    static final String USER = "user-42";

    /** 模拟：查询用户（可能失败） */
    static String findUser() throws Exception {
        System.out.println("  [findUser]    线程=" + Thread.currentThread().getName() + " 开始");
        Thread.sleep(200);
        return USER;
    }

    /** 模拟：查询订单（很快） */
    static int fetchOrders() throws Exception {
        System.out.println("  [fetchOrders] 线程=" + Thread.currentThread().getName() + " 开始");
        Thread.sleep(120);
        return 7;
    }

    /** 模拟：一个会失败的子任务 */
    static String failingTask() throws Exception {
        System.out.println("  [failingTask] 线程=" + Thread.currentThread().getName() + " 将抛异常");
        Thread.sleep(100);
        throw new RuntimeException("远程服务不可用");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("===== 1. ShutdownOnFailure：任一子任务失败 -> 取消其他 =====");
        try {
            // 多个子任务都成功
            try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
                var userF = scope.fork(StructuredConcurrencyDemo::findUser);
                var orderF = scope.fork(StructuredConcurrencyDemo::fetchOrders);
                scope.join();             // 等待所有子任务结束
                scope.throwIfFailed();    // 任一失败则抛出异常
                System.out.println("  聚合结果 = " + userF.get() + ", 订单数=" + orderF.get());
            }
            System.out.println("  scope 已关闭，所有子线程保证已终止");

            // 一个有失败
            System.out.println("\n  --- 注入失败场景 ---");
            try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
                var okF = scope.fork(StructuredConcurrencyDemo::findUser);
                var badF = scope.fork(StructuredConcurrencyDemo::failingTask);
                scope.join().throwIfFailed();
                System.out.println("  这行不会打印");
            }
        } catch (Exception e) {
            System.out.println("  捕获异常 = " + e.getClass().getSimpleName() + ": " + rootMsg(e));
        }

        System.out.println("\n===== 2. ShutdownOnSuccess：任一成功 -> 取消其他（竞速）=====");
        try (var scope = new StructuredTaskScope.ShutdownOnSuccess<String>()) {
            for (int i = 1; i <= 3; i++) {
                final int id = i;
                scope.fork(() -> {
                    System.out.println("  [竞速] 任务" + id + " 线程=" + Thread.currentThread().getName());
                    Thread.sleep(id * 100L);   // id 越小越快
                    return "服务" + id + " 胜出";
                });
            }
            scope.join();
            System.out.println("  结果 = " + scope.result());
        }
        System.out.println("\n注意: StructuredTaskScope 是预览 API，子任务默认在虚拟线程运行，");
        System.out.println("      try-with-resources 退出时保证所有子任务完成/取消，杜绝线程泄漏。");
    }

    static String rootMsg(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage();
    }
}
