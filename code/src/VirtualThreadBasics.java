import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * 虚拟线程基础：创建方式、isVirtual、daemon/优先级、载体线程复用证据、ThreadLocal 支持。
 * 运行：java -Dfile.encoding=UTF-8 code/src/VirtualThreadBasics.java
 */
public class VirtualThreadBasics {

    public static void main(String[] args) throws Exception {
        System.out.println("JVM: " + System.getProperty("java.version")
                + " | 可用处理器 = " + Runtime.getRuntime().availableProcessors() + "\n");

        System.out.println("===== 1. 四种创建方式 =====");
        // 方式1：startVirtualThread
        Thread t1 = Thread.startVirtualThread(() -> System.out.println("  [1] startVirtualThread: " + Thread.currentThread()));
        t1.join();

        // 方式2：ofVirtual().start()
        Thread t2 = Thread.ofVirtual().name("vt-named-", 0).start(() ->
                System.out.println("  [2] ofVirtual().start(): " + Thread.currentThread().getName()));
        t2.join();

        // 方式3：Builder unstarted 再手动 start
        Thread t3 = Thread.ofVirtual().name("vt-builder").unstarted(() ->
                System.out.println("  [3] builder.unstarted: " + Thread.currentThread().getName()));
        System.out.println("  [3] start 前 isVirtual=" + t3.isVirtual() + " state=" + t3.getState());
        t3.start(); t3.join();

        // 方式4：ThreadFactory + Executor
        ThreadFactory factory = Thread.ofVirtual().name("vt-factory-", 0).factory();
        Thread t4 = factory.newThread(() -> System.out.println("  [4] factory: " + Thread.currentThread().getName()));
        t4.start(); t4.join();

        System.out.println("\n===== 2. 虚拟线程属性（对比平台线程）=====");
        Thread vt = Thread.ofVirtual().name("probe-vt").unstarted(() -> {});
        Thread pt = Thread.ofPlatform().name("probe-pt").unstarted(() -> {});
        System.out.println("  虚拟线程: isVirtual=" + vt.isVirtual() + " isDaemon=" + vt.isDaemon()
                + " priority=" + vt.getPriority() + " threadGroup=" + vt.getThreadGroup().getName());
        System.out.println("  平台线程: isVirtual=" + pt.isVirtual() + " isDaemon=" + pt.isDaemon()
                + " priority=" + pt.getPriority() + " threadGroup=" + pt.getThreadGroup().getName());
        // 验证不可修改
        try { vt.setDaemon(false); } catch (Exception e) { System.out.println("  setDaemon(false) on VT -> " + e.getClass().getSimpleName()); }
        try { vt.setPriority(9); } catch (Exception e) { System.out.println("  setPriority(9) on VT -> " + e.getClass().getSimpleName()); }
        System.out.println("  修改后虚拟线程 isDaemon=" + vt.isDaemon() + " priority=" + vt.getPriority());

        System.out.println("\n===== 3. 载体线程复用证据：大量虚拟线程阻塞时 OS 线程数很小 =====");
        // 启动 20 个虚拟线程，各自阻塞 200ms 并打印底层载体线程的 hash（通过 native 视角不可见，这里观察线程 id 复用）
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.currentTimeMillis();
            for (int i = 0; i < 20; i++) {
                final int id = i;
                executor.submit(() -> {
                    System.out.println("  vt-" + id + " 挂载执行, java线程=" + Thread.currentThread().getName()
                            + ", 阻塞前");
                    try { Thread.sleep(200); } catch (InterruptedException e) {}
                    System.out.println("  vt-" + id + " 恢复执行");
                });
            }
            executor.close();   // close 会等待所有任务完成
            System.out.println("  20 个虚拟线程全部完成，耗时=" + (System.currentTimeMillis()-start) + "ms"
                    + "（若用 20 个平台线程占用 20 个 OS 线程则资源更多）");
        }

        System.out.println("\n===== 4. ThreadLocal 在虚拟线程上正常工作 =====");
        ThreadLocal<String> tl = new ThreadLocal<>();
        Thread vtl = Thread.startVirtualThread(() -> {
            tl.set("vt-local-value");
            System.out.println("  虚拟线程内 ThreadLocal = " + tl.get());
        });
        vtl.join();
        System.out.println("  (主线程 ThreadLocal = " + tl.get() + "，证明线程隔离)");
    }
}
