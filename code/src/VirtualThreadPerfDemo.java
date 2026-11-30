import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 虚拟线程 vs 平台线程池：高并发阻塞(I/O 模拟)场景的吞吐量与资源对比。
 * 重点不是"更快"而是"更高吞吐"——用有限的 OS 线程支撑海量阻塞任务。
 * 运行：java -Dfile.encoding=UTF-8 code/src/VirtualThreadPerfDemo.java
 */
public class VirtualThreadPerfDemo {

    static final int TASKS = 10_000;       // 1 万个并发任务
    static final int BLOCK_MS = 100;       // 每个任务阻塞 100ms（模拟 I/O 等待）
    static final AtomicInteger done = new AtomicInteger();

    interface TaskBody { void run(int id); }

    static void bench(String label, ExecutorService executor, boolean virtual) throws Exception {
        done.set(0);
        long t0 = System.nanoTime();
        for (int i = 0; i < TASKS; i++) {
            final int id = i;
            executor.execute(() -> {
                try { Thread.sleep(BLOCK_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                done.incrementAndGet();
            });
        }
        // 轮询等待所有任务完成
        while (done.get() < TASKS) Thread.sleep(5);
        long elapsed = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("  [" + label + "] 提交 " + TASKS + " 个阻塞任务, 完成=" + done.get()
                + ", 总耗时=" + elapsed + " ms, 理论下限≈" + BLOCK_MS + " ms");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("场景: " + TASKS + " 个任务，每个阻塞 " + BLOCK_MS + "ms（模拟 I/O），对比吞吐\n");

        // ---- A. 固定大小平台线程池：受限于线程数，任务必须排队 ----
        int poolSize = 100;
        ExecutorService fixed = Executors.newFixedThreadPool(poolSize);
        bench("平台线程池(100线程)", fixed, false);
        fixed.shutdownNow();

        // ---- B. 虚拟线程：每个任务一个虚拟线程，阻塞时卸载，几乎无需排队 ----
        ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor();
        bench("虚拟线程(每任务一线程)", vt, true);
        vt.close();

        System.out.println("\n结论: 平台池受 100 个 OS 线程限制，1 万任务需 100 轮 -> 约 "
                + (BLOCK_MS * TASKS / 100 / 1000) + "s；虚拟线程阻塞即卸载，约 "
                + (BLOCK_MS / 1000.0) + "s 即可全部完成。");
        System.out.println("注意: 虚拟线程不比平台线程快，快在'消除排队等待'，提升的是吞吐量而非单任务延迟。");
    }
}
