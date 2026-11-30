import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 线程池示例：核心参数、执行流程（核心->队列->最大->拒绝）、四种拒绝策略、监控指标、优雅关闭。
 * 运行：java -Dfile.encoding=UTF-8 code/src/ThreadPoolDemo.java
 */
public class ThreadPoolDemo {

    static final AtomicInteger threadNo = new AtomicInteger(1);

    static ThreadFactory namedFactory(String prefix) {
        return r -> {
            Thread t = new Thread(r, prefix + "-" + threadNo.getAndIncrement());
            return t;
        };
    }

    public static void main(String[] args) throws Exception {
        System.out.println("===== 1. 执行流程：核心线程 -> 队列 -> 最大线程 -> 拒绝 =====");
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2,                              // corePoolSize
                4,                              // maximumPoolSize
                10, TimeUnit.SECONDS,           // keepAliveTime
                new ArrayBlockingQueue<>(3),    // 有界队列容量 3
                namedFactory("pool"),
                new ThreadPoolExecutor.AbortPolicy());

        for (int i = 1; i <= 9; i++) {
            final int taskId = i;
            try {
                pool.execute(() -> {
                    System.out.println("  任务" + taskId + " 由 " + Thread.currentThread().getName()
                            + " 执行，开始 sleep");
                    sleep(600);
                });
                System.out.println("提交任务" + taskId + " 成功 | poolSize=" + pool.getPoolSize()
                        + " active=" + pool.getActiveCount()
                        + " queue=" + pool.getQueue().size());
            } catch (RejectedExecutionException e) {
                System.out.println("提交任务" + taskId + " 被拒绝: " + e.getClass().getSimpleName());
            }
        }
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);

        System.out.println("\n===== 2. 四种拒绝策略对比 =====");
        RejectedExecutionHandler[] policies = {
                new ThreadPoolExecutor.AbortPolicy(),
                new ThreadPoolExecutor.CallerRunsPolicy(),
                new ThreadPoolExecutor.DiscardPolicy(),
                new ThreadPoolExecutor.DiscardOldestPolicy()
        };
        String[] names = {"AbortPolicy", "CallerRunsPolicy", "DiscardPolicy", "DiscardOldestPolicy"};
        for (int i = 0; i < policies.length; i++) {
            ThreadPoolExecutor p = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(1), namedFactory("rej"), policies[i]);
            p.execute(() -> sleep(150));   // 占住唯一线程
            p.execute(() -> sleep(150));   // 进入队列
            final int idx = i;
            try {
                p.execute(() -> System.out.println("    [" + names[idx] + "] 第3个任务被执行"));
                System.out.println("  " + names[idx] + " -> 提交未抛异常（由策略决定运行/丢弃）");
            } catch (RejectedExecutionException e) {
                System.out.println("  " + names[idx] + " -> 抛出 RejectedExecutionException");
            }
            p.shutdown();
            p.awaitTermination(3, TimeUnit.SECONDS);
        }

        System.out.println("\n===== 3. 监控指标 =====");
        ThreadPoolExecutor m = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(100), namedFactory("mon"));
        for (int i = 0; i < 5; i++) m.execute(() -> sleep(200));
        sleep(50);
        System.out.println("  getPoolSize(当前线程数)      = " + m.getPoolSize());
        System.out.println("  getCorePoolSize(核心线程数)  = " + m.getCorePoolSize());
        System.out.println("  getMaximumPoolSize(最大)     = " + m.getMaximumPoolSize());
        System.out.println("  getActiveCount(活跃线程数)   = " + m.getActiveCount());
        System.out.println("  getQueue().size(排队任务数)  = " + m.getQueue().size());
        System.out.println("  getTaskCount(任务总数约)     = " + m.getTaskCount());
        System.out.println("  getCompletedTaskCount(完成)  = " + m.getCompletedTaskCount());
        m.shutdown();

        System.out.println("\n===== 4. 优雅关闭：shutdown vs shutdownNow =====");
        ThreadPoolExecutor c = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(), namedFactory("close"));
        c.execute(() -> { sleep(100); System.out.println("  任务在 shutdown 后继续执行完毕"); });
        c.shutdown();   // 平缓关闭：不接收新任务，执行完队列中的任务
        System.out.println("  调用 shutdown 后 isShutdown=" + c.isShutdown());
        c.awaitTermination(3, TimeUnit.SECONDS);
        System.out.println("  awaitTermination 后 isTerminated=" + c.isTerminated());
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
