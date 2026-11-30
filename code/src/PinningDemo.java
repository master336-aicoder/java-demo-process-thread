import java.util.concurrent.locks.ReentrantLock;

/**
 * 虚拟线程 Pinning（固定）复现：在 synchronized 块内阻塞会导致载体线程无法卸载。
 * 运行观察：-Djdk.tracePinnedThreads=short 会打印被固定的线程栈。
 * 运行：java -Dfile.encoding=UTF-8 -Djdk.tracePinnedThreads=short code/src/PinningDemo.java
 */
public class PinningDemo {

    static final Object lock = new Object();
    static final ReentrantLock rlock = new ReentrantLock();

    /** 场景A：synchronized 内阻塞 —— 会 pinning */
    static void synchronizedBlocking() {
        Thread v = Thread.ofVirtual().name("pin-sync").start(() -> {
            synchronized (lock) {
                System.out.println("  [synchronized] 虚拟线程进入 synchronized 块后 sleep（阻塞）");
                try { Thread.sleep(300); } catch (InterruptedException e) {}
                System.out.println("  [synchronized] 结束");
            }
        });
        try { v.join(); } catch (InterruptedException e) {}
    }

    /** 场景B：改用 ReentrantLock —— 不 pinning，阻塞时正常卸载 */
    static void reentrantLockBlocking() {
        Thread v = Thread.ofVirtual().name("pin-reentrant").start(() -> {
            rlock.lock();
            try {
                System.out.println("  [ReentrantLock] 虚拟线程加锁后 sleep（阻塞，可卸载）");
                try { Thread.sleep(300); } catch (InterruptedException e) {}
                System.out.println("  [ReentrantLock] 结束");
            } finally { rlock.unlock(); }
        });
        try { v.join(); } catch (InterruptedException e) {}
    }

    public static void main(String[] args) {
        System.out.println("===== 场景A: synchronized 内阻塞（pinning 复现）=====");
        synchronizedBlocking();
        System.out.println("\n===== 场景B: ReentrantLock 内阻塞（正确做法）=====");
        reentrantLockBlocking();
        System.out.println("\n说明: 若开启 -Djdk.tracePinnedThreads=short，场景A 会打印 ");
        System.out.println("      'Thread pinned to carrier' 栈信息，场景B 不会。");
    }
}
