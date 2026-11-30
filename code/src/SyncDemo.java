import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 同步机制示例：竞态复现、synchronized、volatile、ReentrantLock、AtomicInteger(CAS)。
 * 运行：java -Dfile.encoding=UTF-8 code/src/SyncDemo.java
 */
public class SyncDemo {

    static int unsafeCounter = 0;                 // 非线程安全
    static int safeCounter = 0;                   // synchronized 保护
    static volatile boolean volatileFlag = false; // volatile 保证可见性
    static final ReentrantLock lock = new ReentrantLock();
    static final AtomicInteger atomicCounter = new AtomicInteger(0); // CAS

    static final int THREADS = 8;
    static final int INCREMENTS = 20_000;

    public static void main(String[] args) throws Exception {
        System.out.println("===== 1. 竞态条件复现（ ++ 非原子：读-改-写 ）=====");
        Thread[] ts = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < INCREMENTS; j++) unsafeCounter++;
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("unsafeCounter 期望=" + THREADS * INCREMENTS + " 实际=" + unsafeCounter
                + "  " + (unsafeCounter == THREADS * INCREMENTS ? "OK" : "!!! 发生丢失更新 !!!"));

        System.out.println("\n===== 2. synchronized 修复原子性 =====");
        ts = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < INCREMENTS; j++) {
                    synchronized (SyncDemo.class) { safeCounter++; }
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("safeCounter   期望=" + THREADS * INCREMENTS + " 实际=" + safeCounter
                + "  " + (safeCounter == THREADS * INCREMENTS ? "OK" : "FAIL"));

        System.out.println("\n===== 3. ReentrantLock 修复原子性 =====");
        int[] lockCounter = {0};
        ts = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < INCREMENTS; j++) {
                    lock.lock();
                    try { lockCounter[0]++; } finally { lock.unlock(); }
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("lockCounter   期望=" + THREADS * INCREMENTS + " 实际=" + lockCounter[0]
                + "  " + (lockCounter[0] == THREADS * INCREMENTS ? "OK" : "FAIL"));

        System.out.println("\n===== 4. AtomicInteger (CAS) 修复原子性 =====");
        ts = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < INCREMENTS; j++) atomicCounter.incrementAndGet();
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("atomicCounter 期望=" + THREADS * INCREMENTS + " 实际=" + atomicCounter.get()
                + "  " + (atomicCounter.get() == THREADS * INCREMENTS ? "OK" : "FAIL"));

        System.out.println("\n===== 5. volatile 可见性（无 volatile 时读线程可能永远看不到变化）=====");
        Thread reader = new Thread(() -> {
            int spin = 0;
            while (!volatileFlag) {
                if (++spin > 5_000_000) {   // 防止真正死循环，演示用
                    System.out.println("读线程：长时间未观察到 flag（若无 volatile 可能一直如此）");
                    break;
                }
            }
            if (volatileFlag) System.out.println("读线程：观察到 volatileFlag = true，退出");
        }, "volatile-reader");
        reader.start();
        Thread.sleep(200);
        volatileFlag = true;                 // 写线程修改
        System.out.println("主线程：已设置 volatileFlag = true");
        reader.join();
    }
}
