import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * CompletableFuture 异步编排示例：supplyAsync/thenApply/thenAccept/allOf/anyOf/异常处理。
 * 运行：java -Dfile.encoding=UTF-8 code/src/CompletableFutureDemo.java
 */
public class CompletableFutureDemo {

    static void sleep(long ms) {
        try { TimeUnit.MILLISECONDS.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** 模拟远程调用：userId -> 用户名 */
    static CompletableFuture<String> queryUser(int userId) {
        return CompletableFuture.supplyAsync(() -> {
            System.out.println("  [queryUser] 线程=" + Thread.currentThread().getName() + " 查询用户 " + userId);
            sleep(300);
            return "user-" + userId;
        });
    }

    /** 模拟远程调用：userId -> 订单数 */
    static CompletableFuture<Integer> queryOrders(int userId) {
        return CompletableFuture.supplyAsync(() -> {
            System.out.println("  [queryOrders] 线程=" + Thread.currentThread().getName() + " 查询订单 " + userId);
            sleep(200);
            return userId * 3;
        });
    }

    public static void main(String[] args) {
        System.out.println("===== 1. thenApply / thenAccept 链式编排 =====");
        CompletableFuture<String> chain = CompletableFuture
                .supplyAsync(() -> {
                    System.out.println("  [supply] 线程=" + Thread.currentThread().getName());
                    return 10;
                })
                .thenApply(n -> { System.out.println("  [thenApply] n=" + n); return n * 2; })
                .thenApply(n -> "结果=" + n)
                .thenApply(s -> s + "!");
        System.out.println("链式结果 = " + chain.join());

        System.out.println("\n===== 2. allOf 等待全部完成（聚合两个远程调用）=====");
        long t0 = System.currentTimeMillis();
        CompletableFuture<String> userF = queryUser(7);
        CompletableFuture<Integer> ordersF = queryOrders(7);
        CompletableFuture<String> combined = userF.thenCombine(ordersF,
                (u, o) -> u + " 拥有 " + o + " 个订单");
        System.out.println("聚合结果 = " + combined.join() + "，总耗时=" + (System.currentTimeMillis()-t0) + "ms");

        System.out.println("\n===== 3. anyOf 取最先完成 =====");
        CompletableFuture<String> fast = CompletableFuture.supplyAsync(() -> {
            sleep(100); return "快速服务";
        });
        CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> {
            sleep(500); return "慢速服务";
        });
        System.out.println("最先返回 = " + CompletableFuture.anyOf(fast, slow).join());

        System.out.println("\n===== 4. 异常处理 exceptionally / handle =====");
        CompletableFuture<String> failed = CompletableFuture.<String>supplyAsync(() -> {
            throw new RuntimeException("模拟异常");
        }).exceptionally(ex -> "降级结果: " + ex.getCause().getMessage());
        System.out.println("异常后降级 = " + failed.join());

        CompletableFuture<String> handled = CompletableFuture.supplyAsync(() -> {
            if (true) throw new IllegalStateException("boom");
            return "ok";
        }).handle((r, ex) -> ex != null ? "handle捕获: " + ex.getCause().getMessage() : r);
        System.out.println("handle 结果 = " + handled.join());

        System.out.println("\n===== 5. thenApply vs thenApplyAsync 线程差异 =====");
        CompletableFuture.supplyAsync(() -> {
            System.out.println("  supplyAsync 线程 = " + Thread.currentThread().getName());
            return 1;
        }).thenApply(v -> {
            System.out.println("  thenApply 线程   = " + Thread.currentThread().getName() + "（可能同一个线程）");
            return v;
        }).thenApplyAsync(v -> {
            System.out.println("  thenApplyAsync 线程 = " + Thread.currentThread().getName() + "（提交到池）");
            return v;
        }).join();
    }
}
